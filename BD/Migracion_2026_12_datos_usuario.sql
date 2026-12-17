-- =========================================================================
-- MIGRACIÓN: DATOS PERSONALES DE LOS USUARIOS (empleados)
-- Fecha: 2026-12-15
--
-- Agrega cédula, teléfono y dirección a la tabla usuario.
-- Son opcionales en la base para no romper las cuentas que ya existen;
-- el sistema los exige al CREAR un usuario nuevo.
-- La cédula no puede repetirse entre usuarios.
--
-- Solo AGREGA columnas e índice. No borra datos. Es idempotente.
-- PRODUCCIÓN (Render): 1) respaldo  2) migraciones en orden  3) desplegar código.
-- =========================================================================

BEGIN;

ALTER TABLE usuario
    ADD COLUMN IF NOT EXISTS cedula VARCHAR(10),
    ADD COLUMN IF NOT EXISTS telefono VARCHAR(10),
    ADD COLUMN IF NOT EXISTS direccion VARCHAR(255);

CREATE UNIQUE INDEX IF NOT EXISTS uq_usuario_cedula
    ON usuario (cedula)
    WHERE cedula IS NOT NULL;

COMMIT;
