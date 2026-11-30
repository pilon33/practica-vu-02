# verificacion-identidad Specification

## Purpose

Define cómo se verifica la identidad de una solicitud contra el servicio externo de padrón, tolerando fallas y demoras, y cómo se comporta el mock de ese servicio.

## Requirements

### Requirement: Resultado de la verificación
Al crear una solicitud, el sistema SHALL consultar el padrón con `numeroDocumento` y `nombreCompleto`. Si el padrón responde que los datos coinciden, la solicitud pasa a `APROBADA`; si responde que no coinciden, pasa a `RECHAZADA`. El motivo del historial MUST reflejar el resultado.

#### Scenario: Datos coinciden
- **WHEN** el padrón responde `coincide: true`
- **THEN** la solicitud queda en `APROBADA` con motivo "Identidad verificada en padrón"

#### Scenario: Datos no coinciden
- **WHEN** el padrón responde `coincide: false`
- **THEN** la solicitud queda en `RECHAZADA` con motivo "Datos no coinciden con el padrón"

### Requirement: Reintentos ante fallas
Ante una falla del padrón (error 5xx o error de conexión), el sistema SHALL reintentar hasta completar como máximo 3 intentos en total. Si algún intento tiene éxito, se usa ese resultado. Si los 3 fallan, la solicitud MUST quedar en `REVISION_MANUAL`. Una respuesta 4xx del padrón no se reintenta y lleva a `REVISION_MANUAL`.

#### Scenario: Falla y luego responde
- **WHEN** el primer intento falla con 503 y el segundo responde `coincide: true`
- **THEN** la solicitud queda en `APROBADA` y se hicieron 2 llamadas al padrón

#### Scenario: Falla siempre
- **WHEN** los 3 intentos fallan
- **THEN** la solicitud queda en `REVISION_MANUAL` con motivo "Padrón no disponible tras 3 intentos"
- **AND** no se hace una cuarta llamada

### Requirement: Timeout de 2 segundos
Cada llamada al padrón MUST cortarse si tarda más de 2 segundos. Un timeout no se reintenta: la solicitud queda directamente en `REVISION_MANUAL`. La respuesta del alta MUST NOT quedar bloqueada más allá del timeout por la demora del padrón.

#### Scenario: Padrón lento
- **WHEN** el padrón tarda más de 2 segundos en responder
- **THEN** la solicitud queda en `REVISION_MANUAL` con motivo "Padrón excedió el tiempo de respuesta (2s)"
- **AND** el alta responde `201` en menos de 3 segundos

### Requirement: Mock del padrón
El sistema SHALL incluir un mock HTTP del padrón, invocado por red igual que un servicio real y reemplazable por configuración (URL base). Cada llamada informa su número de intento en el header `X-Intento`. El mock MUST ser determinístico según el último dígito del documento: `0` → `coincide: false`; `9` → siempre 503; `8` → demora 3 segundos; `7` → 503 si `X-Intento` es 1 y `coincide: true` en los siguientes; resto → `coincide: true`.

#### Scenario: Documento terminado en 0
- **WHEN** se crea una solicitud con documento `30111220`
- **THEN** queda en `RECHAZADA`

#### Scenario: Documento terminado en 9
- **WHEN** se crea una solicitud con documento `30111229`
- **THEN** queda en `REVISION_MANUAL` tras 3 intentos

#### Scenario: Documento terminado en 8
- **WHEN** se crea una solicitud con documento `30111228`
- **THEN** queda en `REVISION_MANUAL` por timeout

#### Scenario: Documento terminado en 7
- **WHEN** se crea una solicitud con documento `30111227`
- **THEN** queda en `APROBADA` luego de un reintento, también en altas posteriores del mismo documento
