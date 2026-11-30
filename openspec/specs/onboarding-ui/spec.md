# onboarding-ui Specification

## Purpose

Pantallas web para que un operador cree solicitudes de onboarding, las liste filtrando por estado y revise o resuelva manualmente cada una con su historial.

## Requirements

### Requirement: Listado filtrable
La UI SHALL mostrar en `/solicitudes` una tabla paginada con documento, nombre, estado y fecha de creación, un selector de estado (Todos, PENDIENTE, APROBADA, RECHAZADA, REVISION_MANUAL) y controles anterior/siguiente. El filtro y la página MUST reflejarse en la URL (`?estado=&page=`).

#### Scenario: Filtrar por revisión manual
- **WHEN** el operador elige "REVISION_MANUAL" en el selector
- **THEN** la tabla muestra solo solicitudes en ese estado y la URL incluye `estado=REVISION_MANUAL`

#### Scenario: Listado vacío
- **WHEN** no hay solicitudes para el filtro elegido
- **THEN** se muestra el mensaje "No hay solicitudes"

#### Scenario: Ir al detalle
- **WHEN** el operador hace clic en una fila
- **THEN** navega a `/solicitudes/{id}`

### Requirement: Alta de solicitud
La UI SHALL ofrecer en `/solicitudes/nueva` un formulario con número de documento y nombre completo, con validación en cliente equivalente a la del backend. Mientras se envía, el botón MUST deshabilitarse e indicar "Verificando…".

#### Scenario: Alta exitosa
- **WHEN** el operador completa datos válidos y envía
- **THEN** navega al detalle de la solicitud creada mostrando su estado resultante

#### Scenario: Límite diario
- **WHEN** el backend responde `422` con `LIMITE_DIARIO_EXCEDIDO`
- **THEN** se muestra el mensaje de error del backend y el formulario conserva los datos

#### Scenario: Validación en cliente
- **WHEN** el documento tiene letras o una longitud distinta de 7 u 8 dígitos
- **THEN** se muestra el error junto al campo y no se envía la petición

### Requirement: Detalle con historial y acciones
La UI SHALL mostrar en `/solicitudes/{id}` los datos de la solicitud, su estado y el historial (fecha, estado anterior, estado nuevo, motivo). Si el estado es `REVISION_MANUAL`, MUST mostrar un campo de motivo obligatorio y los botones "Aprobar" y "Rechazar"; en cualquier otro estado las acciones no se muestran.

#### Scenario: Resolver manualmente
- **GIVEN** una solicitud en `REVISION_MANUAL`
- **WHEN** el operador escribe un motivo y presiona "Aprobar"
- **THEN** la pantalla muestra el estado `APROBADA`, el historial actualizado y oculta las acciones

#### Scenario: Solicitud resuelta
- **GIVEN** una solicitud en `APROBADA` o `RECHAZADA`
- **WHEN** se abre su detalle
- **THEN** no se muestran los botones de aprobar ni rechazar

#### Scenario: Conflicto al resolver
- **WHEN** el backend responde `409` al resolver
- **THEN** se muestra el mensaje de error y se recarga el estado actual de la solicitud

#### Scenario: Solicitud inexistente
- **WHEN** se abre el detalle de un `id` que no existe
- **THEN** se muestra "Solicitud no encontrada"
