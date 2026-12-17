package com.itq.validation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Pruebas de CampoValidator (usuarios, clientes, mascotas, categorías, productos).
 * Ejecutar desde la carpeta Backend con:  mvn test
 */
class CampoValidatorTest {

    // ------------------------------------------------------------ Usuario

    @ParameterizedTest(name = "Usuario inválido: \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"54245245", "abc", "david vet", "david@vet", "dávid"})
    void usuarioInvalido(String usuario) {
        assertThrows(IllegalArgumentException.class, () -> CampoValidator.usuario(usuario));
    }

    @Test
    void usuarioValido() {
        assertEquals("david.vet", CampoValidator.usuario("david.vet"));
        assertEquals("vet_01", CampoValidator.usuario(" vet_01 "));
    }

    @ParameterizedTest(name = "Nombres de persona inválidos: \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"David123", "12345", "Ana <b>"})
    void nombresPersonaInvalidos(String nombres) {
        assertThrows(IllegalArgumentException.class, () -> CampoValidator.nombresPersona(nombres));
    }

    @Test
    void nombresPersonaValidos() {
        assertEquals("DAVID VETERINARIO", CampoValidator.nombresPersona("DAVID  VETERINARIO"));
    }

    // ------------------------------------------------------------ Cliente

    @ParameterizedTest(name = "Identificación inválida: \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"17146378a3", "1714-637863", "   "})
    void identificacionInvalida(String identificacion) {
        assertThrows(IllegalArgumentException.class,
                () -> CampoValidator.soloDigitos(identificacion, "La identificación"));
    }

    @Test
    void identificacionValida() {
        assertEquals("1714637863", CampoValidator.soloDigitos(" 1714637863 ", "La identificación"));
    }

    @Test
    void direccionDeClienteEsOpcional() {
        assertNull(CampoValidator.direccionOpcional(null));
        assertNull(CampoValidator.direccionOpcional("   "));
        assertEquals("Av. Amazonas N34-12", CampoValidator.direccionOpcional("Av. Amazonas N34-12"));
    }

    @ParameterizedTest(name = "Dirección de cliente inválida: \"{0}\"")
    @ValueSource(strings = {"4552211", "12 34", "Calle <script>"})
    void direccionDeClienteInvalida(String direccion) {
        assertThrows(IllegalArgumentException.class, () -> CampoValidator.direccionOpcional(direccion));
    }

    @ParameterizedTest(name = "Teléfono inválido: \"{0}\"")
    @ValueSource(strings = {"096541", "09654123456", "09654a2"})
    void telefonoInvalido(String telefono) {
        assertThrows(IllegalArgumentException.class, () -> CampoValidator.telefonoOpcional(telefono));
    }

    // ------------------------------------------------------------ Mascota

    @ParameterizedTest(name = "Nombre de mascota válido: \"{0}\"")
    @ValueSource(strings = {"MALALA", "Firulais", "Max Junior", "Ñaña"})
    void nombreMascotaValido(String nombre) {
        assertEquals(nombre, CampoValidator.nombreMascota(nombre));
    }

    @ParameterizedTest(name = "Nombre de mascota inválido: \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"123", "M", "Rex2", "<b>Rex</b>", "   "})
    void nombreMascotaInvalido(String nombre) {
        assertThrows(IllegalArgumentException.class, () -> CampoValidator.nombreMascota(nombre));
    }

    // ---------------------------------------------------------- Categoría

    @ParameterizedTest(name = "Categoría válida: \"{0}\"")
    @ValueSource(strings = {"ANALGESICO", "Antibióticos", "Vitaminas B12", "Antiparasitarios (internos)"})
    void categoriaValida(String nombre) {
        assertEquals(nombre, CampoValidator.nombreCategoria(nombre));
    }

    @ParameterizedTest(name = "Categoría inválida: \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"12345", "AB", "Cat; DROP TABLE", "B12"})
    void categoriaInvalida(String nombre) {
        assertThrows(IllegalArgumentException.class, () -> CampoValidator.nombreCategoria(nombre));
    }

    // ----------------------------------------------------------- Producto

    @ParameterizedTest(name = "Producto válido: \"{0}\"")
    @ValueSource(strings = {"Amoxicilina 500 mg", "Meloxicam 0.5% (gotas)", "Ivermectina 1%"})
    void productoValido(String nombre) {
        assertEquals(nombre, CampoValidator.nombreProducto(nombre));
    }

    @ParameterizedTest(name = "Producto inválido: \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"500", "A", "Prod <x>"})
    void productoInvalido(String nombre) {
        assertThrows(IllegalArgumentException.class, () -> CampoValidator.nombreProducto(nombre));
    }

    @Test
    void precio() {
        assertEquals(new BigDecimal("12.50"), CampoValidator.precio(new BigDecimal("12.50")));
        assertThrows(IllegalArgumentException.class, () -> CampoValidator.precio(null));
        assertThrows(IllegalArgumentException.class, () -> CampoValidator.precio(BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> CampoValidator.precio(new BigDecimal("-1")));
        assertThrows(IllegalArgumentException.class, () -> CampoValidator.precio(new BigDecimal("1.999")));
    }
}
