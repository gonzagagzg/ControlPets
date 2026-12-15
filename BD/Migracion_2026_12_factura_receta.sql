-- =========================================================================
-- MIGRACIÓN: VINCULAR FACTURA CON RECETA DESPACHADA
-- Fecha: 2026-12-14
--
-- Problema que resuelve: Farmacia descuenta el stock al despachar la receta.
-- Si Recepción luego facturaba esos mismos medicamentos, el stock se
-- descontaba DOS veces. Con factura.id_receta, la facturación sabe qué
-- unidades ya salieron por el despacho y no las vuelve a descontar.
--
-- Solo AGREGA una columna opcional y un índice. No borra datos.
-- Requisito: haber ejecutado antes BD/Migracion_2026_12_vacunas_y_despacho.sql
-- Es idempotente.
--
-- PRODUCCIÓN (Render): 1) respaldo  2) migraciones en orden  3) desplegar código.
-- =========================================================================

BEGIN;

ALTER TABLE factura
    ADD COLUMN IF NOT EXISTS id_receta UUID;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_fact_receta') THEN
        ALTER TABLE factura
            ADD CONSTRAINT fk_fact_receta
            FOREIGN KEY (id_receta) REFERENCES receta(id_receta) ON DELETE SET NULL;
    END IF;
END $$;

-- Una receta se factura una sola vez (las facturas anuladas no cuentan).
CREATE UNIQUE INDEX IF NOT EXISTS uq_factura_receta_vigente
    ON factura (id_receta)
    WHERE id_receta IS NOT NULL AND LOWER(estado) <> 'anulada';

COMMIT;
