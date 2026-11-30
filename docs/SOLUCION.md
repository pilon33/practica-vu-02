# Solución — test-vu-02: Onboarding con verificación contra servicio externo

## Resumen

El enunciado ([ENUNCIADO.md](ENUNCIADO.md)) pide registrar solicitudes de onboarding y verificarlas contra un padrón externo que a veces falla o tarda: hasta 3 intentos, timeout de 2 s, estados con historial, resolución manual y como máximo 3 solicitudes por documento por día, con PostgreSQL y una UI de listado, alta y detalle.
Se entregó una API en Java 21 + Spring Boot 3.5.16 (contract-first con [`openapi.yml`](../openapi.yml)), un mock HTTP del padrón y un frontend en Next.js 16 + TypeScript. Plan, specs y diseño en `openspec/changes/archive/2026-11-29-test-vu-02/` y specs vigentes en `openspec/specs/`.

## Cómo levantarlo

```bash
# 1. PostgreSQL 16 (localhost:5432)
docker compose up -d

# 2. Backend (http://localhost:8080) — siempre Java 21
cd backend
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
./mvnw spring-boot:run

# 3. Frontend (http://localhost:3000), en otra terminal
cd frontend
cp .env.local.example .env.local   # NEXT_PUBLIC_API_URL=http://localhost:8080
pnpm install
pnpm dev
```

La app queda en http://localhost:3000/solicitudes. El mock del padrón corre dentro del backend (`/mock/padron`); para un padrón real se cambia `padron.base-url` y `padron.mock.enabled=false` en `application.yml`.

## Swagger

http://localhost:8080/swagger-ui.html

Swagger UI carga el contrato `openapi.yml` (servido en http://localhost:8080/openapi.yml), el mismo archivo del que `openapi-generator` genera las interfaces y DTOs del backend y `openapi-typescript` los tipos del frontend.

## Cómo probar

- Plan de pruebas: [docs/PRUEBAS.md](PRUEBAS.md)
- Colección Postman: [docs/postman/test-vu-02.postman_collection.json](postman/test-vu-02.postman_collection.json) — `npx newman run docs/postman/test-vu-02.postman_collection.json`

Última corrida completa: Newman 42/42 requests y 83/83 assertions OK, 14/14 pasos de pantalla OK y 4/4 casos fuera de la colección (persistencia tras reinicio, concurrencia, cambio de día y logs sin datos personales).

El resultado depende del último dígito del documento, por el mock:

| Dígito | Mock | Estado resultante |
|---|---|---|
| `0` | `coincide: false` | `RECHAZADA` |
| `7` | 503 en el intento 1, luego `coincide: true` | `APROBADA` tras 1 reintento |
| `8` | tarda 3 s | `REVISION_MANUAL` por timeout |
| `9` | 503 siempre | `REVISION_MANUAL` tras 3 intentos |
| resto | `coincide: true` | `APROBADA` |

## Endpoints

Errores en `application/problem+json` (RFC 7807) con la propiedad `codigo`.

| Método | Ruta | Request | Respuestas |
|---|---|---|---|
| `POST` | `/api/solicitudes` | `{"numeroDocumento":"30111222","nombreCompleto":"Ana Pérez"}` — documento de 7 u 8 dígitos; nombre de 3 a 120 caracteres después de recortar | `201` solicitud con estado resultante e historial, header `Location` · `400` `VALIDACION` · `422` `LIMITE_DIARIO_EXCEDIDO` |
| `GET` | `/api/solicitudes` | Query opcional: `estado` (`PENDIENTE`, `APROBADA`, `RECHAZADA`, `REVISION_MANUAL`), `page` (≥ 0, default 0), `size` (1–100, default 20) | `200` página `{content, page, size, totalElements, totalPages}`, más reciente primero · `400` `VALIDACION` |
| `GET` | `/api/solicitudes/{id}` | `id` UUID en la ruta | `200` solicitud con historial · `400` `VALIDACION` (id que no es UUID) · `404` `SOLICITUD_NO_ENCONTRADA` |
| `POST` | `/api/solicitudes/{id}/resolucion` | `{"decision":"APROBADA","motivo":"Documentación verificada por operador"}` — decisión `APROBADA` o `RECHAZADA`; motivo de 3 a 500 caracteres | `200` solicitud resuelta · `400` `VALIDACION` · `404` `SOLICITUD_NO_ENCONTRADA` · `409` `TRANSICION_INVALIDA` (no está en `REVISION_MANUAL` o la resolvieron en paralelo) |

## Arquitectura

```mermaid
flowchart LR
    subgraph Navegador
        UI["Frontend Next.js :3000<br/>listado, alta y detalle"]
    end

    C[["openapi.yml"]]
    GEN["openapi-generator<br/>SolicitudesApi + DTOs"]
    TS["openapi-typescript<br/>api-types.ts"]

    subgraph Backend["Backend Spring Boot :8080"]
        SW["Swagger UI<br/>/swagger-ui.html"]
        CTRL["SolicitudesController<br/>implementa SolicitudesApi"]
        VAL["Bean Validation<br/>+ reglas del service"]
        SVC["SolicitudService<br/>alta, consulta, listado, resolución"]
        DOM["Solicitud + EstadoSolicitud<br/>transiciones e historial"]
        VER["VerificacionService<br/>máx. 3 intentos, sin reintento en timeout"]
        PC["PadronHttpClient<br/>timeout 2 s, header X-Intento"]
        MOCK["PadronMockController<br/>/mock/padron"]
        REPO["SolicitudRepository<br/>+ BloqueoPorDocumento"]
        EH["GlobalExceptionHandler<br/>ProblemDetail + codigo"]
    end

    DB[("PostgreSQL 16<br/>Flyway V1__init.sql")]

    C --> GEN --> CTRL
    C --> TS --> UI
    C -->|"servido como /openapi.yml"| SW

    UI -->|"HTTP JSON, CORS localhost:3000"| CTRL
    CTRL --> VAL --> SVC
    SVC --> DOM
    SVC --> REPO --> DB
    SVC --> VER --> PC -->|"HTTP POST /verificaciones"| MOCK
    CTRL -.->|"excepciones"| EH
    EH -.->|"application/problem+json"| UI
```

## Secuencia de un request

Alta de solicitud: caso feliz y casos de error (límite diario y padrón caído).

```mermaid
sequenceDiagram
    autonumber
    actor Op as Operador
    participant FE as AltaSolicitudForm
    participant API as SolicitudesController
    participant S as SolicitudService
    participant DB as PostgreSQL
    participant V as VerificacionService
    participant P as PadronMockController
    participant EH as GlobalExceptionHandler

    Op->>FE: Documento y nombre, Enviar
    FE->>FE: Valida en cliente
    FE->>API: POST /api/solicitudes
    API->>S: crear(documento, nombre)
    Note over S,DB: TX1 con advisory lock por documento
    S->>DB: COUNT solicitudes del documento hoy
    alt ya tiene 3 hoy
        S-->>EH: LimiteDiarioExcedidoException
        EH-->>FE: 422 LIMITE_DIARIO_EXCEDIDO
        FE-->>Op: Mensaje del límite, conserva los datos
    else menos de 3
        S->>DB: INSERT PENDIENTE + historial inicial
        Note over S,P: Sin transacción abierta
        S->>V: verificar(solicitud)
        loop hasta 3 intentos, solo ante 5xx o error de conexión
            V->>P: POST /mock/padron/verificaciones (X-Intento)
            alt coincide
                P-->>V: 200 coincide true
            else falla
                P-->>V: 503, espera 100 ms y reintenta
            end
        end
        V-->>S: APROBADA o REVISION_MANUAL, con motivo
        Note over S,DB: TX2
        S->>DB: UPDATE estado + historial
        S-->>API: Solicitud con historial
        API-->>FE: 201 Created + Location
        FE-->>Op: Navega al detalle
    end
```

Resolución manual con conflicto:

```mermaid
sequenceDiagram
    autonumber
    actor Op as Operador
    participant FE as PantallaDetalle
    participant API as SolicitudesController
    participant S as SolicitudService
    participant DB as PostgreSQL
    participant EH as GlobalExceptionHandler

    Op->>FE: Motivo y Aprobar
    FE->>API: POST /api/solicitudes/ID/resolucion
    API->>S: resolver(id, decision, motivo)
    S->>DB: SELECT solicitud
    alt está en REVISION_MANUAL
        S->>DB: UPDATE con version + historial
        API-->>FE: 200 solicitud APROBADA
        FE-->>Op: Estado nuevo, oculta las acciones
    else ya resuelta o conflicto de versión
        S-->>EH: TransicionInvalidaException
        EH-->>FE: 409 TRANSICION_INVALIDA
        FE->>API: GET /api/solicitudes/ID
        FE-->>Op: Mensaje de error y estado recargado
    end
```

## Decisiones y justificación

| Decisión | Por qué | Alternativa descartada |
|---|---|---|
| Contract-first con `openapi.yml` en la raíz | Back, front y Swagger salen del mismo archivo; no pueden desalinearse | Code-first con anotaciones springdoc |
| Validación en dos capas: Bean Validation de los DTOs generados + reglas del service (nombre de 3 a 120 tras `strip`, decisión válida) | El contrato valida formato; el service valida lo que depende del recorte. Jackson además rechaza números y booleanos donde va texto (`JacksonConfig`) | Validar solo en el front o solo a mano en el controller |
| Manejo centralizado con `GlobalExceptionHandler` (extiende `ResponseEntityExceptionHandler`) | Un único lugar traduce excepciones de dominio y de Spring (JSON inválido, tipos, 405) a HTTP | `try/catch` en cada endpoint |
| Formato de error RFC 7807 (`ProblemDetail`) con `codigo` y `errores[]` por campo | Estándar de Spring 6; el front decide por `codigo`, no por el texto | Formato de error propio |
| Verificación síncrona en el `POST`, sin transacción abierta durante la llamada (TX1 → padrón → TX2) | La respuesta trae el estado final sin retener conexiones ni locks hasta 3 × 2 s | Cola asíncrona con polling; una sola transacción alrededor de todo |
| Reintentos propios: 3 intentos ante 5xx/conexión, backoff 100 ms; timeout y 4xx sin reintento | Explícito y testeable; un timeout no se reintenta para que el alta no tarde más de ~2 s | Resilience4j o Spring Retry |
| Límite diario con `pg_advisory_xact_lock` por documento, día en zona de Buenos Aires con `Clock` inyectado | Correcto ante altas concurrentes del mismo documento sin bloquear otros; el corte de día es testeable | `SERIALIZABLE` con reintentos; `LocalDate.now()` del servidor |
| `@Version` en la resolución manual | De dos resoluciones simultáneas solo una tiene efecto; la otra recibe 409 | Lock pesimista |
| Flyway + `ddl-auto=validate` | Esquema versionado (lo pide la spec de persistencia); Hibernate solo valida | `ddl-auto=update` |
| CORS solo para `http://localhost:3000` (configurable en `onboarding.cors-origenes`) | El front llama directo al back desde el navegador sin abrir a cualquier origen | `allowedOrigins("*")` o proxy en Next.js |
| Tests: unitarios de dominio y verificación + integración MockMvc contra PostgreSQL real (Testcontainers) | El advisory lock y `timestamptz` solo se prueban de verdad en PostgreSQL | H2 en memoria |
| Logs sin datos personales: documento enmascarado (`****1222`), sin nombres | Lo exige la regla del proyecto | Loguear el request completo |

## Tests

Última corrida: backend 63/63 en verde (`./mvnw test`, Java 21) y frontend 22/22 en verde (`pnpm test`), con `pnpm lint` limpio.

| Clase | Tests | Qué cubre |
|---|---|---|
| `SolicitudTest` | 9 | Alta en `PENDIENTE` con historial inicial, transiciones permitidas, resueltas inmutables, no vuelve a `PENDIENTE` |
| `VerificacionServiceTest` | 7 | Coincide / no coincide, reintento tras 503, 3 fallas → revisión manual sin cuarta llamada, timeout y 4xx sin reintento, documento enmascarado para logs |
| `CalendarioOnboardingTest` | 1 | Corte del día en Buenos Aires |
| `ConcurrenciaTest` | 2 | Dos altas simultáneas con 2 previas → un 201 y un 422; resoluciones simultáneas → una sola gana |
| `SolicitudRepositoryTest` | 1 | Conteo diario con el día de Buenos Aires (Testcontainers) |
| `PadronHttpClientTest` | 6 | Cliente HTTP real: `X-Intento`, 5xx, 4xx, timeout que corta a los 2 s, servidor caído |
| `PadronMockControllerTest` | 5 | Reglas del mock por último dígito (0, 7, 8, 9, resto) |
| `SolicitudesApiTest` | 32 | Todos los escenarios de la API con MockMvc: alta por cada camino del padrón, validaciones 400 (incluye números o booleanos donde va texto), límite 422, consulta 404, listado y filtros, resolución 200/404/409, formato ProblemDetail |
| Frontend (Vitest) | 22 | Validación de documento y nombre (con recorte), cliente de API (URL del listado, ProblemDetail con errores por campo, sin conexión), detalle con historial y acciones solo en `REVISION_MANUAL` con motivo obligatorio |

## Con más tiempo

1. Verificación asíncrona (outbox + worker) para que el alta responda al instante y se reintente en segundo plano, con circuit breaker si el padrón se cae.
2. Autenticación de operadores y auditoría de quién resolvió cada solicitud.
3. Métricas de intentos, timeouts y latencia del padrón (Actuator + Micrometer) y alertas.
4. Tests end-to-end de las pantallas con Playwright en CI.
5. Búsqueda por documento en el listado.
