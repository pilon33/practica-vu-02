# Tasks

## 1. Infraestructura y contrato

- [x] 1.1 Crear `docker-compose.yml` con `postgres:16` (db/user/pass `onboarding`, puerto 5432, healthcheck) y sumar `target/`, `node_modules/`, `.next/` y `.env.local` al `.gitignore`; verificar con `docker compose up -d` que el contenedor queda `healthy`
- [x] 1.2 Escribir `openapi.yml` en la raíz con los 4 endpoints, esquemas (`SolicitudCreate`, `Solicitud`, `SolicitudResumen`, `HistorialEstado`, `EstadoSolicitud`, `ResolucionManual`, `PaginaSolicitudes`) y `ProblemDetail` con `codigo`; verificar que valida con `pnpm dlx @redocly/cli lint openapi.yml` (lint recortable si falta tiempo)

## 2. Backend: scaffolding

- [x] 2.1 Crear `backend/` (Spring Boot 3.5.16, Java 21, Maven Wrapper) con web, validation, data-jpa, jdbc, flyway + `flyway-database-postgresql`, postgresql, springdoc 2.8.17, testcontainers; `java.version=21`, `maven-enforcer-plugin` con `requireJavaVersion [21,22)` y `maven-compiler-plugin` con `-Xlint:all,-processing,-this-escape` + `failOnWarning=true`; verificar que `JAVA_HOME=$(/usr/libexec/java_home -v 21) ./mvnw -q compile` pasa y que con Java 27 el enforcer falla
- [x] 2.2 Configurar `openapi-generator-maven-plugin` 7.28.0 (interfaceOnly, useSpringBoot3, useJakartaEe, useTags, openApiNullable=false) sobre `../openapi.yml` y copiar el yml a `static/`; verificar que `./mvnw compile` genera las interfaces en `target/generated-sources` sin warnings
- [x] 2.3 Configurar `application.yml` (datasource, `ddl-auto=validate`, `padron.*`, `springdoc.swagger-ui.url=/openapi.yml`, CORS para `localhost:3000`) y verificar que la app arranca contra el Postgres de compose y Swagger UI carga en `http://localhost:8080/swagger-ui.html`

## 3. Backend: dominio y persistencia

- [x] 3.1 Crear `V1__init.sql` (tablas `solicitud`, `historial_estado`, índices y check de estado) y verificar que Flyway la aplica al arrancar
- [x] 3.2 Implementar `EstadoSolicitud`, `Solicitud` (con `@Version` y `transicionarA` que agrega historial) e `HistorialEstado`, con unit tests de transiciones válidas e inválidas (estados finales inmutables) en verde
- [x] 3.3 Implementar repositorios (conteo diario por documento, paginado por estado, advisory lock con `JdbcTemplate`) y verificar con un test Testcontainers que el conteo respeta el día en `America/Argentina/Buenos_Aires`

## 4. Backend: verificación contra el padrón

- [x] 4.1 Implementar el mock `/mock/padron/verificaciones` con las reglas por último dígito (0, 7 según `X-Intento`, 8, 9, resto) y verificar con un test MockMvc cada regla
- [x] 4.2 Implementar `PadronClient` con `RestClient` (connect 1s, read 2s configurables, header `X-Intento`) y verificar contra un `HttpServer` del JDK que distingue respuesta OK, 5xx, 4xx y timeout
- [x] 4.3 Implementar `VerificacionService` (máx. 3 intentos, backoff 100 ms, sin reintento en timeout/4xx, motivos de la spec, logs con documento enmascarado) con unit tests: éxito, no coincide, falla+éxito (2 llamadas), 3 fallas (no hay 4.ª), timeout, 4xx

## 5. Backend: casos de uso y API

- [x] 5.1 Implementar `SolicitudService.crear` (recorte del nombre, TX1 con advisory lock y límite diario → verificación fuera de TX → TX2 con transición) y verificar con test de integración (stub de `PadronClient`) que cada resultado del padrón termina en el estado esperado con las entradas de historial correctas
- [x] 5.2 Implementar consulta por id, listado paginado con filtro y `resolver` (solo desde `REVISION_MANUAL`, optimistic locking) con tests de integración de cada escenario de la spec
- [x] 5.3 Implementar los controllers sobre las interfaces generadas y el `@RestControllerAdvice` con `ProblemDetail` + `codigo` (400 para `MethodArgumentNotValidException`, `HandlerMethodValidationException`, `MethodArgumentTypeMismatchException` y `HttpMessageNotReadableException`; 404; 409; 422); verificar con MockMvc los códigos HTTP, `Location` y el formato `application/problem+json`
- [x] 5.4 Test de integración de concurrencia: 2 altas simultáneas con 2 previas → una `201` y una `422`; 2 resoluciones simultáneas → una `200` y una `409` (la parte de resoluciones es recortable si falta tiempo)
- [x] 5.5 Verificar `./mvnw verify` completo en verde y, con la app levantada, que el alta con documento terminado en 8 responde en menos de 3 s

## 6. Frontend

- [x] 6.1 Crear `frontend/` con Next.js 16 (App Router, TypeScript, pnpm), generar `src/lib/api-types.ts` con `openapi-typescript ../openapi.yml` (script `pnpm gen:api`), sumar ESLint con la config oficial de Next.js + Prettier (`eslint-config-prettier`) y los scripts `lint`, `lint:fix`, `format` y `test` (Vitest), excluyendo `api-types.ts`; verificar `pnpm lint` y `pnpm build` sin errores
- [x] 6.2 Implementar `src/lib/api.ts` (fetch tipado, `NEXT_PUBLIC_API_URL`, parseo de `ProblemDetail`) y `src/lib/validacion.ts`, y verificar con tests Vitest el mapeo de errores y la validación
- [x] 6.3 Implementar `/solicitudes` (tabla, selector de estado, paginación en la URL con `useSearchParams` dentro de `<Suspense>`, mensaje "No hay solicitudes", clic a detalle) y verificar que `pnpm build` pasa y que filtra contra el backend
- [x] 6.4 Implementar `/solicitudes/nueva` (validación en cliente, botón "Verificando…", error 422 conservando datos, redirección al detalle) y verificar el flujo contra el backend
- [x] 6.5 Implementar `/solicitudes/[id]` con `useParams()` (datos, historial, acciones solo en `REVISION_MANUAL` con motivo obligatorio, manejo de 409 y 404) con test Vitest de la visibilidad de acciones según estado (recortable si falta tiempo)

## 7. Integración

- [x] 7.1 Recorrido punta a punta con backend + frontend + Postgres: crear documentos terminados en 1, 0, 7, 8 y 9, verificar estados resultantes, resolver manualmente uno en `REVISION_MANUAL` y confirmar que un cuarto alta del mismo documento en el día muestra el error de límite
- [x] 7.2 Documentar en `README.md` cómo levantar (`docker compose up -d`, `export JAVA_HOME=$(/usr/libexec/java_home -v 21)` o `j21` + `./mvnw spring-boot:run`, `pnpm dev`), las URLs y las reglas del mock, y verificar que los comandos funcionan tal como están escritos

## Workflow follow-up

- Archivar el cambio con `/openspec-archive-change test-vu-02` una vez verificada la implementación.
