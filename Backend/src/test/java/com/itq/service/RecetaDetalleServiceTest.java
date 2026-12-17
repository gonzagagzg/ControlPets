package com.itq.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Solo se recetan medicamentos con stock y sin caducar.
 */
class RecetaDetalleServiceTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 14);

    @Test
    void medicamentoConStockYVigenteSePuedeRecetar() {
        assertDoesNotThrow(() -> RecetaDetalleService.validarDisponibilidad(10, HOY.plusMonths(6), HOY));
        assertDoesNotThrow(() -> RecetaDetalleService.validarDisponibilidad(1, null, HOY));
        assertDoesNotThrow(() -> RecetaDetalleService.validarDisponibilidad(5, HOY, HOY));
    }

    @Test
    void medicamentoSinStockNoSePuedeRecetar() {
        assertThrows(IllegalArgumentException.class,
                () -> RecetaDetalleService.validarDisponibilidad(0, null, HOY));
        assertThrows(IllegalArgumentException.class,
                () -> RecetaDetalleService.validarDisponibilidad(null, null, HOY));
    }

    @Test
    void medicamentoCaducadoNoSePuedeRecetar() {
        assertThrows(IllegalArgumentException.class,
                () -> RecetaDetalleService.validarDisponibilidad(10, HOY.minusDays(1), HOY));
    }
}
