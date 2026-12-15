package com.itq.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Regla de fecha de vacunación: se registra una vacuna YA aplicada.
 */
class MascotaVacunaServiceTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 14);
    private static final LocalDate NACIMIENTO = LocalDate.of(2026, 12, 1);

    @Test
    void vacunaAplicadaHoyEsValida() {
        assertDoesNotThrow(() -> MascotaVacunaService.validarFechaAplicacion(HOY, NACIMIENTO, HOY));
    }

    @Test
    void vacunaAplicadaEnElPasadoEsValida() {
        // Caso reportado: 02/12/2026 (antes se rechazaba por "debe ser actual o futura")
        assertDoesNotThrow(() -> MascotaVacunaService.validarFechaAplicacion(
                LocalDate.of(2026, 12, 2), NACIMIENTO, HOY));
    }

    @Test
    void vacunaConFechaFuturaSeRechaza() {
        // Caso reportado: 25/12/2026
        assertThrows(IllegalArgumentException.class, () -> MascotaVacunaService.validarFechaAplicacion(
                LocalDate.of(2026, 12, 25), NACIMIENTO, HOY));
    }

    @Test
    void vacunaAntesDelNacimientoSeRechaza() {
        assertThrows(IllegalArgumentException.class, () -> MascotaVacunaService.validarFechaAplicacion(
                LocalDate.of(2026, 11, 30), NACIMIENTO, HOY));
    }

    @Test
    void mascotaSinFechaDeNacimiento() {
        assertDoesNotThrow(() -> MascotaVacunaService.validarFechaAplicacion(
                LocalDate.of(2020, 1, 1), null, HOY));
    }
}
