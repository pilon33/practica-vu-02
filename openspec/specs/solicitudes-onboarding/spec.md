# solicitudes-onboarding Specification

## Purpose

Gestiona el ciclo de vida de las solicitudes de onboarding: alta, validaciones, límite diario, estados, historial, consultas y resolución manual, con persistencia en PostgreSQL.

## Requirements

### Requirement: Alta de solicitud
El sistema SHALL permitir crear una solicitud con `numeroDocumento` (solo dígitos, 7 u 8 caracteres) y `nombreCompleto` (3 a 120 caracteres después de recortar espacios al inicio y al fin). La solicitud se crea en `PENDIENTE`, se verifica contra el padrón en la misma operación y la respuesta `201` devuelve la solicitud con su estado resultante, su historial y el header `Location`.

#### Scenario: Alta válida
- **WHEN** se envía `POST /api/solicitudes` con `{"numeroDocumento":"30111222","nombreCompleto":"Ana Pérez"}`
- **THEN** responde `201` con `id`, `numeroDocumento`, `nombreCompleto`, `estado`, `fechaCreacion`, `fechaActualizacion` e `historial`
- **AND** el header `Location` apunta a `/api/solicitudes/{id}`

#### Scenario: Nombre con espacios sobrantes
- **WHEN** se envía `nombreCompleto` igual a `"  Ana Pérez  "`
- **THEN** responde `201` y la solicitud guarda `"Ana Pérez"`

#### Scenario: Datos inválidos
- **WHEN** se envía un `numeroDocumento` con letras, con menos de 7 o más de 8 dígitos, o un `nombreCompleto` vacío
- **THEN** responde `400` en formato `application/problem+json` con el detalle de cada campo inválido
- **AND** no se persiste ninguna solicitud

### Requirement: Límite diario por documento
El sistema MUST rechazar el alta cuando el mismo `numeroDocumento` ya tiene 3 solicitudes creadas en el día calendario actual (zona `America/Argentina/Buenos_Aires`), sin importar su estado. El control MUST ser correcto ante altas concurrentes del mismo documento.

#### Scenario: Cuarta solicitud del día
- **GIVEN** el documento `30111222` tiene 3 solicitudes creadas hoy
- **WHEN** se envía un nuevo alta para `30111222`
- **THEN** responde `422` con `application/problem+json` y código `LIMITE_DIARIO_EXCEDIDO`
- **AND** no se persiste la solicitud

#### Scenario: Solicitudes de días anteriores no cuentan
- **GIVEN** el documento tiene 3 solicitudes creadas ayer y ninguna hoy
- **WHEN** se envía un alta para ese documento
- **THEN** responde `201`

#### Scenario: Altas concurrentes
- **GIVEN** el documento tiene 2 solicitudes hoy
- **WHEN** llegan 2 altas simultáneas para ese documento
- **THEN** exactamente una responde `201` y la otra `422`

### Requirement: Máquina de estados
Los estados válidos SHALL ser `PENDIENTE`, `APROBADA`, `RECHAZADA` y `REVISION_MANUAL`. Las únicas transiciones permitidas MUST ser: `PENDIENTE` → `APROBADA` | `RECHAZADA` | `REVISION_MANUAL` (por la verificación) y `REVISION_MANUAL` → `APROBADA` | `RECHAZADA` (por resolución manual). `APROBADA` y `RECHAZADA` son finales.

#### Scenario: Solicitud resuelta no cambia
- **GIVEN** una solicitud en `APROBADA` o `RECHAZADA`
- **WHEN** se intenta resolverla manualmente
- **THEN** responde `409` con código `TRANSICION_INVALIDA`
- **AND** el estado y el historial no cambian

### Requirement: Historial de estados
Cada cambio de estado SHALL registrar una entrada de historial con `fecha`, `estadoAnterior`, `estadoNuevo` y `motivo`. La creación MUST registrar una entrada con `estadoAnterior` nulo y `estadoNuevo` `PENDIENTE`. El historial se devuelve ordenado por fecha ascendente.

#### Scenario: Historial de una solicitud aprobada por verificación
- **WHEN** se crea una solicitud cuyo documento el padrón confirma
- **THEN** el historial tiene 2 entradas: `null → PENDIENTE` con motivo "Solicitud creada" y `PENDIENTE → APROBADA` con motivo que indica la coincidencia en el padrón

#### Scenario: Historial tras resolución manual
- **GIVEN** una solicitud en `REVISION_MANUAL`
- **WHEN** se aprueba manualmente con motivo "Documentación verificada por operador"
- **THEN** el historial suma la entrada `REVISION_MANUAL → APROBADA` con ese motivo

### Requirement: Consulta por id con historial
El sistema SHALL exponer `GET /api/solicitudes/{id}` que devuelve la solicitud con su historial completo.

#### Scenario: Solicitud existente
- **WHEN** se consulta un `id` existente
- **THEN** responde `200` con la solicitud y su `historial`

#### Scenario: Solicitud inexistente
- **WHEN** se consulta un `id` que no existe
- **THEN** responde `404` con `application/problem+json` y código `SOLICITUD_NO_ENCONTRADA`

### Requirement: Listado paginado con filtro por estado
El sistema SHALL exponer `GET /api/solicitudes` con parámetros opcionales `estado`, `page` (base 0, default 0) y `size` (1 a 100, default 20), ordenado por `fechaCreacion` descendente. La respuesta MUST incluir `content` (sin historial), `page`, `size`, `totalElements` y `totalPages`.

#### Scenario: Filtrar por estado
- **GIVEN** existen solicitudes en varios estados
- **WHEN** se consulta `GET /api/solicitudes?estado=REVISION_MANUAL&page=0&size=10`
- **THEN** responde `200` y `content` contiene solo solicitudes en `REVISION_MANUAL`, como máximo 10

#### Scenario: Sin filtro
- **WHEN** se consulta `GET /api/solicitudes`
- **THEN** responde `200` con todas las solicitudes paginadas de a 20, la más reciente primero

#### Scenario: Parámetros inválidos
- **WHEN** se envía `estado=OTRO` o `size=0` o `size=101`
- **THEN** responde `400` con `application/problem+json`

### Requirement: Resolución manual
El sistema SHALL exponer `POST /api/solicitudes/{id}/resolucion` con `decision` (`APROBADA` | `RECHAZADA`) y `motivo` obligatorio (3 a 500 caracteres). Solo aplica a solicitudes en `REVISION_MANUAL`; ante resoluciones concurrentes sobre la misma solicitud, solo una MUST tener efecto.

#### Scenario: Aprobar en revisión manual
- **GIVEN** una solicitud en `REVISION_MANUAL`
- **WHEN** se envía `{"decision":"APROBADA","motivo":"Documentación verificada por operador"}`
- **THEN** responde `200` con la solicitud en `APROBADA` y el historial actualizado

#### Scenario: Rechazar en revisión manual
- **GIVEN** una solicitud en `REVISION_MANUAL`
- **WHEN** se envía `{"decision":"RECHAZADA","motivo":"Datos inconsistentes"}`
- **THEN** responde `200` con la solicitud en `RECHAZADA`

#### Scenario: Resolver una solicitud que no está en revisión manual
- **GIVEN** una solicitud en `PENDIENTE`, `APROBADA` o `RECHAZADA`
- **WHEN** se envía una resolución
- **THEN** responde `409` con código `TRANSICION_INVALIDA`

#### Scenario: Resolución sin motivo o con decisión inválida
- **WHEN** se envía sin `motivo` o con `decision` distinta de `APROBADA`/`RECHAZADA`
- **THEN** responde `400` con `application/problem+json`

#### Scenario: Resolución de solicitud inexistente
- **WHEN** se resuelve un `id` que no existe
- **THEN** responde `404` con código `SOLICITUD_NO_ENCONTRADA`

### Requirement: Persistencia en PostgreSQL
Las solicitudes y su historial MUST persistir en PostgreSQL y sobrevivir a reinicios del backend. El esquema SHALL crearse con migraciones versionadas.

#### Scenario: Datos tras reinicio
- **GIVEN** se creó una solicitud
- **WHEN** se reinicia el backend y se consulta por su `id`
- **THEN** responde `200` con los mismos datos e historial
