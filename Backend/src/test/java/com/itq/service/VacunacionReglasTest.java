package com.itq.service;

import com.itq.model.Vacuna;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Próxima dosis automática, lote, observaciones e intervalo de la vacuna.
 */
class VacunacionReglasTest {

    @Test
    void antirrabicaAnualSeRepiteAlAnio() {
        assertEquals(LocalDate.of(2027, 12, 2),
                MascotaVacunaService.calcularProximaDosis(LocalDate.of(2026, 12, 2), 12));
    }

    @Test
    void intervaloDeSeisMeses() {
        assertEquals(LocalDate.of(2027, 6, 14),
                MascotaVacunaService.calcularProximaDosis(LocalDate.of(2026, 12, 14), 6));
    }

    @Test
    void finDeMesSeAjustaAlUltimoDiaValido() {
        assertEquals(LocalDate.of(2027, 2, 28),
                MascotaVacunaService.calcularProximaDosis(LocalDate.of(2027, 1, 31), 1));
    }

    @Test
    void vacunaSinIntervaloNoTieneProximaDosis() {
        assertNull(MascotaVacunaService.calcularProximaDosis(LocalDate.of(2026, 12, 2), null));
    }

    @Test
    void loteSeNormalizaEnMayusculas() {
        assertEquals("AB-1234/26", MascotaVacunaService.normalizarLote("  ab-1234/26 "));
        assertNull(MascotaVacunaService.normalizarLote("   "));
    }

    @ParameterizedTest(name = "Lote inválido: \"{0}\"")
    @ValueSource(strings = {"<script>", "LOTE#1", "ÑANDÚ"})
    void loteInvalido(String lote) {
        assertThrows(IllegalArgumentException.class, () -> MascotaVacunaService.normalizarLote(lote));
    }

    @Test
    void observaciones() {
        assertEquals("Leve inflamación en la zona", MascotaVacunaService.normalizarObservaciones(" Leve inflamación en la zona "));
        assertNull(MascotaVacunaService.normalizarObservaciones(""));
        assertThrows(IllegalArgumentException.class, () -> MascotaVacunaService.normalizarObservaciones("<b>x</b>"));
        assertThrows(IllegalArgumentException.class, () -> MascotaVacunaService.normalizarObservaciones("a".repeat(256)));
    }

    @Test
    void intervaloDeLaVacuna() {
        Vacuna v = new Vacuna();
        v.setNombre("Antirrábica");
        v.setIntervaloMeses(12);
        assertDoesNotThrow(() -> VacunaService.validar(v));
        v.setIntervaloMeses(null);
        assertDoesNotThrow(() -> VacunaService.validar(v));
        v.setIntervaloMeses(0);
        assertThrows(IllegalArgumentException.class, () -> VacunaService.validar(v));
        v.setIntervaloMeses(61);
        assertThrows(IllegalArgumentException.class, () -> VacunaService.validar(v));
    }
}
