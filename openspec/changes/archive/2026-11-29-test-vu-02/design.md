# Design

## Context

Repo greenfield: solo existen `docs/ENUNCIADO.md` y la configuración de OpenSpec. Motivación en `proposal.md`; comportamiento en `specs/`.

Entorno verificado en la Mac:
- Se usa **Java 21** (Temurin 21.0.13 en `/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home`, verificado con `mvn -v`). `mvn` usa por defecto Homebrew OpenJDK 27 y `java` no está en el PATH, así que siempre se exporta `JAVA_HOME` a Temurin 21 (función `j21` del `.zshrc` o la ruta directa).
- Maven 3.10.2, Node 26, pnpm y Docker instalados (`psql` no está; se usa el contenedor).
- Tiempo del ejercicio: 40 minutos → se privilegia lo simple y explícito.

## Goals / Non-Goals

**Goals:**
- Contrato OpenAPI único que genera las interfaces del backend y los tipos del frontend.
- Verificación síncrona en el alta con reintentos y timeout acotados y testeables sin red externa.
- Límite diario y resolución manual correctos ante concurrencia.

**Non-Goals:**
- Autenticación/autorización de operadores.
- Reproceso automático de solicitudes que quedan en `PENDIENTE` por caída del backend a mitad de la verificación.
- Verificación asíncrona (colas, workers, polling).
- Despliegue productivo.

## Decisions

### Estructura del monorepo
```
openapi.yml              # contrato único
docker-compose.yml       # postgres:16 (db onboarding, user/pass onboarding)
backend/                 # Spring Boot 3.5.x, paquete com.practica.onboarding
  src/main/java/.../
    api/                 # controllers que implementan interfaces generadas + manejo de errores
    application/         # SolicitudService, VerificacionService
    domain/              # Solicitud, HistorialEstado, EstadoSolicitud (reglas de transición)
    infrastructure/      # repositorios JPA, PadronClient (RestClient), mock del padrón
  src/main/resources/db/migration/V1__init.sql
frontend/                # Next.js (App Router) + TypeScript, pnpm
  src/app/solicitudes/{page.tsx, nueva/page.tsx, [id]/page.tsx}
  src/lib/api.ts         # cliente fetch tipado con tipos de openapi-typescript
```

### Contract-first
`openapi.yml` en la raíz es la fuente de verdad. Backend: `openapi-generator-maven-plugin` (generator `spring`, `interfaceOnly=true`, `useSpringBoot3=true`, `useTags=true`) genera interfaces y DTOs en `target/generated-sources`; los controllers las implementan. El yml se copia al classpath (`static/openapi.yml`) y springdoc sirve Swagger UI apuntando a él (`springdoc.swagger-ui.url=/openapi.yml`), así la doc muestra exactamente el contrato. Frontend: `openapi-typescript ../openapi.yml -o src/lib/api-types.ts`.
Alternativa descartada: code-first con anotaciones springdoc, porque el pedido es contract-first.

### Endpoints
- `POST /api/solicitudes` → `201` + `Location`
- `GET /api/solicitudes/{id}` → `200` con historial
- `GET /api/solicitudes?estado=&page=&size=` → `200` página
- `POST /api/solicitudes/{id}/resolucion` → `200`
- Mock: `POST /mock/padron/verificaciones` `{numeroDocumento, nombreCompleto}` → `{coincide}` (fuera de `/api`, excluido del contrato público)

Errores en RFC 7807 (`ProblemDetail` de Spring) con propiedad extra `codigo` (`VALIDACION`, `LIMITE_DIARIO_EXCEDIDO`, `SOLICITUD_NO_ENCONTRADA`, `TRANSICION_INVALIDA`). `id` es UUID. Se usa `POST .../resolucion` en lugar de `PATCH` del estado porque es una acción de negocio con motivo, no una edición libre.

### Modelo de datos (Flyway `V1__init.sql`)
- `solicitud(id uuid pk, numero_documento varchar(8), nombre_completo varchar(120), estado varchar(20) check, fecha_creacion timestamptz, fecha_actualizacion timestamptz, version bigint)` + índice `(numero_documento, fecha_creacion)` + índice `(estado, fecha_creacion desc)`.
- `historial_estado(id bigserial pk, solicitud_id uuid fk, fecha timestamptz, estado_anterior varchar(20) null, estado_nuevo varchar(20), motivo varchar(500))` + índice por `solicitud_id`.
JPA con `ddl-auto=validate`. Las reglas de transición viven en el enum/entidad de dominio (`Solicitud.transicionarA(nuevo, motivo)` lanza si no es válida y agrega la entrada de historial), así no hay forma de cambiar estado sin historial.

### Flujo del alta y transacciones
1. TX1: `pg_advisory_xact_lock(hashtext(numeroDocumento))` → contar solicitudes del documento con `fecha_creacion` en `[inicio del día, inicio del día siguiente)` en `America/Argentina/Buenos_Aires` → si ≥ 3, `422` → insertar en `PENDIENTE` + historial → commit.
2. Sin transacción abierta: `VerificacionService` llama al padrón.
3. TX2: cargar la solicitud, `transicionarA(resultado, motivo)` → commit. Responder `201`.
No se mantiene la transacción (ni la conexión) abierta durante la llamada externa. El advisory lock serializa solo altas del mismo documento.
Alternativas: `SERIALIZABLE` (requiere reintentos por fallas de serialización) o tabla contador con `SELECT ... FOR UPDATE` (más esquema); el advisory lock es lo más simple y correcto.

### Reintentos y timeout
`PadronClient` con `RestClient` + `JdkClientHttpRequestFactory` (connect timeout 1s, read timeout 2s). Loop explícito en `VerificacionService`: hasta `maxIntentos=3`, backoff fijo de 100 ms; reintenta solo 5xx y errores de conexión; un timeout (`HttpTimeoutException`/`ResourceAccessException` causada por timeout) corta y deriva a `REVISION_MANUAL`; un 4xx deriva a `REVISION_MANUAL` sin reintentar. Valores en `application.yml` (`padron.base-url`, `padron.timeout`, `padron.max-intentos`).
Alternativa descartada: Resilience4j/Spring Retry; agrega dependencia y configuración para un loop de pocas líneas que queda más claro y testeable.

### Mock del padrón
`@RestController` dentro del mismo backend en `/mock/padron`, activo con la propiedad `padron.mock.enabled=true` (default en local). El backend lo llama por HTTP a `padron.base-url=http://localhost:8080/mock/padron`, así timeouts y errores son reales. Reglas por último dígito según la spec; el caso `7` no guarda estado: `PadronClient` manda `X-Intento: n` y el mock falla solo cuando `n = 1`.

### Logs y datos personales
Documento y nombre son datos personales: los logs muestran el documento enmascarado (`****1222`) y nunca el nombre; los ids de solicitud (UUID) son lo único que viaja en URLs.

### Resolución manual y concurrencia
`@Version` en `Solicitud` (optimistic locking). Si dos resoluciones compiten, la segunda recibe `ObjectOptimisticLockingFailureException` → `409 TRANSICION_INVALIDA`.

### Listado
Spring Data `Page` con `findByEstado` / `findAll`, `Sort.by(fechaCreacion).descending()`; mapeo a un DTO de página propio del contrato (`content, page, size, totalElements, totalPages`) para no exponer la forma de `Page` de Spring.

### CORS y configuración del front
Backend habilita CORS para `http://localhost:3000` en `/api/**`. Frontend usa `NEXT_PUBLIC_API_URL` (default `http://localhost:8080`). Las páginas son client components que llaman a la API con el cliente tipado; el estado de filtro/página vive en `searchParams`. En Next 16, `useSearchParams` va dentro de un `<Suspense>` (si no, `pnpm build` falla) y el detalle lee el id con `useParams()`.

### Versiones fijadas
Spring Boot 3.5.16 (gestiona Flyway 11.7.2, Testcontainers 1.21.4 compatible con Docker 29, PostgreSQL 42.7.11), `flyway-database-postgresql` (obligatorio desde Flyway 10), springdoc 2.8.17 (la 3.x es para Boot 4), openapi-generator 7.28.0. Front: Next 16.4.6, eslint-config-next 16.4.6, ESLint 10, openapi-typescript 7, Vitest, Prettier 3.

### Errores de validación
El `@RestControllerAdvice` mapea a `400` con `codigo=VALIDACION`: `MethodArgumentNotValidException`, `HandlerMethodValidationException` (las interfaces generadas llevan `@Validated`), `MethodArgumentTypeMismatchException` (p. ej. `estado=OTRO`) y `HttpMessageNotReadableException` (JSON inválido o enum desconocido). `nombreCompleto` se recorta antes de validar.

### Tests
- Backend:
  - Unit tests del dominio (transiciones) y de `VerificacionService` con un `PadronClient` falso (éxito, falla+éxito, 3 fallas, timeout, 4xx).
  - `PadronClient` contra un `com.sun.net.httpserver.HttpServer` del JDK en puerto aleatorio (OK, 503, 4xx, demora 3 s), para probar timeouts reales sin dependencias extra.
  - Reglas del mock con MockMvc sobre `PadronMockController`.
  - Tests de integración `@SpringBootTest` + Testcontainers (`@ServiceConnection`) + `MockMvc` para cada endpoint, límite diario (incluida concurrencia) y resolución, con `PadronClient` reemplazado por un stub controlado por test (MockMvc no levanta servidor, así que no puede llamar al mock por HTTP).
- Frontend: Vitest + Testing Library para validación del formulario y visibilidad de acciones según estado.

## Risks / Trade-offs

- [Maven usa Java 27 por defecto] → `<java.version>21</java.version>` (`maven.compiler.release=21`) y `maven-enforcer-plugin` con `requireJavaVersion [21,22)`, para que compilar con otra versión falle con un mensaje claro; antes de `./mvnw`, exportar `JAVA_HOME=$(/usr/libexec/java_home -v 21)` (o `j21`). En IntelliJ, Project SDK = temurin-21.
- [Docker necesario para Postgres y Testcontainers] → `docker compose up -d` antes de levantar; si Docker no corre, los tests de integración fallan con mensaje claro.
- [Peor caso del alta: 3 intentos que tardan ~1,9 s y fallan con 503 ≈ 6 s] → aceptable para el ejercicio; el timeout por intento acota cada llamada. Si hiciera falta, se agrega un deadline total.
- [`-Xlint:all` con `failOnWarning` frena el build por `this-escape` en entidades/código generado] → `-Xlint:all,-processing,-this-escape`.
- [Advisory lock vía `@Query` nativa con retorno `void` tiene problemas de mapeo] → ejecutarlo con `JdbcTemplate` dentro de la transacción.
- [Crash entre TX1 y TX2 deja la solicitud en `PENDIENTE` sin verificar] → fuera de alcance; se documenta como mejora (job de reproceso).
- [Interpretación de "reintentá hasta 3 veces" y "tarda más de 2 segundos"] → se asume 3 intentos en total y timeout de 2s por intento sin reintento; ambos configurables por propiedades.
- [Mock dentro del mismo proceso] → comparte el pool de hilos del servidor; con la demora de 3s no es problema a esta escala.
- [El límite diario cuenta solicitudes en cualquier estado, incluidas las rechazadas] → es la lectura literal del enunciado; cambiarlo afecta solo la consulta de conteo.
