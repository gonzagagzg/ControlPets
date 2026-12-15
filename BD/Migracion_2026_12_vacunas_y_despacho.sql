-- =========================================================================
-- MIGRACIÓN: VACUNACIÓN (próxima dosis automática) Y DESPACHO DE RECETAS
-- Fecha: 2026-12-14
--
-- Qué hace (SOLO AGREGA columnas y permisos; no borra datos):
--   1. vacuna.intervalo_meses          -> cada cuántos meses se repite la vacuna
--   2. mascota_vacuna: lote, fecha_proxima_dosis (calculada por el sistema),
--      id_veterinario (quién la aplicó) y observaciones
--   3. receta: estado (Pendiente/Despachada), fecha_despacho, id_usuario_despacho
--   4. receta_detalle.cantidad         -> unidades a entregar en farmacia
--   5. Permiso RECETAS/DESPACHAR para Farmacéutico y Administradores
--
-- Requisito: haber ejecutado antes BD/Migracion_2026_12_permisos_por_rol.sql
-- Es idempotente: se puede ejecutar más de una vez.
--
-- ANTES DE EJECUTAR EN PRODUCCIÓN (Render): sacar respaldo de la base.
--   pg_dump -Fc "<URL de la base>" > respaldo_antes_vacunas_despacho.dump
-- ORDEN EN PRODUCCIÓN: 1) respaldo  2) esta migración  3) desplegar el código.
-- =========================================================================

BEGIN;

-- -------------------------------------------------------------------------
-- 1. Intervalo de refuerzo por vacuna (catálogo común, lo edita el SuperUsuario)
-- -------------------------------------------------------------------------
ALTER TABLE vacuna
    ADD COLUMN IF NOT EXISTS intervalo_meses INTEGER;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_vacuna_intervalo') THEN
        ALTER TABLE vacuna
            ADD CONSTRAINT ck_vacuna_intervalo
            CHECK (intervalo_meses IS NULL OR intervalo_meses BETWEEN 1 AND 60);
    END IF;
END $$;

-- Valores iniciales habituales (refuerzo anual). Solo se completan si están
-- vacíos, para no pisar lo que ya haya configurado el SuperUsuario.
UPDATE vacuna SET intervalo_meses = 12
WHERE intervalo_meses IS NULL
  AND nombre IN ('Antirrábica', 'Parvovirus', 'Triple Felina',
                 'Quíntuple Canina', 'Leucemia Felina');

-- -------------------------------------------------------------------------
-- 2. Datos del carné de vacunación
-- -------------------------------------------------------------------------
ALTER TABLE mascota_vacuna
    ADD COLUMN IF NOT EXISTS lote VARCHAR(50),
    ADD COLUMN IF NOT EXISTS fecha_proxima_dosis DATE,
    ADD COLUMN IF NOT EXISTS id_veterinario UUID,
    ADD COLUMN IF NOT EXISTS observaciones VARCHAR(255);

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_mv_veterinario') THEN
        ALTER TABLE mascota_vacuna
            ADD CONSTRAINT fk_mv_veterinario
            FOREIGN KEY (id_veterinario) REFERENCES veterinario(id_veterinario) ON DELETE SET NULL;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_mv_proxima_dosis') THEN
        ALTER TABLE mascota_vacuna
            ADD CONSTRAINT ck_mv_proxima_dosis
            CHECK (fecha_proxima_dosis IS NULL OR fecha_proxima_dosis > fecha_aplicacion);
    END IF;
END $$;

-- Completar la próxima dosis de las vacunaciones ya registradas.
UPDATE mascota_vacuna mv
SET fecha_proxima_dosis = (mv.fecha_aplicacion + make_interval(months => v.intervalo_meses))::date
FROM vacuna v
WHERE v.id_vacuna = mv.id_vacuna
  AND v.intervalo_meses IS NOT NULL
  AND mv.fecha_proxima_dosis IS NULL;

-- Para el reporte de vacunas próximas o vencidas.
CREATE INDEX IF NOT EXISTS idx_mv_empresa_proxima
    ON mascota_vacuna (id_empresa, fecha_proxima_dosis);

-- -------------------------------------------------------------------------
-- 3. Estado de despacho de la receta
-- -------------------------------------------------------------------------
ALTER TABLE receta
    ADD COLUMN IF NOT EXISTS estado VARCHAR(20) NOT NULL DEFAULT 'Pendiente',
    ADD COLUMN IF NOT EXISTS fecha_despacho TIMESTAMP WITH TIME ZONE,
    ADD COLUMN IF NOT EXISTS id_usuario_despacho UUID;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_receta_estado') THEN
        ALTER TABLE receta
            ADD CONSTRAINT ck_receta_estado
            CHECK (estado IN ('Pendiente', 'Despachada'));
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_receta_usuario_despacho') THEN
        ALTER TABLE receta
            ADD CONSTRAINT fk_receta_usuario_despacho
            FOREIGN KEY (id_usuario_despacho) REFERENCES usuario(id_usuario) ON DELETE SET NULL;
    END IF;
END $$;

-- -------------------------------------------------------------------------
-- 4. Cantidad a entregar por medicamento (la indica el veterinario)
-- -------------------------------------------------------------------------
ALTER TABLE receta_detalle
    ADD COLUMN IF NOT EXISTS cantidad INTEGER NOT NULL DEFAULT 1;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_rd_cantidad') THEN
        ALTER TABLE receta_detalle
            ADD CONSTRAINT ck_rd_cantidad CHECK (cantidad > 0);
    END IF;
END $$;

-- -------------------------------------------------------------------------
-- 5. Permiso para despachar recetas
-- -------------------------------------------------------------------------
INSERT INTO permiso (modulo, accion)
SELECT 'RECETAS', 'DESPACHAR'
WHERE NOT EXISTS (
    SELECT 1 FROM permiso WHERE modulo = 'RECETAS' AND accion = 'DESPACHAR'
);

INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso
FROM rol r
JOIN permiso p ON p.modulo = 'RECETAS' AND p.accion = 'DESPACHAR'
WHERE r.nombre IN ('Farmacéutico', 'Administrador Local', 'Administrador Global', 'SuperUsuario')
  AND NOT EXISTS (
      SELECT 1 FROM rol_permiso rp
      WHERE rp.id_rol = r.id_rol AND rp.id_permiso = p.id_permiso
  );

COMMIT;
