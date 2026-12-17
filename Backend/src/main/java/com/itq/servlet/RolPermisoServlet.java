package com.itq.servlet;

import jakarta.servlet.ServletException;

import com.itq.security.Autorizacion;

import com.itq.dto.ApiResponse;
import com.itq.model.RolPermiso;
import com.itq.service.RolPermisoService;
import com.itq.util.HttpUtil;
import com.itq.util.JsonUtil;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;

@WebServlet("/api/rol-permisos/*")
public class RolPermisoServlet extends HttpServlet {
    private final RolPermisoService service = new RolPermisoService();


    /**
     * Control de acceso previo a doGet/doPost/doPut/doDelete.
     * Matriz rol-permiso (común a todas las veterinarias): solo lectura salvo para el SuperUsuario.
     */
    @Override
    protected void service(
            HttpServletRequest req,
            HttpServletResponse resp
    ) throws ServletException, IOException {

        try {

            // Consultar: cualquier usuario autenticado (la matriz se puede consultar (cada rol solo ve sus propias filas, salvo SuperUsuario y Administrador Local));
            // el menú del frontend se arma con esta información.
            // Crear, editar o borrar: solo el SuperUsuario (es común a todas las veterinarias).
            Autorizacion.exigirLecturaLibreEscrituraSuperUsuario(req);

        } catch (SecurityException e) {

            HttpUtil.error(resp, 403, e.getMessage());
            return;
        }

        super.service(req, resp);
    }
    @Override protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            if (req.getParameter("idRol") == null) {
                var lista = service.listar();
                // Los roles operativos solo ven sus propios permisos.
                if (!Autorizacion.tieneRol(req, Autorizacion.ROL_SUPER_USUARIO)
                        && !Autorizacion.tieneRol(req, Autorizacion.ROL_ADMIN_LOCAL)) {
                    Integer idRolSesion = (Integer) req.getAttribute("idRol");
                    lista = lista.stream()
                            .filter(rp -> idRolSesion != null && idRolSesion.equals(rp.getIdRol()))
                            .toList();
                }
                HttpUtil.json(resp, 200, ApiResponse.ok("Listado", lista));
                return;
            }
            Integer idRol = Integer.valueOf(req.getParameter("idRol"));
            Integer idPermiso = Integer.valueOf(req.getParameter("idPermiso"));
            var encontrado = service.buscarPorId(idRol, idPermiso);
            if (encontrado.isEmpty()) { HttpUtil.error(resp, 404, "Registro no encontrado"); return; }
            HttpUtil.json(resp, 200, ApiResponse.ok("Registro encontrado", encontrado.get()));
        } catch (IllegalArgumentException e) { HttpUtil.error(resp, 400, "Identificador inválido"); }
          catch (SQLException e) { HttpUtil.errorBaseDatos(resp, e); }
    }

    @Override protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            RolPermiso obj = JsonUtil.gson().fromJson(req.getReader(), RolPermiso.class);
            HttpUtil.json(resp, 201, ApiResponse.ok("Registro creado", service.crear(obj)));
        } catch (SQLException e) { HttpUtil.errorBaseDatos(resp, e); }
          catch (Exception e) { HttpUtil.errorSolicitud(resp, e); }
    }

    @Override protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            Integer idRol = Integer.valueOf(req.getParameter("idRol"));
            Integer idPermiso = Integer.valueOf(req.getParameter("idPermiso"));
            RolPermiso obj = JsonUtil.gson().fromJson(req.getReader(), RolPermiso.class);
            obj.setIdRol(idRol);
            obj.setIdPermiso(idPermiso);
            if (!service.actualizar(obj)) { HttpUtil.error(resp, 404, "Registro no encontrado"); return; }
            HttpUtil.json(resp, 200, ApiResponse.ok("Registro actualizado", obj));
        } catch (SQLException e) { HttpUtil.errorBaseDatos(resp, e); }
          catch (Exception e) { HttpUtil.errorSolicitud(resp, e); }
    }

    @Override protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            Integer idRol = Integer.valueOf(req.getParameter("idRol"));
            Integer idPermiso = Integer.valueOf(req.getParameter("idPermiso"));
            if (!service.eliminar(idRol, idPermiso)) { HttpUtil.error(resp, 404, "Registro no encontrado"); return; }
            resp.setStatus(204);
        } catch (SQLException e) { HttpUtil.errorBaseDatos(resp, e); }
          catch (Exception e) { HttpUtil.error(resp, 400, "Identificador inválido"); }
    }


}
