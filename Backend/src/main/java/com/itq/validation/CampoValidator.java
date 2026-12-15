package com.itq.validation;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/**
 * Validaciones de formato para los formularios de la veterinaria
 * (usuarios, clientes, mascotas, categorías y productos).
 *
 * Igual que EmpresaValidator: cada método devuelve el valor normalizado
 * o lanza IllegalArgumentException con un mensaje para el usuario.
 * Nunca se "limpian" caracteres en silencio: si sobran, se rechaza.
 *
 * Probado en src/test/java/com/itq/validation/CampoValidatorTest.java
 */
public final class CampoValidator {

    private CampoValidator() {
    }

    private static final String LETRAS = "A-Za-zÁÉÍÓÚÜÑáéíóúüñ";

    private static final Pattern UNA_LETRA = Pattern.compile("[" + LETRAS + "]");

    // =========================================================
    // REUTILIZADOS DE EmpresaValidator
    // =========================================================

    /** Nombre de acceso: 4-50, letras/números/._- y al menos una letra. */
    public static String usuario(String valor) {
        return EmpresaValidator.usuario(valor);
    }

    /** Nombres de una persona: solo letras y espacios. */
    public static String nombresPersona(String valor) {
        return EmpresaValidator.nombres(valor);
    }

    /** Dirección opcional: si viene, debe ser válida (no solo números). */
    public static String direccionOpcional(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return EmpresaValidator.direccion(valor);
    }

    /** Correo opcional: solo @gmail.com, @hotmail.com u @outlook.com. */
    public static String correoOpcional(String valor) {
        return EmpresaValidator.correo(valor);
    }

    /** Teléfono opcional: 10 dígitos empezando por 0. */
    public static String telefonoOpcional(String valor) {
        return EmpresaValidator.telefono(valor);
    }

    /** Razón social (clientes con RUC). */
    public static String razonSocial(String valor) {
        return EmpresaValidator.razonSocial(valor);
    }

    // =========================================================
    // IDENTIFICACIÓN (cédula o RUC): solo dígitos
    // =========================================================

    private static final Pattern SOLO_DIGITOS = Pattern.compile("^\\d+$");

    public static String soloDigitos(String valor, String campo) {
        String texto = valor == null ? "" : valor.trim();
        if (texto.isEmpty()) {
            throw new IllegalArgumentException(campo + " es obligatoria");
        }
        if (!SOLO_DIGITOS.matcher(texto).matches()) {
            throw new IllegalArgumentException(campo + " solo admite números, sin letras ni símbolos");
        }
        return texto;
    }

    // =========================================================
    // NOMBRE DE MASCOTA
    // =========================================================

    public static final int MIN_NOMBRE_MASCOTA = 2;
    public static final int MAX_NOMBRE_MASCOTA = 50;

    private static final Pattern PATRON_NOMBRE_MASCOTA =
            Pattern.compile("^[" + LETRAS + "'’.\\- ]+$");

    public static String nombreMascota(String valor) {
        String texto = normalizar(valor);
        if (texto.isEmpty()) {
            throw new IllegalArgumentException("El nombre de la mascota es obligatorio");
        }
        if (texto.length() < MIN_NOMBRE_MASCOTA || texto.length() > MAX_NOMBRE_MASCOTA) {
            throw new IllegalArgumentException(
                    "El nombre de la mascota debe tener entre " + MIN_NOMBRE_MASCOTA
                            + " y " + MAX_NOMBRE_MASCOTA + " caracteres");
        }
        if (!PATRON_NOMBRE_MASCOTA.matcher(texto).matches() || contarLetras(texto) < 2) {
            throw new IllegalArgumentException(
                    "El nombre de la mascota solo admite letras y espacios");
        }
        return texto;
    }

    // =========================================================
    // NOMBRE DE CATEGORÍA
    // =========================================================

    public static final int MIN_CATEGORIA = 3;
    public static final int MAX_CATEGORIA = 100;

    private static final Pattern PATRON_CATEGORIA =
            Pattern.compile("^[" + LETRAS + "0-9.,()/\\- ]+$");

    public static String nombreCategoria(String valor) {
        String texto = normalizar(valor);
        if (texto.isEmpty()) {
            throw new IllegalArgumentException("El nombre de la categoría es obligatorio");
        }
        if (texto.length() < MIN_CATEGORIA || texto.length() > MAX_CATEGORIA) {
            throw new IllegalArgumentException(
                    "El nombre de la categoría debe tener entre " + MIN_CATEGORIA
                            + " y " + MAX_CATEGORIA + " caracteres");
        }
        if (!PATRON_CATEGORIA.matcher(texto).matches()) {
            throw new IllegalArgumentException(
                    "El nombre de la categoría solo admite letras, números, espacios y los signos . , - ( ) /");
        }
        if (contarLetras(texto) < 3) {
            throw new IllegalArgumentException(
                    "El nombre de la categoría debe contener letras, no solo números");
        }
        return texto;
    }

    // =========================================================
    // NOMBRE DE PRODUCTO / MEDICAMENTO
    // =========================================================

    public static final int MIN_PRODUCTO = 2;
    public static final int MAX_PRODUCTO = 150;

    private static final Pattern PATRON_PRODUCTO =
            Pattern.compile("^[" + LETRAS + "0-9.,()/%+\\- ]+$");

    public static String nombreProducto(String valor) {
        String texto = normalizar(valor);
        if (texto.isEmpty()) {
            throw new IllegalArgumentException("El nombre del producto es obligatorio");
        }
        if (texto.length() < MIN_PRODUCTO || texto.length() > MAX_PRODUCTO) {
            throw new IllegalArgumentException(
                    "El nombre del producto debe tener entre " + MIN_PRODUCTO
                            + " y " + MAX_PRODUCTO + " caracteres");
        }
        if (!PATRON_PRODUCTO.matcher(texto).matches()) {
            throw new IllegalArgumentException(
                    "El nombre del producto solo admite letras, números, espacios y los signos . , - ( ) / % +");
        }
        if (!UNA_LETRA.matcher(texto).find()) {
            throw new IllegalArgumentException(
                    "El nombre del producto debe contener letras, no solo números");
        }
        return texto;
    }

    /** Precio de venta: mayor que cero y con máximo 2 decimales. */
    public static BigDecimal precio(BigDecimal valor) {
        if (valor == null) {
            throw new IllegalArgumentException("El precio unitario es obligatorio");
        }
        if (valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("El precio unitario debe ser mayor que cero");
        }
        if (valor.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("El precio unitario admite máximo 2 decimales");
        }
        return valor;
    }

    // =========================================================
    // AUXILIARES
    // =========================================================

    private static String normalizar(String valor) {
        return valor == null ? "" : valor.trim().replaceAll("\\s+", " ");
    }

    private static int contarLetras(String texto) {
        int letras = 0;
        java.util.regex.Matcher m = UNA_LETRA.matcher(texto);
        while (m.find()) {
            letras++;
        }
        return letras;
    }
}
