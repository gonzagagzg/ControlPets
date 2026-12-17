package com.itq.dao;

import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Observación del profesor: el mismo veterinario no puede tener dos citas
 * a la misma hora del mismo día. Cada cita ocupa 30 minutos.
 */
class CitaConflictoTest {

    private static final ZoneOffset ECUADOR = ZoneOffset.ofHours(-5);

    private static OffsetDateTime ec(int dia, int hora, int minuto) {
        return OffsetDateTime.of(2026, 12, dia, hora, minuto, 0, 0, ECUADOR);
    }

    @Test
    void mismaHoraChoca() {
        assertTrue(CitaDAO.chocan(ec(16, 10, 0), ec(16, 10, 0)));
    }

    @Test
    void mismaHoraEnOtraZonaHorariaTambienChoca() {
        // La BD devuelve 15:00 UTC; el formulario envía 10:00 -05:00: es el mismo instante.
        OffsetDateTime desdeBd = ec(16, 10, 0).withOffsetSameInstant(ZoneOffset.UTC);
        assertTrue(CitaDAO.chocan(desdeBd, ec(16, 10, 0)));
    }

    @Test
    void dentroDeLos30MinutosChoca() {
        assertTrue(CitaDAO.chocan(ec(16, 10, 0), ec(16, 10, 15)));
        assertTrue(CitaDAO.chocan(ec(16, 10, 0), ec(16, 9, 31)));
    }

    @Test
    void a30MinutosOMasNoChoca() {
        assertFalse(CitaDAO.chocan(ec(16, 10, 0), ec(16, 10, 30)));
        assertFalse(CitaDAO.chocan(ec(16, 10, 0), ec(16, 9, 30)));
    }

    @Test
    void mismaHoraOtroDiaNoChoca() {
        assertFalse(CitaDAO.chocan(ec(16, 10, 0), ec(17, 10, 0)));
    }
}
