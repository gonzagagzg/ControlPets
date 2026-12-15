package com.itq.validation;

import java.util.regex.Pattern;

/**
 * Validaciones de los datos de una veterinaria (empresa) y de su
 * administrador local.
 *
 * Cada método recibe el valor tal como llegó en la petición y:
 *  - devuelve el valor normalizado (sin espacios sobrantes), o
 *  - lanza IllegalArgumentException con un mensaje listo para el usuario.
 *
 * Los datos con caracteres no permitidos se RECHAZAN; nunca se "limpian"
 * en silencio (por ejemplo, un RUC con letras no se convierte en otro RUC).
 *
 * Las mismas reglas se aplican en el frontend:
 * Frontend/src/shared/lib/validacion.ts
 */
public final class EmpresaValidator {

    private EmpresaValidator() {
    }

    // Letras del español (con tildes, diéresis y ñ).
    private static final String LETRAS = "A-Za-zÁÉÍÓÚÜÑáéíóúüñ";

    private static final Pattern UNA_LETRA =
            Pattern.compile("[" + LETRAS + "]");

    // =========================================================
    // RUC
    // =========================================================

    private static final Pattern SOLO_13_DIGITOS =
            Pattern.compile("^\\d{13}$");

    public static String ruc(String valor) {

        String ruc = recortar(valor);

        if (ruc.isEmpty()) {
            throw new IllegalArgumentException("El RUC es obligatorio");
        }

        if (!SOLO_13_DIGITOS.matcher(ruc).matches()) {
            throw new IllegalArgumentException(
                    "El RUC debe contener exactamente 13 dígitos, sin letras ni símbolos"
            );
        }

        if (!EcuadorValidator.rucValido(ruc)) {
            throw new IllegalArgumentException("El RUC ecuatoriano no es válido");
        }

        return ruc;
    }

    // =========================================================
    // RAZÓN SOCIAL
    // =========================================================

    public static final int MIN_RAZON_SOCIAL = 3;
    public static final int MAX_RAZON_SOCIAL = 150;

    private static final Pattern PATRON_RAZON_SOCIAL =
            Pattern.compile("^[" + LETRAS + "0-9&'’.,()\\- ]+$");

    public static String razonSocial(String valor) {

        String texto = normalizarEspacios(valor);

        if (texto.isEmpty()) {
            throw new IllegalArgumentException("La razón social es obligatoria");
        }

        if (texto.length() < MIN_RAZON_SOCIAL || texto.length() > MAX_RAZON_SOCIAL) {
            throw new IllegalArgumentException(
                    "La razón social debe tener entre " + MIN_RAZON_SOCIAL
                            + " y " + MAX_RAZON_SOCIAL + " caracteres"
            );
        }

        if (!PATRON_RAZON_SOCIAL.matcher(texto).matches()) {
            throw new IllegalArgumentException(
                    "La razón social solo admite letras, números, espacios y los signos & . , ' - ( )"
            );
        }

        if (!UNA_LETRA.matcher(texto).find()) {
            throw new IllegalArgumentException(
                    "La razón social debe contener letras, no solo números"
            );
        }

        return texto;
    }

    // =========================================================
    // DIRECCIÓN
    // =========================================================

    public static final int MIN_DIRECCION = 5;
    public static final int MAX_DIRECCION = 255;
    public static final int MIN_LETRAS_DIRECCION = 3;

    private static final Pattern PATRON_DIRECCION =
            Pattern.compile("^[" + LETRAS + "0-9#°º/'’.,()\\- ]+$");

    public static String direccion(String valor) {

        String texto = normalizarEspacios(valor);

        if (texto.isEmpty()) {
            throw new IllegalArgumentException("La dirección es obligatoria");
        }

        if (texto.length() < MIN_DIRECCION || texto.length() > MAX_DIRECCION) {
            throw new IllegalArgumentException(
                    "La dirección debe tener entre " + MIN_DIRECCION
                            + " y " + MAX_DIRECCION + " caracteres"
            );
        }

        if (!PATRON_DIRECCION.matcher(texto).matches()) {
            throw new IllegalArgumentException(
                    "La dirección solo admite letras, números, espacios y los signos # ° / . , ' - ( )"
            );
        }

        if (contarLetras(texto) < MIN_LETRAS_DIRECCION) {
            throw new IllegalArgumentException(
                    "La dirección debe incluir el nombre de la calle o sector, no solo números"
            );
        }

        return texto;
    }

    // =========================================================
    // CORREO (solo @gmail.com, @hotmail.com u @outlook.com) - opcional
    // =========================================================

    public static final int MAX_CORREO = 100;

    private static final Pattern PATRON_CORREO_VETERINARIA =
            Pattern.compile("^[a-z0-9+_.-]+@(gmail\\.com|hotmail\\.com|outlook\\.com)$");

    /** Devuelve null si viene vacío. */
    public static String correo(String valor) {

        String correo = recortar(valor).toLowerCase();

        if (correo.isEmpty()) {
            return null;
        }

        if (correo.length() > MAX_CORREO
                || !PATRON_CORREO_VETERINARIA.matcher(correo).matches()
                || correo.startsWith(".")
                || correo.contains("..")
                || correo.contains(".@")) {
            throw new IllegalArgumentException(
                    "El correo debe ser una dirección válida @gmail.com, @hotmail.com u @outlook.com"
            );
        }

        return correo;
    }

    // =========================================================
    // TELÉFONO (10 dígitos, empieza por 0) - opcional
    // =========================================================

    public static final int MIN_TELEFONO = 10;
    public static final int MAX_TELEFONO = 10;

    /** Ecuador: 10 dígitos empezando por 0 (celular 09…, fijo con código 02…, 04…). */
    private static final Pattern PATRON_TELEFONO =
            Pattern.compile("^0\\d{9}$");

    /** Devuelve null si viene vacío. */
    public static String telefono(String valor) {

        String telefono = recortar(valor);

        if (telefono.isEmpty()) {
            return null;
        }

        if (!PATRON_TELEFONO.matcher(telefono).matches()) {
            throw new IllegalArgumentException(
                    "El teléfono debe tener exactamente " + MAX_TELEFONO
                            + " dígitos y empezar por 0, sin letras ni símbolos"
            );
        }

        return telefono;
    }

    // =========================================================
    // USUARIO DEL ADMINISTRADOR
    // =========================================================

    public static final int MIN_USUARIO = 4;
    public static final int MAX_USUARIO = 50;

    private static final Pattern PATRON_USUARIO =
            Pattern.compile("^[A-Za-z0-9._-]+$");

    public static String usuario(String valor) {

        String usuario = recortar(valor);

        if (usuario.isEmpty()) {
            throw new IllegalArgumentException("El nombre de usuario es obligatorio");
        }

        if (usuario.length() < MIN_USUARIO || usuario.length() > MAX_USUARIO) {
            throw new IllegalArgumentException(
                    "El usuario debe tener entre " + MIN_USUARIO + " y "
                            + MAX_USUARIO + " caracteres"
            );
        }

        if (!PATRON_USUARIO.matcher(usuario).matches()) {
            throw new IllegalArgumentException(
                    "El usuario solo admite letras, números, punto, guion y guion bajo (sin espacios)"
            );
        }

        if (!UNA_LETRA.matcher(usuario).find()) {
            throw new IllegalArgumentException("El usuario debe contener al menos una letra");
        }

        return usuario;
    }

    // =========================================================
    // NOMBRES DEL ADMINISTRADOR
    // =========================================================

    public static final int MIN_NOMBRES = 3;
    public static final int MAX_NOMBRES = 100;

    private static final Pattern PATRON_NOMBRES =
            Pattern.compile("^[" + LETRAS + "'’.,\\- ]+$");

    public static String nombres(String valor) {

        String texto = normalizarEspacios(valor);

        if (texto.isEmpty()) {
            throw new IllegalArgumentException("Los nombres son obligatorios");
        }

        if (texto.length() < MIN_NOMBRES || texto.length() > MAX_NOMBRES) {
            throw new IllegalArgumentException(
                    "Los nombres deben tener entre " + MIN_NOMBRES + " y "
                            + MAX_NOMBRES + " caracteres"
            );
        }

        if (!PATRON_NOMBRES.matcher(texto).matches() || contarLetras(texto) < 2) {
            throw new IllegalArgumentException(
                    "Los nombres solo admiten letras y espacios, sin números ni símbolos"
            );
        }

        return texto;
    }

    // =========================================================
    // AUXILIARES
    // =========================================================

    private static String recortar(String valor) {
        return valor == null ? "" : valor.trim();
    }

    private static String normalizarEspacios(String valor) {
        return recortar(valor).replaceAll("\\s+", " ");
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
