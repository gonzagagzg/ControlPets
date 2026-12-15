package com.itq.service;

import com.itq.model.FacturaDetalle;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Al facturar una receta despachada, lo que farmacia ya entregó
 * se cobra pero NO se vuelve a descontar del inventario.
 */
class FacturaRecetaTest {

    private static final UUID AMOXICILINA = UUID.randomUUID();
    private static final UUID MELOXICAM = UUID.randomUUID();
    private static final UUID COLLAR = UUID.randomUUID();

    private static FacturaDetalle linea(UUID producto, int cantidad) {
        FacturaDetalle d = new FacturaDetalle();
        d.setIdProducto(producto);
        d.setCantidad(cantidad);
        return d;
    }

    @Test
    void sinRecetaSeDescuentaTodo() {
        assertEquals(List.of(3, 1), FacturacionTransaccionalService.calcularUnidadesADescontar(
                List.of(linea(AMOXICILINA, 3), linea(MELOXICAM, 1)), Map.of()));
    }

    @Test
    void lineasDeLaRecetaNoDescuentanDeNuevo() {
        // Farmacia entregó 3 Amoxicilina y 1 Meloxicam
        assertEquals(List.of(0, 0), FacturacionTransaccionalService.calcularUnidadesADescontar(
                List.of(linea(AMOXICILINA, 3), linea(MELOXICAM, 1)),
                Map.of(AMOXICILINA, 3, MELOXICAM, 1)));
    }

    @Test
    void productoExtraQueNoEstabaEnLaRecetaSeDescuenta() {
        assertEquals(List.of(0, 1), FacturacionTransaccionalService.calcularUnidadesADescontar(
                List.of(linea(AMOXICILINA, 3), linea(COLLAR, 1)),
                Map.of(AMOXICILINA, 3)));
    }

    @Test
    void unidadesDeMasSobreLoEntregadoSeDescuentan() {
        // Entregó 3, se facturan 5 -> salen 2 más del inventario
        assertEquals(List.of(2), FacturacionTransaccionalService.calcularUnidadesADescontar(
                List.of(linea(AMOXICILINA, 5)), Map.of(AMOXICILINA, 3)));
    }

    @Test
    void mismoProductoEnVariasLineasSeRepartePorOrden() {
        // Entregó 3: la primera línea (2) queda cubierta, la segunda (2) cubre 1 y descuenta 1
        assertEquals(List.of(0, 1), FacturacionTransaccionalService.calcularUnidadesADescontar(
                List.of(linea(AMOXICILINA, 2), linea(AMOXICILINA, 2)), Map.of(AMOXICILINA, 3)));
    }
}
