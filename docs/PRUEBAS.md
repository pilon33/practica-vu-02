# Plan de pruebas — test-vu-02

Casos derivados de `docs/ENUNCIADO.md`, de las specs en `openspec/changes/test-vu-02/specs/` y de `openapi.yml`.
La colección [`docs/postman/test-vu-02.postman_collection.json`](postman/test-vu-02.postman_collection.json)
sigue la misma numeración: 42 requests, 83 tests.

## Preparación

| Qué | Cómo |
|---|---|
| PostgreSQL | `docker compose up -d` (contenedor `onboarding-postgres`, puerto 5432) |
| Backend | `cd backend && export JAVA_HOME=$(/usr/libexec/java_home -v 21) && ./mvnw spring-boot:run` → log `Started OnboardingApplication` |
| Frontend | `cd frontend && pnpm install && pnpm dev` → http://localhost:3000 |
| Swagger UI | http://localhost:8080/swagger-ui.html |

**Documentos de prueba.** El mock del padrón responde según el último dígito del documento:

| Dígito | Respuesta del mock | Estado esperado |
|---|---|---|
| `0` | no coincide | `RECHAZADA` |
| `7` | 503 en el 1.er intento, después coincide | `APROBADA` |
| `8` | tarda 3 s | `REVISION_MANUAL` (timeout) |
| `9` | 503 siempre | `REVISION_MANUAL` (3 intentos) |
| resto | coincide | `APROBADA` |

Como un documento admite solo 3 solicitudes por día, la colección arma cada documento con 7 dígitos
al azar más el dígito de la regla (por ejemplo `48213379`). En las pruebas a mano, usá un documento
distinto cada vez o cambiá los primeros dígitos.

## Servicio

Todos los errores son `application/problem+json` con `title`, `status`, `detail` y `codigo`; los de
validación suman `errores: [{ campo, mensaje }]`.

### Alta (`POST /api/solicitudes`)

| Paso | Qué probás | Request (body) | Resultado esperado | Qué valida |
|---|---|---|---|---|
| 01 | Alta válida, nombre con espacios sobrantes | `{"numeroDocumento":"<7 dígitos>1","nombreCompleto":"  Ana Pérez  "}` | `201`, header `Location: …/api/solicitudes/{id}`, `estado: "APROBADA"`, `nombreCompleto: "Ana Pérez"`, historial `null→PENDIENTE "Solicitud creada"` y `PENDIENTE→APROBADA "Identidad verificada en padrón"` | Alta, recorte del nombre, verificación OK, historial inicial |
| 02 | Padrón dice que no coincide | doc terminado en `0` | `201`, `estado: "RECHAZADA"`, motivo `"Datos no coinciden con el padrón"` | Resultado negativo |
| 03 | Falla una vez y responde | doc terminado en `7` | `201`, `estado: "APROBADA"` | Reintento ante 503 |
| 04 | Mismo doc terminado en 7, segunda alta | el mismo doc del paso 03 | `201`, `estado: "APROBADA"` | El mock es determinístico por intento, no por documento |
| 05 | Padrón lento | doc terminado en `8` | `201` en menos de 3 s, `estado: "REVISION_MANUAL"`, motivo `"Padrón excedió el tiempo de respuesta (2s)"` | Timeout de 2 s sin reintento |
| 06 | Padrón caído | doc terminado en `9` | `201`, `estado: "REVISION_MANUAL"`, motivo `"Padrón no disponible tras 3 intentos"` | Máximo 3 intentos |

### Validaciones del alta

| Paso | Qué probás | Request (body) | Resultado esperado | Qué valida |
|---|---|---|---|---|
| 07 | Documento con letras | `{"numeroDocumento":"12ab567","nombreCompleto":"Ana Pérez"}` | `400`, `codigo: "VALIDACION"`, error en `numeroDocumento` | Solo dígitos |
| 08 | Documento corto | `"numeroDocumento":"123456"` | `400`, error en `numeroDocumento` | Mínimo 7 dígitos |
| 09 | Documento largo | `"numeroDocumento":"123456789"` | `400`, error en `numeroDocumento` | Máximo 8 dígitos |
| 10 | Nombre vacío | `"nombreCompleto":""` | `400`, error en `nombreCompleto` | Nombre obligatorio |
| 11 | Nombre de 1 carácter tras recortar | `"nombreCompleto":"  a  "` | `400`, error en `nombreCompleto` | Mínimo 3 caracteres después de recortar |
| 12 | Nombre de 121 caracteres | `"nombreCompleto":"AAAA…"` (121) | `400`, error en `nombreCompleto` | Máximo 120 caracteres |
| 13 | Tipo incorrecto | `"nombreCompleto":{"nombre":"Ana"}` | `400`, `codigo: "VALIDACION"` | Objeto donde va texto |
| 13b | Número donde va texto | `"numeroDocumento":40111221` (sin comillas) | `400`, `codigo: "VALIDACION"` | El contrato pide `string` |
| 13c | Booleano donde va texto | `"nombreCompleto":true` | `400`, `codigo: "VALIDACION"` | El contrato pide `string` |
| 14 | JSON mal formado | `{"numeroDocumento":` | `400`, `detail: "La solicitud tiene datos inválidos"` | Cuerpo ilegible |
| 15 | Faltan los campos | `{}` | `400`, errores en `numeroDocumento` y `nombreCompleto` | Campos requeridos |

En ningún caso de validación se guarda la solicitud.

### Límite diario

| Paso | Qué probás | Request (body) | Resultado esperado | Qué valida |
|---|---|---|---|---|
| 16–18 | 1.ª, 2.ª y 3.ª solicitud del mismo documento | `{"numeroDocumento":"<doc fijo>2","nombreCompleto":"Luis Díaz"}` ×3 | `201` cada una | Hasta 3 por día |
| 19 | 4.ª solicitud del día | el mismo body | `422`, `codigo: "LIMITE_DIARIO_EXCEDIDO"`, `detail: "El documento ya tiene 3 solicitudes hoy"` | Límite por documento y día (zona Buenos Aires) |

### Consulta y listado

| Paso | Qué probás | Request | Resultado esperado | Qué valida |
|---|---|---|---|---|
| 20 | Consultar por id | `GET /api/solicitudes/{id del paso 01}` | `200`, mismo `id`, historial con 2 entradas en orden | Consulta con historial |
| 21 | Id inexistente | `GET /api/solicitudes/00000000-0000-4000-8000-000000000000` | `404`, `codigo: "SOLICITUD_NO_ENCONTRADA"` | Error claro |
| 22 | Id que no es UUID | `GET /api/solicitudes/abc` | `400`, `codigo: "VALIDACION"` | Tipo del path |
| 23 | Filtrar por estado | `GET /api/solicitudes?estado=REVISION_MANUAL&page=0&size=10` | `200`, `page: 0`, `size: 10`, `content` solo con `REVISION_MANUAL` (1 a 10), sin `historial`, con `totalElements` y `totalPages` | Filtro y paginación |
| 24 | Sin filtro | `GET /api/solicitudes` | `200`, `size: 20`, ordenado por `fechaCreacion` descendente | Valores por defecto y orden |
| 25 | Estado inexistente | `?estado=OTRO` | `400` | Enum |
| 26 | Tamaño 0 | `?size=0` | `400` | `size` ≥ 1 |
| 27 | Tamaño 101 | `?size=101` | `400` | `size` ≤ 100 |
| 28 | Página negativa | `?page=-1` | `400` | `page` ≥ 0 |
| 29 | Texto donde va número | `?size=abc` | `400` | Tipo del parámetro |

### Resolución manual (`POST /api/solicitudes/{id}/resolucion`)

| Paso | Qué probás | Request (body) | Resultado esperado | Qué valida |
|---|---|---|---|---|
| 30 | Aprobar en revisión manual (id del paso 06) | `{"decision":"APROBADA","motivo":"Documentación verificada por operador"}` | `200`, `estado: "APROBADA"`, historial suma `REVISION_MANUAL→APROBADA` con ese motivo | Resolución manual |
| 31 | Resolver otra vez la misma | `{"decision":"RECHAZADA","motivo":"Cambio de opinión"}` | `409`, `codigo: "TRANSICION_INVALIDA"` | Una resuelta no cambia más |
| 32 | Consultar la del paso 30 | `GET /api/solicitudes/{id}` | sigue `APROBADA` con 3 entradas | El 409 no tocó estado ni historial |
| 33 | Resolver una aprobada por verificación (paso 01) | `{"decision":"RECHAZADA","motivo":"Datos inconsistentes"}` | `409`, `TRANSICION_INVALIDA` | Solo se resuelve desde `REVISION_MANUAL` |
| 34 | Crear otra en revisión manual | doc terminado en `9` | `201`, `REVISION_MANUAL` | Preparación de 35–38 |
| 35 | Sin motivo | `{"decision":"APROBADA"}` | `400`, error en `motivo` | Motivo obligatorio |
| 36 | Decisión inválida | `{"decision":"PENDIENTE","motivo":"Datos inconsistentes"}` | `400` | Solo `APROBADA` o `RECHAZADA` |
| 37 | Motivo corto | `{"decision":"RECHAZADA","motivo":"ab"}` | `400`, error en `motivo` | Motivo de 3 a 500 caracteres |
| 38 | Rechazar en revisión manual | `{"decision":"RECHAZADA","motivo":"Datos inconsistentes"}` | `200`, `estado: "RECHAZADA"` | Rechazo manual (los 400 anteriores no la modificaron) |
| 39 | Id inexistente | body válido | `404`, `SOLICITUD_NO_ENCONTRADA` | Error claro |

### Método incorrecto

| Paso | Qué probás | Request | Resultado esperado | Qué valida |
|---|---|---|---|---|
| 40 | `DELETE` sobre la colección | `DELETE /api/solicitudes` | `405` | Métodos no expuestos |

### Casos fuera de la colección

| Paso | Qué probás | Cómo | Resultado esperado |
|---|---|---|---|
| 41 | Persistencia tras reinicio | Crear una solicitud, cortar el backend (Ctrl+C), volver a levantarlo y hacer `GET /api/solicitudes/{id}` | `200` con los mismos datos e historial |
| 42 | Altas y resoluciones concurrentes | `./mvnw test -Dtest=ConcurrenciaTest` | Con 2 previas, de 2 altas simultáneas una da `201` y otra `422`; de 2 resoluciones simultáneas solo una tiene efecto |
| 43 | Solicitudes de ayer no cuentan | `./mvnw test -Dtest=SolicitudesApiTest#solicitudesDeAyerNoCuentanParaElLimite` | `201` aunque haya 3 de ayer |
| 44 | Documento enmascarado en los logs | Después del paso 06, buscar el documento en el log del backend | Aparece enmascarado como `****` + los últimos 4 dígitos (ej. `****1229`); el nombre no aparece |

## Pantalla (http://localhost:3000)

| Paso | Qué hacés | Qué tiene que verse |
|---|---|---|
| P1 | Abrir http://localhost:3000 | Redirige a `/solicitudes`: tabla con Documento, Nombre, Estado y Creada, la más reciente arriba |
| P2 | Elegir "Revisión manual" en el selector de estado | Solo filas con la etiqueta "Revisión manual"; la URL pasa a `?estado=REVISION_MANUAL` |
| P3 | Elegir "Pendiente" | Mensaje "No hay solicitudes" (las pendientes se resuelven en el mismo alta) |
| P4 | Con más de 10 solicitudes, "Siguiente" | Texto "Página 2 de N"; la URL incluye `page=1`; "Anterior" se habilita |
| P5 | Clic en una fila | Navega a `/solicitudes/{id}` |
| P6 | "Nueva solicitud" → documento `12ab567` → Crear | Error junto al campo documento; no se envía la petición |
| P7 | Documento `40111221`, nombre `Ana Pérez` → Crear | El botón muestra "Verificando…" y queda deshabilitado; después abre el detalle en "Aprobada" con 2 filas de historial |
| P8 | Documento terminado en `8` → Crear | "Verificando…" unos 2 s; el detalle queda en "Revisión manual" con motivo de timeout |
| P9 | El mismo documento de P7 tres veces más | A la cuarta: "El documento ya tiene 3 solicitudes hoy" y el formulario conserva los datos |
| P10 | Detalle de una "Revisión manual" → Aprobar sin motivo | Error en el campo motivo; no se envía |
| P11 | Escribir "Documentación verificada por operador" → Aprobar | Etiqueta "Aprobada", el historial suma la fila Revisión manual → Aprobada y desaparecen motivo y botones |
| P12 | Abrir el detalle de una Aprobada o Rechazada | No hay botones Aprobar ni Rechazar |
| P13 | Abrir el detalle de una "Revisión manual", resolverla por curl o Swagger y después presionar Aprobar en la pantalla | Mensaje "Solo se pueden resolver solicitudes en REVISION_MANUAL; está en …" y la pantalla recarga el estado actual |
| P14 | Abrir `/solicitudes/00000000-0000-4000-8000-000000000000` | "Solicitud no encontrada" |
