# practica-vu-02 — Onboarding con verificación contra servicio externo

Registro de solicitudes de onboarding (documento + nombre) que se verifican contra un padrón
externo (mock) con hasta 3 intentos y timeout de 2 s. Estados `PENDIENTE` → `APROBADA` |
`RECHAZADA` | `REVISION_MANUAL`; las que quedan en revisión manual se aprueban o rechazan a mano.
Límite de 3 solicitudes por documento por día (zona `America/Argentina/Buenos_Aires`).

- Contrato: [`openapi.yml`](openapi.yml) (fuente única; genera las interfaces del back y los tipos del front)
- Backend: `backend/` — Java 21, Spring Boot 3.5.16, Maven, PostgreSQL 16, Flyway
- Frontend: `frontend/` — Next.js 16, React 19, TypeScript, Tailwind
- Arquitectura: [`docs/ARQUITECTURA.md`](docs/ARQUITECTURA.md) · Solución: [`docs/SOLUCION.md`](docs/SOLUCION.md)
- OpenSpec: specs en `openspec/specs/`, cambio archivado en `openspec/changes/archive/2026-11-29-test-vu-02/`

## Requisitos

- Java 21 (Temurin). La terminal arranca con Java 27: el build lo rechaza con `maven-enforcer-plugin`.
- Docker (PostgreSQL y Testcontainers)
- Node 20.9+ y pnpm

## Levantar

```bash
# 1. Base de datos
docker compose up -d

# 2. Backend (http://localhost:8080)
cd backend
export JAVA_HOME=$(/usr/libexec/java_home -v 21)   # o: j21
./mvnw spring-boot:run

# 3. Frontend (http://localhost:3000), en otra terminal
cd frontend
cp .env.local.example .env.local   # opcional: NEXT_PUBLIC_API_URL=http://localhost:8080
pnpm install
pnpm dev
```

## URLs

| Qué | URL |
|---|---|
| App | http://localhost:3000/solicitudes |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Contrato | http://localhost:8080/openapi.yml |
| API | http://localhost:8080/api/solicitudes |
| Mock del padrón | `POST` http://localhost:8080/mock/padron/verificaciones |

## Endpoints

| Método | Ruta | Respuestas |
|---|---|---|
| `POST` | `/api/solicitudes` | `201` (+ `Location`), `400`, `422 LIMITE_DIARIO_EXCEDIDO` |
| `GET` | `/api/solicitudes?estado=&page=&size=` | `200`, `400` |
| `GET` | `/api/solicitudes/{id}` | `200` con historial, `404 SOLICITUD_NO_ENCONTRADA` |
| `POST` | `/api/solicitudes/{id}/resolucion` | `200`, `400`, `404`, `409 TRANSICION_INVALIDA` |

Errores en `application/problem+json` (RFC 7807) con la propiedad `codigo`.

```bash
curl -s -X POST localhost:8080/api/solicitudes -H 'Content-Type: application/json' \
  -d '{"numeroDocumento":"30111229","nombreCompleto":"Ana Pérez"}'
curl -s -X POST localhost:8080/api/solicitudes/<id>/resolucion -H 'Content-Type: application/json' \
  -d '{"decision":"APROBADA","motivo":"Documentación verificada por operador"}'
```

## Reglas del mock del padrón (último dígito del documento)

| Dígito | Respuesta del mock | Estado resultante |
|---|---|---|
| `0` | `coincide: false` | `RECHAZADA` |
| `7` | 503 en el intento 1, luego `coincide: true` | `APROBADA` (tras 1 reintento) |
| `8` | tarda 3 s (supera el timeout de 2 s) | `REVISION_MANUAL` |
| `9` | 503 siempre | `REVISION_MANUAL` tras 3 intentos |
| resto | `coincide: true` | `APROBADA` |

Se configura en `backend/src/main/resources/application.yml` (`padron.*`); para un padrón real,
cambiar `padron.base-url` y `padron.mock.enabled=false`.

## Tests y calidad

```bash
cd backend && export JAVA_HOME=$(/usr/libexec/java_home -v 21) && ./mvnw verify   # unit + integración (Testcontainers)
cd frontend && pnpm lint && pnpm test && pnpm build
pnpm format        # Prettier
pnpm gen:api       # regenera src/lib/api-types.ts desde ../openapi.yml
```
