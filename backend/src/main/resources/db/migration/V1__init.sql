CREATE TABLE solicitud (
    id                  UUID         PRIMARY KEY,
    numero_documento    VARCHAR(8)   NOT NULL,
    nombre_completo     VARCHAR(120) NOT NULL,
    estado              VARCHAR(20)  NOT NULL,
    fecha_creacion      TIMESTAMPTZ  NOT NULL,
    fecha_actualizacion TIMESTAMPTZ  NOT NULL,
    version             BIGINT       NOT NULL,
    CONSTRAINT ck_solicitud_estado
        CHECK (estado IN ('PENDIENTE', 'APROBADA', 'RECHAZADA', 'REVISION_MANUAL'))
);

CREATE INDEX ix_solicitud_documento_fecha ON solicitud (numero_documento, fecha_creacion);
CREATE INDEX ix_solicitud_estado_fecha ON solicitud (estado, fecha_creacion DESC);
CREATE INDEX ix_solicitud_fecha ON solicitud (fecha_creacion DESC);

CREATE TABLE historial_estado (
    id              BIGSERIAL    PRIMARY KEY,
    solicitud_id    UUID         NOT NULL REFERENCES solicitud (id),
    fecha           TIMESTAMPTZ  NOT NULL,
    estado_anterior VARCHAR(20),
    estado_nuevo    VARCHAR(20)  NOT NULL,
    motivo          VARCHAR(500) NOT NULL,
    CONSTRAINT ck_historial_estado_anterior
        CHECK (estado_anterior IN ('PENDIENTE', 'APROBADA', 'RECHAZADA', 'REVISION_MANUAL')),
    CONSTRAINT ck_historial_estado_nuevo
        CHECK (estado_nuevo IN ('PENDIENTE', 'APROBADA', 'RECHAZADA', 'REVISION_MANUAL'))
);

CREATE INDEX ix_historial_solicitud ON historial_estado (solicitud_id, fecha);
