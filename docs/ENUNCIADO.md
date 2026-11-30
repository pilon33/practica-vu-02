# test-vu-02: Onboarding con verificación contra servicio externo

Necesitamos registrar solicitudes de onboarding (número de documento y nombre completo) y verificar la identidad contra un servicio externo de padrón.
El servicio externo puede ser un mock: responde si los datos coinciden, a veces falla y a veces tarda. Si falla, reintentá hasta 3 veces; si sigue fallando o tarda más de 2 segundos, la solicitud queda en REVISION_MANUAL.
Estados: PENDIENTE → APROBADA, RECHAZADA o REVISION_MANUAL. Una solicitud en REVISION_MANUAL puede aprobarse o rechazarse a mano; una resuelta no cambia más.
Guardá cada cambio de estado como historial (fecha, estado anterior, estado nuevo, motivo). Un mismo documento no puede tener más de 3 solicitudes por día.
Exponé servicios para crear, consultar con su historial, listar paginado con filtro por estado y resolver a mano. Todo debe persistir en PostgreSQL.
Sumá una pantalla con el listado filtrable, el alta y el detalle con historial y acciones. Usá el stack del puesto y la IA como en tu día a día. Tenés 40 minutos.
