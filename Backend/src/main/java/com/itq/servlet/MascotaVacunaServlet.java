package com.itq.servlet;

import com.itq.dto.ApiResponse;
import com.itq.model.MascotaVacuna;
import com.itq.security.Autorizacion;
import com.itq.service.MascotaVacunaService;
import com.itq.util.HttpUtil;
import com.itq.util.JsonUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.UUID;

@WebServlet("/api/mascota-vacunas/*")
public class MascotaVacunaServlet extends HttpServlet {

    private final MascotaVacunaService service = new MascotaVacunaService();

    private final com.itq.dao.VeterinarioDAO veterinarioDao = new com.itq.dao.VeterinarioDAO();

    /**
     * Control de acceso previo a doGet/doPost/doPut/doDelete:
     * permisos del módulo VACUNACION según el método HTTP.
     */
    @Override
    protected void service(
            HttpServletRequest req,
            HttpServletResponse resp
    ) throws ServletException, IOException {

        try {

            Autorizacion.exigirSegunMetodo(req, "VACUNACION");

        } catch (SecurityException e) {

            HttpUtil.error(resp, 403, e.getMessage());
            return;
        }

        super.service(req, resp);
    }

    @Override protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        UUID idEmpresa = empresaDeSesion(req);
        String raw = valorId(req);
        try {
            if (raw == null) {
                HttpUtil.json(resp, 200, ApiResponse.ok("Listado", service.listar(idEmpresa)));
                return;
            }
            UUID id = UUID.fromString(raw);
            var encontrado = service.buscarPorId(id, idEmpresa);
            if (encontrado.isEmpty()) { HttpUtil.error(resp, 404, "Registro no encontrado"); return; }
            HttpUtil.json(resp, 200, ApiResponse.ok("Registro encontrado", encontrado.get()));
        } catch (IllegalArgumentException e) { HttpUtil.error(resp, 400, "Identificador inválido"); }
          catch (SQLException e) { HttpUtil.errorBaseDatos(resp, e); }
    }

    @Override protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            MascotaVacuna obj = JsonUtil.gson().fromJson(req.getReader(), MascotaVacuna.class);
            HttpUtil.json(resp, 201, ApiResponse.ok("Registro creado", service.crear(obj, empresaDeSesion(req), veterinarioDeSesion(req))));
        } catch (IllegalArgumentException e) { HttpUtil.errorValidacion(resp, e); }
          catch (SQLException e) { HttpUtil.errorBaseDatos(resp, e); }
          catch (Exception e) { HttpUtil.errorSolicitud(resp, e); }
    }

    @Override protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        UUID id;
        try {
            id = UUID.fromString(valorId(req));
        } catch (Exception e) { HttpUtil.error(resp, 400, "Identificador inválido"); return; }
        try {
            MascotaVacuna obj = JsonUtil.gson().fromJson(req.getReader(), MascotaVacuna.class);
            if (obj == null) { HttpUtil.error(resp, 400, "Los datos de vacunación son obligatorios"); return; }
            obj.setIdMascotaVacuna(id);
            if (!service.actualizar(obj, empresaDeSesion(req), veterinarioDeSesion(req))) { HttpUtil.error(resp, 404, "Registro no encontrado"); return; }
            HttpUtil.json(resp, 200, ApiResponse.ok("Registro actualizado", obj));
        } catch (IllegalArgumentException e) { HttpUtil.errorValidacion(resp, e); }
          catch (SQLException e) { HttpUtil.errorBaseDatos(resp, e); }
          catch (Exception e) { HttpUtil.errorSolicitud(resp, e); }
    }

    @Override protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        UUID id;
        try {
            id = UUID.fromString(valorId(req));
        } catch (Exception e) { HttpUtil.error(resp, 400, "Identificador inválido"); return; }
        try {
            if (!service.eliminar(id, empresaDeSesion(req))) { HttpUtil.error(resp, 404, "Registro no encontrado"); return; }
            resp.setStatus(204);
        } catch (SQLException e) { HttpUtil.errorBaseDatos(resp, e); }
    }

    /** Empresa del usuario autenticado (null solo para el SuperUsuario). */
    private UUID empresaDeSesion(HttpServletRequest req) {
        return (UUID) req.getAttribute("idEmpresa");
    }

    /**
     * Si quien registra es un Veterinario, la vacuna queda a su nombre.
     * Para otros roles devuelve null (pueden elegir el veterinario).
     */
    private UUID veterinarioDeSesion(HttpServletRequest req) throws SQLException {
        if (!Autorizacion.tieneRol(req, "Veterinario")) {
            return null;
        }
        UUID idUsuario = (UUID) req.getAttribute("idUsuario");
        return veterinarioDao.buscarPorUsuarioYEmpresa(idUsuario, empresaDeSesion(req))
                .orElseThrow(() -> new IllegalArgumentException(
                        "Su usuario aún no está registrado como veterinario. "
                                + "Pida al administrador que lo registre en Veterinarios"))
                .getIdVeterinario();
    }

    private String valorId(HttpServletRequest req) {
        String path = req.getPathInfo();
        if (path == null || path.equals("/") || path.isBlank()) return null;
        return path.substring(1).split("/")[0];
    }
}
