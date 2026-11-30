# Arquitectura — test-vu-02: Onboarding con verificación contra servicio externo

Fuente: `docs/ENUNCIADO.md` y `openspec/changes/archive/2026-11-29-test-vu-02/` (proposal, specs, design, tasks).

## Qué se va a construir

Una API REST en Spring Boot (Java 21) para registrar solicitudes de onboarding (documento + nombre). Al crearlas, la API verifica la identidad contra un padrón externo (un mock por HTTP que a veces falla o tarda) con hasta 3 intentos y 2 s de timeout. Cada solicitud termina en `APROBADA`, `RECHAZADA` o `REVISION_MANUAL`, y las que quedan en revisión manual las aprueba o rechaza un operador. Cada cambio de estado queda en un historial en PostgreSQL, y un mismo documento no puede tener más de 3 solicitudes por día. Un frontend en Next.js ofrece el listado filtrable, el alta y el detalle con historial y acciones. El contrato `openapi.yml` es la fuente única de verdad para el back y el front.

## Estructura final del repo

```
practica-vu-02/
├── .gitignore                         EXISTENTE (se agregan target/, node_modules/, .next/)
├── .gitattributes                     EXISTENTE
├── README.md                          EXISTENTE (se completa: cómo levantar, URLs, reglas del mock)
├── CLAUDE.md                          EXISTENTE
├── FLUJO-COPIAR-PEGAR.md              EXISTENTE
├── openapi.yml                        NUEVO  contrato único (back + front)
├── docker-compose.yml                 NUEVO  postgres:16
├── docs/
│   ├── ENUNCIADO.md                   EXISTENTE
│   └── ARQUITECTURA.md                NUEVO  este documento
├── openspec/changes/test-vu-02/       EXISTENTE (proposal, design, tasks, specs/)
├── backend/                           NUEVO
│   ├── pom.xml                        Spring Boot 3.5.x, Java 21, enforcer [21,22), openapi-generator
│   ├── mvnw, .mvn/wrapper/
│   └── src/
│       ├── main/java/com/practica/onboarding/
│       │   ├── OnboardingApplication.java
│       │   ├── api/
│       │   │   ├── SolicitudesController.java      implementa SolicitudesApi (generada)
│       │   │   ├── SolicitudMapper.java            entidad ↔ DTOs generados
│       │   │   └── GlobalExceptionHandler.java     ProblemDetail + codigo
│       │   ├── application/
│       │   │   ├── SolicitudService.java           alta (TX1 → verificación → TX2), consulta, listado, resolución
│       │   │   ├── VerificacionService.java        reintentos + timeout → ResultadoVerificacion
│       │   │   ├── CalendarioOnboarding.java       "hoy" en America/Argentina/Buenos_Aires sobre un Clock UTC
│       │   │   ├── Documentos.java                 enmascarado del documento para logs (****1222)
│       │   │   └── excepciones/                    LimiteDiarioExcedido, SolicitudNoEncontrada, Validacion
│       │   ├── domain/
│       │   │   ├── EstadoSolicitud.java            enum + transiciones permitidas
│       │   │   ├── Solicitud.java                  @Entity, @Version, transicionarA(estado, motivo)
│       │   │   ├── HistorialEstado.java            @Entity
│       │   │   └── TransicionInvalidaException.java
│       │   ├── infrastructure/
│       │   │   ├── SolicitudRepository.java        conteo diario, findByEstado paginado, detalle con historial
│       │   │   ├── BloqueoPorDocumento.java        pg_advisory_xact_lock(hashtext(documento))
│       │   │   ├── padron/PadronClient.java        interfaz verificar(documento, nombre, intento)
│       │   │   ├── padron/PadronHttpClient.java    RestClient (connect 1s / read 2s), header X-Intento
│       │   │   ├── padron/PadronException.java     sealed: NoDisponible, Timeout, Rechazo
│       │   │   ├── padron/PadronProperties.java    @ConfigurationProperties("padron")
│       │   │   └── padron/mock/PadronMockController.java   /mock/padron (reglas por último dígito)
│       │   └── config/
│       │       ├── JacksonConfig.java              rechaza números y booleanos donde el contrato pide texto
│       │       ├── OnboardingProperties.java       zona horaria, límite diario, orígenes CORS
│       │       └── WebConfig.java                  CORS localhost:3000 + Clock UTC
│       ├── main/resources/
│       │   ├── application.yml
│       │   └── db/migration/V1__init.sql
│       └── test/java/com/practica/onboarding/
│           ├── domain/SolicitudTest.java                       transiciones (unit)
│           ├── application/VerificacionServiceTest.java        reintentos/timeout (unit, PadronClient falso)
│           ├── application/CalendarioOnboardingTest.java       corte del día en Buenos Aires
│           ├── application/ConcurrenciaTest.java               límite diario y resolución concurrentes
│           ├── infrastructure/SolicitudRepositoryTest.java     Testcontainers
│           ├── infrastructure/padron/PadronHttpClientTest.java contra un HttpServer del JDK
│           ├── infrastructure/padron/mock/PadronMockControllerTest.java
│           ├── api/SolicitudesApiTest.java                     MockMvc + Testcontainers, todos los escenarios
│           └── support/                                        TestcontainersConfiguration, PadronStub, Documentos
└── frontend/                          NUEVO
    ├── package.json                   scripts: dev, build, test, lint, lint:fix, format, gen:api
    ├── eslint.config.mjs              config oficial de Next.js (eslint-config-next) + prettier
    ├── .prettierrc
    ├── .env.local.example             NEXT_PUBLIC_API_URL=http://localhost:8080
    ├── vitest.config.mts
    └── src/
        ├── app/
        │   ├── layout.tsx
        │   ├── page.tsx                           redirige a /solicitudes
        │   └── solicitudes/
        │       ├── page.tsx                       <Suspense> + ListadoSolicitudes
        │       ├── nueva/page.tsx                 AltaSolicitudForm
        │       └── [id]/page.tsx                  <Suspense> + PantallaDetalle
        ├── components/
        │   ├── ListadoSolicitudes.tsx             filtro + paginación en la URL (useSearchParams)
        │   ├── AltaSolicitudForm.tsx              validación cliente, errores 400/422 sin perder datos
        │   ├── PantallaDetalle.tsx                carga por useParams, 404 y 409
        │   ├── DetalleSolicitud.tsx               datos + historial + resolución solo en REVISION_MANUAL
        │   ├── EstadoBadge.tsx
        │   ├── HistorialTabla.tsx
        │   └── ResolucionForm.tsx
        └── lib/
            ├── api-types.ts                       GENERADO por openapi-typescript
            ├── api.ts                             fetch tipado + parseo de ProblemDetail
            ├── formato.ts                         fechas es-AR en hora de Buenos Aires
            └── validacion.ts                      reglas de documento y nombre (compartidas con tests)
```

## Arquitectura

```mermaid
flowchart LR
    subgraph Navegador
        UI["Frontend Next.js :3000<br/>listado, alta y detalle"]
    end

    C[["openapi.yml<br/>contrato único"]]

    subgraph Backend["Backend Spring Boot :8080"]
        CTRL["SolicitudesController<br/>implementa SolicitudesApi"]
        EH["GlobalExceptionHandler<br/>ProblemDetail + codigo"]
        SVC["SolicitudService"]
        VER["VerificacionService<br/>máx. 3 intentos, backoff 100 ms"]
        PC["PadronClient<br/>RestClient, timeout 2s"]
        REPO["SolicitudRepository<br/>JPA + advisory lock"]
        MOCK["PadronMockController<br/>/mock/padron"]
        SW["Swagger UI<br/>/swagger-ui.html"]
    end

    DB[("PostgreSQL 16<br/>solicitud<br/>historial_estado")]

    C -.->|"openapi-generator: interfaces y DTOs"| CTRL
    C -.->|"openapi-typescript: tipos"| UI
    C -.->|"servido como openapi.yml"| SW

    UI -->|"HTTP JSON /api/solicitudes"| CTRL
    CTRL --> SVC
    CTRL -.->|"errores"| EH
    SVC --> REPO
    SVC --> VER
    VER --> PC
    PC -->|"HTTP POST /mock/padron/verificaciones"| MOCK
    REPO -->|"JDBC + Flyway"| DB
```

## Flujo de un request

Alta de solicitud. Casos: feliz (coincide), falla con reintento, timeout y límite diario.

```mermaid
sequenceDiagram
    autonumber
    actor Op as Operador
    participant FE as Frontend (Next.js)
    participant API as SolicitudesController
    participant S as SolicitudService
    participant DB as PostgreSQL
    participant V as VerificacionService
    participant P as Padron mock

    Op->>FE: Completa documento y nombre, y envia
    FE->>FE: Valida en cliente: 7 u 8 digitos, nombre de 3 a 120
    FE->>API: POST /api/solicitudes
    API->>S: crear(documento, nombre)

    Note over S,DB: TX1
    S->>DB: pg_advisory_xact_lock por documento
    S->>DB: COUNT de solicitudes del documento hoy, zona Buenos Aires
    alt ya tiene 3 hoy
        DB-->>S: 3
        S-->>API: LimiteDiarioExcedido
        API-->>FE: 422 codigo LIMITE_DIARIO_EXCEDIDO
        FE-->>Op: Muestra el error y conserva los datos
    else menos de 3
        S->>DB: INSERT solicitud PENDIENTE e historial inicial
        DB-->>S: commit
    end

    Note over S,P: Sin transaccion abierta
    S->>V: verificar(solicitud)
    loop hasta 3 intentos, solo ante 5xx o error de conexion
        V->>P: POST /mock/padron/verificaciones, timeout 2s
        alt coincide true
            P-->>V: 200 coincide true
        else coincide false
            P-->>V: 200 coincide false
        else falla
            P-->>V: 503, espera 100 ms y reintenta
        else tarda mas de 2s
            P--xV: timeout, corta sin reintentar
        end
    end
    V-->>S: APROBADA, RECHAZADA o REVISION_MANUAL, con motivo

    Note over S,DB: TX2
    S->>DB: UPDATE estado con version e historial con motivo

    S-->>API: Solicitud con historial
    API-->>FE: 201 Created con Location
    FE-->>Op: Navega al detalle con estado e historial
```

Resolución manual y su caso de error:

```mermaid
sequenceDiagram
    autonumber
    actor Op as Operador
    participant FE as Frontend
    participant API as SolicitudesController
    participant S as SolicitudService
    participant DB as PostgreSQL

    Op->>FE: En el detalle escribe el motivo y pulsa Aprobar
    FE->>API: POST /api/solicitudes/ID/resolucion con decision y motivo
    API->>S: resolver(id, decision, motivo)
    S->>DB: SELECT solicitud
    alt no existe
        S-->>API: SolicitudNoEncontrada
        API-->>FE: 404 codigo SOLICITUD_NO_ENCONTRADA
    else no esta en REVISION_MANUAL o conflicto de version
        S-->>API: TransicionInvalida
        API-->>FE: 409 codigo TRANSICION_INVALIDA
        FE->>API: GET /api/solicitudes/ID para recargar el estado
    else esta en REVISION_MANUAL
        S->>DB: UPDATE estado e historial de REVISION_MANUAL a APROBADA
        API-->>FE: 200 solicitud actualizada
        FE-->>Op: Muestra APROBADA, historial nuevo y oculta las acciones
    end
```

## Decisiones

| Decisión | Por qué | Alternativa descartada |
|---|---|---|
| `openapi.yml` en la raíz como fuente única | El back y el front generan código del mismo archivo, y Swagger muestra exactamente el contrato | Code-first con anotaciones springdoc (no es contract-first) |
| Verificación síncrona dentro del `POST` | La respuesta trae el estado final; simple para 40 min y fácil de probar | Cola o worker asíncrono con polling (más piezas, fuera de alcance) |
| La transacción no queda abierta durante la llamada al padrón (TX1 → llamada → TX2) | No retiene una conexión ni locks hasta 2 s × 3 | Una sola transacción alrededor de todo |
| `pg_advisory_xact_lock` por documento para el límite diario | Serializa solo las altas del mismo documento, sin cambiar el esquema | `SERIALIZABLE` (hay que reintentar) o tabla contador con `FOR UPDATE` |
| `@Version` (optimistic locking) en la resolución manual | Si dos operadores resuelven a la vez, el segundo recibe 409 | Lock pesimista (innecesario a esta escala) |
| Bucle de reintentos propio (3 intentos, backoff de 100 ms, sin reintento en timeout ni en 4xx) | Pocas líneas, explícito y testeable con un cliente falso | Resilience4j o Spring Retry (dependencia y configuración extra) |
| Timeout de 2 s por intento con `JdkClientHttpRequestFactory` | El timeout es real a nivel HTTP y configurable | `CompletableFuture.orTimeout` (no corta la conexión) |
| Mock del padrón por HTTP dentro del mismo backend, con reglas por último dígito | Cada camino (0, 7, 8, 9) se prueba de forma determinística y se reemplaza con `padron.base-url` | Mock en memoria o con `@MockBean` (no ejercita timeouts reales) |
| Las transiciones viven en el dominio (`transicionarA` escribe el historial) | No hay forma de cambiar el estado sin registrar el historial | Lógica de estados en el service |
| Errores RFC 7807 (`ProblemDetail`) con `codigo` | Estándar de Spring 6; el front decide por `codigo`, no por el texto | Formato de error propio |
| Flyway con `ddl-auto=validate` | Esquema versionado; Hibernate solo valida | `ddl-auto=update` |
| `Clock` inyectado con zona de Buenos Aires | El "día" del límite es testeable y explícito | `LocalDate.now()` con la zona del servidor |
| Testcontainers para los tests de integración | Se prueba contra PostgreSQL real (advisory lock, `timestamptz`) | H2 (no soporta `pg_advisory_xact_lock`) |
| Client components en Next.js con filtro y página en la URL | La URL se puede compartir y el back se llama directo con CORS | Server components con proxy (más configuración) |
| Java 21 fijado con `maven-enforcer-plugin [21,22)` | La Mac usa Java 27 por defecto; el build falla con un mensaje claro si no se usa 21 | Confiar en el `JAVA_HOME` de cada terminal |

## Calidad

**Frontend**
- ESLint con la config oficial de Next.js para la versión instalada (`eslint-config-next`, flat config en `eslint.config.mjs`) + `eslint-config-prettier` para no chocar con el formateo.
- Prettier con `.prettierrc` (semi, singleQuote, printWidth 100).
- Scripts en `package.json`:
  - `"lint": "eslint ."`
  - `"lint:fix": "eslint . --fix"`
  - `"format": "prettier --write ."`
  - `"gen:api": "openapi-typescript ../openapi.yml -o src/lib/api-types.ts"`
  - `"test": "vitest run"`
- `src/lib/api-types.ts` es código generado: queda excluido de ESLint y de Prettier.
- TypeScript en modo `strict`; `pnpm build` sin errores de tipos.

**Backend**
- Sin warnings del compilador: `maven-compiler-plugin` con `<release>21</release>`, `-Xlint:all,-processing` y `<failOnWarning>true</failOnWarning>`.
- Para que el código generado no produzca warnings, el generador usa `useSpringBoot3=true`, `useJakartaEe=true`, `openApiNullable=false` y `interfaceOnly=true`.
- `maven-enforcer-plugin` exige Java `[21,22)`.
- `./mvnw verify` corre los unit tests y los tests de integración (Testcontainers) y tiene que pasar en verde.

**Comandos (Java 21 siempre)**
```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home   # o: j21
docker compose up -d
cd backend && ./mvnw verify && ./mvnw spring-boot:run
cd frontend && pnpm install && pnpm gen:api && pnpm lint && pnpm test && pnpm dev
```

## Orden de construcción

1. **Infraestructura y contrato**: `docker-compose.yml` y `openapi.yml` (validado con Redocly).
2. **Backend, scaffolding**: pom (Java 21, enforcer, generator, `-Xlint` sin warnings), `application.yml`, CORS, Swagger UI cargando el contrato.
3. **Backend, dominio y persistencia**: `V1__init.sql`, `EstadoSolicitud`, `Solicitud`, `HistorialEstado`, repositorio con conteo diario y advisory lock, con sus tests.
4. **Backend, verificación**: mock del padrón, `PadronClient` y `VerificacionService` con tests de reintentos y timeout.
5. **Backend, casos de uso y API**: `SolicitudService`, controller, `GlobalExceptionHandler`, tests de integración y de concurrencia, `./mvnw verify` en verde.
6. **Frontend**: scaffolding con ESLint, Prettier y Vitest, `gen:api`, cliente `api.ts`, listado, alta y detalle con sus tests, y `pnpm lint` y `pnpm build` en verde.
7. **Integración**: recorrido punta a punta con los dígitos 1, 0, 7, 8 y 9, resolución manual, límite diario y README actualizado.
