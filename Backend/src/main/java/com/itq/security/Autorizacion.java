package com.itq.security;

import com.itq.config.ConexionBD;

import jakarta.servlet.http.HttpServletRequest;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public final class Autorizacion {

    private Autorizacion() {
    }

    public static void exigir(
            HttpServletRequest req,
            String modulo,
            String accion
    ) {

        Integer idRol =
                (Integer) req.getAttribute("idRol");

        String rol =
                (String) req.getAttribute("rol");

        if (idRol == null) {
            throw new SecurityException(
                    "No se pudo determinar el rol del usuario"
            );
        }

        /*
         * El SuperUsuario tiene acceso global.
         */
        if (rol != null &&
                rol.equalsIgnoreCase("SuperUsuario")) {

            return;
        }

        try {

            if (!permite(
                    idRol,
                    modulo,
                    accion
            )) {

                throw new SecurityException(
                        "No tiene permisos para realizar esta operación"
                );
            }

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "No se pudo verificar la autorización",
                    e
            );
        }
    }

    public static boolean permite(
            Integer idRol,
            String modulo,
            String accion
    ) throws SQLException {

        String sql = """
                SELECT 1
                FROM rol_permiso rp
                INNER JOIN permiso p
                    ON p.id_permiso = rp.id_permiso
                WHERE rp.id_rol = ?
                  AND UPPER(p.modulo) = UPPER(?)
                  AND UPPER(p.accion) = UPPER(?)
                LIMIT 1
                """;

        try (
                Connection cn =
                        ConexionBD.obtenerConexion();

                PreparedStatement ps =
                        cn.prepareStatement(sql)
        ) {

            ps.setInt(1, idRol);
            ps.setString(2, modulo);
            ps.setString(3, accion);

            try (ResultSet rs =
                         ps.executeQuery()) {

                return rs.next();
            }
        }
    }

    // =========================================================
    // AYUDAS PARA SERVLETS
    // =========================================================

    public static final String ROL_SUPER_USUARIO = "SuperUsuario";

    public static final String ROL_ADMIN_LOCAL = "Administrador Local";

    public static boolean tieneRol(
            HttpServletRequest req,
            String nombreRol
    ) {

        String rol =
                (String) req.getAttribute("rol");

        return rol != null &&
                rol.equalsIgnoreCase(nombreRol);
    }

    /**
     * Solo el SuperUsuario (dueño de la plataforma).
     * Se usa en todo lo que es común a TODAS las veterinarias:
     * especies, razas, vacunas, IVA, roles y permisos.
     */
    public static void exigirSuperUsuario(
            HttpServletRequest req
    ) {

        if (!tieneRol(req, ROL_SUPER_USUARIO)) {

            throw new SecurityException(
                    "Solo el administrador de la plataforma puede modificar esta información"
            );
        }
    }

    /**
     * Traduce el método HTTP a la acción del permiso:
     * GET = LISTAR (o VER si trae id), POST = CREAR,
     * PUT = EDITAR, DELETE = ELIMINAR.
     */
    public static void exigirSegunMetodo(
            HttpServletRequest req,
            String modulo
    ) {

        String accion;

        switch (req.getMethod().toUpperCase()) {

            case "GET":
                String path = req.getPathInfo();
                accion = (path == null || path.isBlank() || path.equals("/"))
                        ? "LISTAR"
                        : "VER";
                break;

            case "POST":
                accion = "CREAR";
                break;

            case "PUT":
                accion = "EDITAR";
                break;

            case "DELETE":
                accion = "ELIMINAR";
                break;

            default:
                throw new SecurityException(
                        "Operación no permitida"
                );
        }

        exigir(req, modulo, accion);
    }

    /**
     * Datos comunes de la plataforma: cualquier usuario autenticado
     * puede consultarlos (los necesita en los formularios), pero solo
     * el SuperUsuario puede crearlos, editarlos o borrarlos.
     */
    public static void exigirLecturaLibreEscrituraSuperUsuario(
            HttpServletRequest req
    ) {

        if (!"GET".equalsIgnoreCase(req.getMethod())) {

            exigirSuperUsuario(req);
        }
    }
}