-- Simulación inmutable (RN-11): se inserta una vez y no se actualiza. Tipos según el DDS (spec §3.1-3.2).
CREATE TABLE simulacion (
    id                 UUID           PRIMARY KEY,
    fecha_radicacion   DATE           NOT NULL,
    motivo             VARCHAR(2)     NOT NULL,
    fecha_afiliacion   DATE           NOT NULL,
    saldo_disponible   NUMERIC(15, 2) NOT NULL,
    valor_embargos     NUMERIC(15, 2) NOT NULL,
    valor_matricula    NUMERIC(13, 0) NOT NULL,
    monto_solicitado   NUMERIC(13, 0) NOT NULL, -- admite <= 0: R04 también se guarda
    codigo_resultado   VARCHAR(3)     NOT NULL,
    monto_aprobado     NUMERIC(13, 0) NOT NULL,
    fecha_valoracion   DATE,                    -- NULL en los rechazos (RN-10, C-07)
    fecha_creacion     TIMESTAMPTZ    NOT NULL,
    clave_idempotencia UUID,                    -- RN-12, opcional
    CONSTRAINT uk_simulacion_clave_idempotencia UNIQUE (clave_idempotencia)
);
