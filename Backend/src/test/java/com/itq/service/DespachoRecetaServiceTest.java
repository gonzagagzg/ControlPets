package com.itq.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verificación de stock antes de despachar una receta en farmacia.
 */
class DespachoRecetaServiceTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 14);
    private static final UUID AMOXICILINA = UUID.randomUUID();
    private static final UUID MELOXICAM = UUID.randomUUID();

    private static DespachoRecetaService.Linea linea(UUID id, String nombre, int cantidad, int stock, LocalDate caducidad) {
        return new DespachoRecetaService.Linea(id, nombre, cantidad, stock, caducidad);
    }

    @Test
    void conStockSuficienteDevuelveLasCantidadesADescontar() {
        Map<UUID, Integer> r = DespachoRecetaService.verificarDisponibilidad(List.of(
                linea(AMOXICILINA, "Amoxicilina", 2, 10, null),
                linea(MELOXICAM, "Meloxicam", 1, 1, HOY.plusMonths(3))), HOY);
        assertEquals(2, r.get(AMOXICILINA));
        assertEquals(1, r.get(MELOXICAM));
    }

    @Test
    void sumaElMismoProductoEnVariasLineas() {
        // 3 + 4 = 7 unidades, hay 6: no alcanza aunque cada línea por separado sí
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> DespachoRecetaService.verificarDisponibilidad(List.of(
                        linea(AMOXICILINA, "Amoxicilina", 3, 6, null),
                        linea(AMOXICILINA, "Amoxicilina", 4, 6, null)), HOY));
        assertTrue(e.getMessage().contains("se necesitan 7 y hay 6"));
    }

    @Test
    void sinStockNoSeDespacha() {
        assertThrows(IllegalArgumentException.class,
                () -> DespachoRecetaService.verificarDisponibilidad(List.of(
                        linea(MELOXICAM, "Meloxicam", 1, 0, null)), HOY));
    }

    @Test
    void productoCaducadoNoSeDespacha() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> DespachoRecetaService.verificarDisponibilidad(List.of(
                        linea(MELOXICAM, "Meloxicam", 1, 50, HOY.minusDays(1))), HOY));
        assertTrue(e.getMessage().contains("caducado"));
    }

    @Test
    void recetaSinMedicamentosNoSeDespacha() {
        assertThrows(IllegalArgumentException.class,
                () -> DespachoRecetaService.verificarDisponibilidad(List.of(), HOY));
    }
}
