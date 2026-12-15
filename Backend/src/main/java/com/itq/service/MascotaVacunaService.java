package com.itq.service;

import com.itq.dao.MascotaDAO;
import com.itq.dao.MascotaVacunaDAO;
import com.itq.dao.VacunaDAO;
import com.itq.dao.VeterinarioDAO;
import com.itq.model.Mascota;
import com.itq.model.MascotaVacuna;
import com.itq.model.Vacuna;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Registro de vacunas aplicadas.
 *
 * - La empresa SIEMPRE se toma de la sesión (nunca del formulario).
 * - La próxima dosis la CALCULA el sistema: fecha de aplicación + intervalo
 *   de refuerzo de la vacuna (catálogo). Lo que envíe el formulario se ignora.
 * - Si quien registra es un Veterinario, la vacuna queda a su nombre.
 * idEmpresa == null solo ocurre con el SuperUsuario, que puede consultar
 * pero no registrar vacunas (no trabaja dentro de una veterinaria).
 */
public class MascotaVacunaService {

    private final MascotaVacunaDAO dao = new MascotaVacunaDAO();

    private final MascotaDAO mascotaDao = new MascotaDAO();

    private final VacunaDAO vacunaDao = new VacunaDAO();

    private final VeterinarioDAO veterinarioDao = new VeterinarioDAO();

    private static final Pattern PATRON_LOTE = Pattern.compile("^[A-Z0-9./\\- ]{1,50}$");

    private static final Pattern CARACTERES_PELIGROSOS = Pattern.compile("[<>{}]");

    public List<MascotaVacuna> listar(UUID idEmpresa) throws SQLException {
        return dao.listar(idEmpresa);
    }

    public Optional<MascotaVacuna> buscarPorId(UUID idMascotaVacuna, UUID idEmpresa) throws SQLException {
        return dao.buscarPorId(idMascotaVacuna, idEmpresa);
    }

    /**
     * @param idVeterinarioSesion veterinario del usuario autenticado si su rol es
     *                            Veterinario (se impone); null para otros roles.
     */
    public MascotaVacuna crear(MascotaVacuna obj, UUID idEmpresa, UUID idVeterinarioSesion) throws SQLException {
        exigirEmpresa(idEmpresa);
        if (obj == null) throw new IllegalArgumentException("Los datos de vacunación son obligatorios");
        obj.setIdEmpresa(idEmpresa);
        prepararYValidar(obj, idVeterinarioSesion);
        return dao.insertar(obj);
    }

    public boolean actualizar(MascotaVacuna obj, UUID idEmpresa, UUID idVeterinarioSesion) throws SQLException {
        exigirEmpresa(idEmpresa);
        if (obj == null) throw new IllegalArgumentException("Los datos de vacunación son obligatorios");
        obj.setIdEmpresa(idEmpresa);
        prepararYValidar(obj, idVeterinarioSesion);
        return dao.actualizar(obj);
    }

    public boolean eliminar(UUID idMascotaVacuna, UUID idEmpresa) throws SQLException {
        return dao.eliminar(idMascotaVacuna, idEmpresa);
    }

    private void exigirEmpresa(UUID idEmpresa) {
        if (idEmpresa == null) {
            throw new IllegalArgumentException("El usuario no tiene una empresa asignada");
        }
    }

    private void prepararYValidar(MascotaVacuna obj, UUID idVeterinarioSesion) throws SQLException {

        if (obj.getIdMascota() == null) {
            throw new IllegalArgumentException("La mascota es obligatoria");
        }

        if (obj.getIdVacuna() == null || obj.getIdVacuna() <= 0) {
            throw new IllegalArgumentException("La vacuna es obligatoria");
        }

        if (obj.getFechaAplicacion() == null) {
            throw new IllegalArgumentException("La fecha de aplicación es obligatoria");
        }

        Mascota mascota =
                mascotaDao.buscarPorIdYEmpresa(obj.getIdMascota(), obj.getIdEmpresa())
                        .orElseThrow(() -> new IllegalArgumentException(
                                "La mascota no pertenece a esta veterinaria"
                        ));

        Vacuna vacuna =
                vacunaDao.buscarPorId(obj.getIdVacuna())
                        .orElseThrow(() -> new IllegalArgumentException("La vacuna no existe"));

        validarFechaAplicacion(
                obj.getFechaAplicacion(),
                mascota.getFechaNacimiento(),
                LocalDate.now()
        );

        // Próxima dosis: siempre calculada por el sistema.
        obj.setFechaProximaDosis(
                calcularProximaDosis(obj.getFechaAplicacion(), vacuna.getIntervaloMeses())
        );

        // Veterinario que aplicó.
        if (idVeterinarioSesion != null) {
            obj.setIdVeterinario(idVeterinarioSesion);
        } else if (obj.getIdVeterinario() != null
                && veterinarioDao.buscarPorIdYEmpresa(obj.getIdVeterinario(), obj.getIdEmpresa()).isEmpty()) {
            throw new IllegalArgumentException("El veterinario no pertenece a esta veterinaria");
        }

        obj.setLote(normalizarLote(obj.getLote()));
        obj.setObservaciones(normalizarObservaciones(obj.getObservaciones()));
    }

    // =========================================================
    // REGLAS (estáticas para poder probarlas sin base de datos)
    // =========================================================

    /**
     * Se registra una vacuna YA aplicada: la fecha no puede ser futura
     * ni anterior al nacimiento de la mascota.
     */
    static void validarFechaAplicacion(
            LocalDate fechaAplicacion,
            LocalDate fechaNacimiento,
            LocalDate hoy
    ) {

        if (fechaAplicacion.isAfter(hoy)) {
            throw new IllegalArgumentException(
                    "La fecha de aplicación no puede ser futura: registre la vacuna el día que se aplica"
            );
        }

        if (fechaNacimiento != null && fechaAplicacion.isBefore(fechaNacimiento)) {
            throw new IllegalArgumentException(
                    "La fecha de aplicación no puede ser anterior al nacimiento de la mascota"
            );
        }
    }

    /**
     * Próxima dosis = fecha de aplicación + intervalo de la vacuna.
     * Si la vacuna no tiene intervalo (dosis única), no hay próxima dosis.
     * Ej.: 31/01 + 1 mes = 28/02 (o 29/02 en año bisiesto).
     */
    static LocalDate calcularProximaDosis(LocalDate fechaAplicacion, Integer intervaloMeses) {
        if (fechaAplicacion == null || intervaloMeses == null || intervaloMeses <= 0) {
            return null;
        }
        return fechaAplicacion.plusMonths(intervaloMeses);
    }

    /** Lote opcional: letras mayúsculas, números y . / - (máx. 50). */
    static String normalizarLote(String lote) {
        if (lote == null || lote.isBlank()) {
            return null;
        }
        String limpio = lote.trim().toUpperCase().replaceAll("\\s+", " ");
        if (!PATRON_LOTE.matcher(limpio).matches()) {
            throw new IllegalArgumentException(
                    "El lote solo admite letras, números y los signos . / - (máximo 50 caracteres)"
            );
        }
        return limpio;
    }

    /** Observaciones opcionales: máximo 255 caracteres, sin < > { }. */
    static String normalizarObservaciones(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String limpio = texto.trim();
        if (limpio.length() > 255) {
            throw new IllegalArgumentException("Las observaciones admiten máximo 255 caracteres");
        }
        if (CARACTERES_PELIGROSOS.matcher(limpio).find()) {
            throw new IllegalArgumentException("Las observaciones no pueden contener los caracteres < > { }");
        }
        return limpio;
    }
}
