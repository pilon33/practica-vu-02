# Proposal

## Why

Hay que registrar solicitudes de onboarding (documento + nombre completo) y verificar la identidad contra un servicio externo de padrón que no es confiable: a veces falla y a veces tarda. Hace falta un flujo con estados, reintentos acotados, salida a revisión manual y trazabilidad completa de cada cambio de estado, todo persistido en PostgreSQL y operable desde una pantalla (ver `docs/ENUNCIADO.md`).

## What Changes

- Nuevo backend `backend/` (Java 21, Spring Boot 3.5.x, Maven) con API REST contract-first definida en `openapi.yml`.
- Alta de solicitud de onboarding que queda en `PENDIENTE` y dispara la verificación contra el padrón.
- Verificación contra el padrón con hasta 3 intentos ante fallas y timeout de 2 segundos; el resultado lleva la solicitud a `APROBADA`, `RECHAZADA` o `REVISION_MANUAL`.
- Mock del servicio de padrón (coincide / no coincide / falla / tarda) con comportamiento determinístico por documento para poder probar cada camino.
- Resolución manual (aprobar o rechazar con motivo) solo para solicitudes en `REVISION_MANUAL`; las solicitudes resueltas son inmutables.
- Historial de cambios de estado (fecha, estado anterior, estado nuevo, motivo).
- Límite de 3 solicitudes por documento por día.
- Consulta por id con historial y listado paginado con filtro por estado.
- Persistencia en PostgreSQL con migraciones versionadas; `docker-compose.yml` para levantar la base.
- Nuevo frontend `frontend/` (Next.js + React + TypeScript) con listado filtrable, alta y detalle con historial y acciones de aprobar/rechazar.

## Capabilities

### New Capabilities

- `solicitudes-onboarding`: ciclo de vida de una solicitud de onboarding — alta, validaciones, límite diario por documento, máquina de estados, historial, consulta, listado paginado/filtrado y resolución manual.
- `verificacion-identidad`: integración con el servicio externo de padrón — interpretación de la respuesta, reintentos ante fallas, timeout y derivación a revisión manual, incluido el mock del servicio.
- `onboarding-ui`: pantallas web para operar las solicitudes — listado filtrable por estado con paginación, formulario de alta y detalle con historial y acciones manuales.

### Modified Capabilities

_Ninguna (no hay specs existentes)._

## Impact

- Código nuevo: `backend/`, `frontend/`, `openapi.yml` en la raíz (fuente única del contrato), `docker-compose.yml`.
- API pública nueva bajo `/api/solicitudes` (documentada con Swagger UI).
- Dependencias: Spring Web, Spring Data JPA, Flyway, driver PostgreSQL, springdoc-openapi, openapi-generator-maven-plugin, Testcontainers; en el front Next.js, openapi-typescript y Vitest.
- Infraestructura local: PostgreSQL 16 vía Docker (puerto 5432), backend en 8080, frontend en 3000.
