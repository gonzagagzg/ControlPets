package com.itq.servlet;

import jakarta.servlet.ServletException;

import com.itq.security.Autorizacion;

import com.itq.dto.ApiResponse;
import com.itq.model.Receta;
import com.itq.service.RecetaService;
import com.itq.util.HttpUtil;
import com.itq.util.JsonUtil;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.UUID;

@WebServlet("/api/recetas/*")
public class RecetaServlet extends HttpServlet {
    private final RecetaService service = new RecetaService();


    /**
     * Control de acceso previo a doGet/doPost/doPut/doDelete.
     * Recetas: permisos del módulo RECETAS según el método HTTP.
     */
    @Override
    protected void service(
            HttpServletRequest req,
            HttpServletResponse resp
    ) throws ServletException, IOException {

        try {

            if (esDespacho(req)) {
                // POST /api/recetas/{id}/despachar: entrega en farmacia.
                Autorizacion.exigir(req, "RECETAS", "DESPACHAR");
            } else {
                Autorizacion.exigirSegunMetodo(req, "RECETAS");
            }

        } catch (SecurityException e) {

            HttpUtil.error(resp, 403, e.getMessage());
            return;
        }

        super.service(req, resp);
    }
    @Override protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            UUID idEmpresa = obtenerIdEmpresa(req);
            boolean superUsuario = esSuperUsuario(req);

            String raw = valorId(req);
            if (raw == null) {
                HttpUtil.json(resp, 200, ApiResponse.ok("Listado", service.listar(idEmpresa, superUsuario)));
                return;
            }

            UUID id = UUID.fromString(raw);
            var encontrado = service.buscarPorId(id, idEmpresa, superUsuario);
            if (encontrado.isEmpty()) { HttpUtil.error(resp, 404, "Registro no encontrado"); return; }
            HttpUtil.json(resp, 200, ApiResponse.ok("Registro encontrado", encontrado.get()));
        } catch (SecurityException e) { HttpUtil.error(resp, 403, e.getMessage()); }
          catch (IllegalArgumentException e) { HttpUtil.error(resp, 400, "Identificador inválido"); }
          catch (SQLException e) { HttpUtil.errorBaseDatos(resp, e); }
          catch (IllegalStateException e) { HttpUtil.errorInterno(resp, e); }
    }

    @Override protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (esDespacho(req)) {
            despachar(req, resp);
            return;
        }
        try {
            UUID idEmpresa = obtenerIdEmpresa(req);
            boolean superUsuario = esSuperUsuario(req);

            Receta obj = JsonUtil.gson().fromJson(req.getReader(), Receta.class);
            HttpUtil.json(resp, 201, ApiResponse.ok("Registro creado", service.crear(obj, idEmpresa, superUsuario)));
        } catch (SecurityException e) { HttpUtil.error(resp, 403, e.getMessage()); }
          catch (IllegalArgumentException e) { HttpUtil.errorValidacion(resp, e); }
          catch (SQLException e) { HttpUtil.errorBaseDatos(resp, e); }
          catch (IllegalStateException e) { HttpUtil.errorInterno(resp, e); }
          catch (Exception e) { HttpUtil.errorSolicitud(resp, e); }
    }

    @Override protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            UUID idEmpresa = obtenerIdEmpresa(req);
            boolean superUsuario = esSuperUsuario(req);

            String raw = valorId(req);
            if (raw == null) { HttpUtil.error(resp, 400, "Identificador obligatorio"); return; }

            UUID id = UUID.fromString(raw);
            Receta obj = JsonUtil.gson().fromJson(req.getReader(), Receta.class);
            if (obj == null) { HttpUtil.error(resp, 400, "Los datos de la receta son obligatorios"); return; }
            obj.setIdReceta(id);

            if (!service.actualizar(obj, idEmpresa, superUsuario)) {
                HttpUtil.error(resp, 404, "Registro no encontrado");
                return;
            }
            HttpUtil.json(resp, 200, ApiResponse.ok("Registro actualizado", obj));
        } catch (SecurityException e) { HttpUtil.error(resp, 403, e.getMessage()); }
          catch (IllegalArgumentException e) { HttpUtil.errorValidacion(resp, e); }
          catch (SQLException e) { HttpUtil.errorBaseDatos(resp, e); }
          catch (IllegalStateException e) { HttpUtil.errorInterno(resp, e); }
          catch (Exception e) { HttpUtil.errorSolicitud(resp, e); }
    }

    @Override protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            UUID idEmpresa = obtenerIdEmpresa(req);
            boolean superUsuario = esSuperUsuario(req);

            String raw = valorId(req);
            if (raw == null) { HttpUtil.error(resp, 400, "Identificador obligatorio"); return; }

            UUID id = UUID.fromString(raw);
            if (!service.eliminar(id, idEmpresa, superUsuario)) {
                HttpUtil.error(resp, 404, "Registro no encontrado");
                return;
            }
            resp.setStatus(204);
        } catch (SecurityException e) { HttpUtil.error(resp, 403, e.getMessage()); }
          catch (IllegalArgumentException e) { HttpUtil.error(resp, 400, "Identificador inválido"); }
          catch (SQLException e) { HttpUtil.errorBaseDatos(resp, e); }
          catch (IllegalStateException e) { HttpUtil.errorInterno(resp, e); }
    }

    private UUID obtenerIdEmpresa(HttpServletRequest req) {
        return (UUID) req.getAttribute("idEmpresa");
    }

    private boolean esSuperUsuario(HttpServletRequest req) {
        String rol = (String) req.getAttribute("rol");
        return rol != null && rol.equalsIgnoreCase("SuperUsuario");
    }

    private String valorId(HttpServletRequest req) {
        String path = req.getPathInfo();
        if (path == null || path.equals("/") || path.isBlank()) return null;
        String valor = path.substring(1).split("/")[0];
        return valor.isBlank() ? null : valor;
    }

    // =========================================================
    // DESPACHO EN FARMACIA
    // =========================================================

    private final com.itq.service.DespachoRecetaService despachoService =
            new com.itq.service.DespachoRecetaService();

    /** ¿Es POST /api/recetas/{id}/despachar ? */
    private boolean esDespacho(HttpServletRequest req) {
        String path = req.getPathInfo();
        return "POST".equalsIgnoreCase(req.getMethod())
                && path != null
                && path.matches("^/[^/]+/despachar/?$");
    }

    private void despachar(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        UUID idReceta;
        try {
            idReceta = UUID.fromString(req.getPathInfo().split("/")[1]);
        } catch (Exception e) {
            HttpUtil.error(resp, 400, "Identificador inválido");
            return;
        }
        try {
            UUID idEmpresa = obtenerIdEmpresa(req);
            UUID idUsuario = (UUID) req.getAttribute("idUsuario");
            despachoService.despachar(idReceta, idEmpresa, idUsuario);
            HttpUtil.json(resp, 200, ApiResponse.ok(
                    "Receta despachada. El stock se descontó del inventario.",
                    service.buscarPorId(idReceta, idEmpresa, false).orElse(null)));
        } catch (IllegalArgumentException e) { HttpUtil.errorValidacion(resp, e); }
          catch (SQLException e) { HttpUtil.errorBaseDatos(resp, e); }
    }
}
