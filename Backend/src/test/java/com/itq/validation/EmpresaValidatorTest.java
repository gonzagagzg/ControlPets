package com.itq.validation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Pruebas de las validaciones de veterinaria (EmpresaValidator).
 * Ejecutar desde la carpeta Backend con:  mvn test
 */
class EmpresaValidatorTest {

    // ---------------------------------------------------------------- RUC

    @Test
    @DisplayName("RUC válido de persona natural (13 dígitos, cédula + 001)")
    void rucValido() {
        assertEquals("1722759592001", EmpresaValidator.ruc(" 1722759592001 "));
    }

    @ParameterizedTest(name = "RUC inválido: \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {
            "172275959200",        // 12 dígitos
            "17227595920011",      // 14 dígitos
            "1722759592001abc",    // letras al final (antes se aceptaba)
            "17227a9592001",       // letra en medio
            "1722-759592-001",     // guiones
            "1722759592000",       // establecimiento 000
            "1722759592002",       // termina en 002: el RUC siempre termina en 001
            "1722759592003",       // termina en 003
            "9922759592001",       // provincia 99 inexistente
            "1722759591001",       // dígito verificador incorrecto
            "             "
    })
    void rucInvalido(String ruc) {
        assertThrows(IllegalArgumentException.class, () -> EmpresaValidator.ruc(ruc));
    }

    // -------------------------------------------------------- Razón social

    @ParameterizedTest(name = "Razón social válida: \"{0}\"")
    @ValueSource(strings = {
            "Veterinaria Patitas",
            "Clínica Veterinaria Ñan & Cía. Ltda.",
            "Vet 24 Horas",
            "Mascotas (Sucursal Norte)"
    })
    void razonSocialValida(String razon) {
        assertEquals(razon, EmpresaValidator.razonSocial(razon));
    }

    @Test
    @DisplayName("Razón social: quita espacios sobrantes")
    void razonSocialNormaliza() {
        assertEquals("Vet Patitas", EmpresaValidator.razonSocial("   Vet    Patitas  "));
    }

    @ParameterizedTest(name = "Razón social inválida: \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {
            "6356356386",            // solo números (caso reportado)
            "     ",                 // solo espacios
            "ab",                    // muy corta
            "123 456",               // números y espacios
            "<script>alert(1)</script>",
            "Vet'; DROP TABLE empresa;--",
            "Veterinaria @ Patitas",
            "Vet 😀"
    })
    void razonSocialInvalida(String razon) {
        assertThrows(IllegalArgumentException.class, () -> EmpresaValidator.razonSocial(razon));
    }

    @Test
    @DisplayName("Razón social de 151 caracteres se rechaza")
    void razonSocialMuyLarga() {
        assertThrows(IllegalArgumentException.class,
                () -> EmpresaValidator.razonSocial("a".repeat(151)));
    }

    // ----------------------------------------------------------- Dirección

    @ParameterizedTest(name = "Dirección válida: \"{0}\"")
    @ValueSource(strings = {
            "calle s33 y Quitumbe Ñan, tras del supermercado Trujillo",
            "Av. 10 de Agosto N24-35 y Colón",
            "Calle 5 #12-40",
            "Km 7 1/2 vía a Daule",
            "Edificio Torres, piso 3°, oficina 302"
    })
    void direccionValida(String direccion) {
        assertEquals(direccion, EmpresaValidator.direccion(direccion));
    }

    @ParameterizedTest(name = "Dirección inválida: \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {
            "1234",                  // solo números y corta
            "123456789",             // solo números
            "12 34 56",              // números y espacios
            "N1 2",                  // menos de 3 letras
            "     ",
            "Calle <b>falsa</b> 123",
            "Av. Amazonas; DELETE FROM empresa",
            "Calle $ 123 y Av. %"
    })
    void direccionInvalida(String direccion) {
        assertThrows(IllegalArgumentException.class, () -> EmpresaValidator.direccion(direccion));
    }

    // -------------------------------------------------------------- Correo

    @Test
    void correoValidoSeNormalizaEnMinusculas() {
        assertEquals("david1ponluisa@gmail.com", EmpresaValidator.correo(" David1Ponluisa@Gmail.com "));
        assertEquals("vet.norte@outlook.com", EmpresaValidator.correo("vet.norte@outlook.com"));
        assertEquals("vet.sur@hotmail.com", EmpresaValidator.correo("Vet.Sur@Hotmail.com"));
    }

    @Test
    void correoVacioEsOpcional() {
        assertNull(EmpresaValidator.correo(null));
        assertNull(EmpresaValidator.correo("   "));
    }

    @ParameterizedTest(name = "Correo inválido: \"{0}\"")
    @ValueSource(strings = {
            "vet@yahoo.com",         // dominio no permitido (antes el backend lo aceptaba)
            "vet@gmail.co",
            "prueba@prueba.com",     // caso reportado
            "prueba@prueba.com.ec",  // caso reportado
            "vetgmail.com",
            "vet@@gmail.com",
            "vet..norte@gmail.com",
            ".vet@gmail.com",
            "vet.@gmail.com",
            "vet norte@gmail.com"
    })
    void correoInvalido(String correo) {
        assertThrows(IllegalArgumentException.class, () -> EmpresaValidator.correo(correo));
    }

    // ------------------------------------------------------------ Teléfono

    @Test
    void telefonoValido() {
        assertEquals("0969312372", EmpresaValidator.telefono("0969312372"));
        assertEquals("0223456789", EmpresaValidator.telefono("0223456789"));
        assertNull(EmpresaValidator.telefono(""));
    }

    @ParameterizedTest(name = "Teléfono inválido: \"{0}\"")
    @ValueSource(strings = {
            "123456",                // 6 dígitos
            "0995334",               // 7 dígitos (caso reportado)
            "09561115",              // 8 dígitos (caso reportado)
            "022345678",             // 9 dígitos
            "9969312372",            // no empieza por 0
            "09693123721",           // 11 dígitos (antes se aceptaba hasta 15)
            "096931237a",            // letra (antes se borraba en silencio)
            "abc0969312372",
            "+593969312372",
            "096-931-2372"
    })
    void telefonoInvalido(String telefono) {
        assertThrows(IllegalArgumentException.class, () -> EmpresaValidator.telefono(telefono));
    }

    // -------------------------------------------------- Usuario y nombres

    @Test
    void usuarioValido() {
        assertEquals("admin_ch", EmpresaValidator.usuario("admin_ch"));
        assertEquals("vet.norte-01", EmpresaValidator.usuario("vet.norte-01"));
    }

    @ParameterizedTest(name = "Usuario inválido: \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"adm", "admin ch", "admin@ch", "12345", "admín", "' OR 1=1 --"})
    void usuarioInvalido(String usuario) {
        assertThrows(IllegalArgumentException.class, () -> EmpresaValidator.usuario(usuario));
    }

    @Test
    void nombresValidos() {
        assertEquals("María José Ñañez", EmpresaValidator.nombres("  María   José Ñañez "));
    }

    @ParameterizedTest(name = "Nombres inválidos: \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"Juan123", "12345", "Ana <b>", "--", "   "})
    void nombresInvalidos(String nombres) {
        assertThrows(IllegalArgumentException.class, () -> EmpresaValidator.nombres(nombres));
    }
}
