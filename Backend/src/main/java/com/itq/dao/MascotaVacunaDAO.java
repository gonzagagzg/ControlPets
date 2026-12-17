package com.itq.dao;

import com.itq.config.ConexionBD;
import com.itq.model.MascotaVacuna;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Acceso a datos de vacunaciones.
 * Todas las consultas se filtran por empresa (veterinaria) para que
 * ninguna veterinaria vea ni modifique registros de otra.
 * Cuando idEmpresa es null (SuperUsuario) no se filtra.
 */
public class MascotaVacunaDAO {

    private static final String COLUMNAS =
            "id_mascota_vacuna, id_empresa, id_mascota, id_vacuna, fecha_aplicacion, "
            + "lote, fecha_proxima_dosis, id_veterinario, observaciones";

    public List<MascotaVacuna> listar(UUID idEmpresa) throws SQLException {
        String sql = "SELECT " + COLUMNAS + " FROM mascota_vacuna"
                + (idEmpresa != null ? " WHERE id_empresa = ?" : "")
                + " ORDER BY fecha_aplicacion DESC";
        List<MascotaVacuna> lista = new ArrayList<>();
        try (Connection cn = ConexionBD.obtenerConexion();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            if (idEmpresa != null) ps.setObject(1, idEmpresa);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
            }
        }
        return lista;
    }

    public Optional<MascotaVacuna> buscarPorId(UUID idMascotaVacuna, UUID idEmpresa) throws SQLException {
        String sql = "SELECT " + COLUMNAS + " FROM mascota_vacuna WHERE id_mascota_vacuna = ?"
                + (idEmpresa != null ? " AND id_empresa = ?" : "");
        try (Connection cn = ConexionBD.obtenerConexion();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setObject(1, idMascotaVacuna);
            if (idEmpresa != null) ps.setObject(2, idEmpresa);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        }
    }

    public MascotaVacuna insertar(MascotaVacuna obj) throws SQLException {
        String sql = "INSERT INTO mascota_vacuna (id_empresa, id_mascota, id_vacuna, fecha_aplicacion,"
                + " lote, fecha_proxima_dosis, id_veterinario, observaciones)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id_mascota_vacuna";
        try (Connection cn = ConexionBD.obtenerConexion();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setObject(1, obj.getIdEmpresa());
            ps.setObject(2, obj.getIdMascota());
            ps.setObject(3, obj.getIdVacuna());
            ps.setObject(4, obj.getFechaAplicacion());
            ps.setString(5, obj.getLote());
            ps.setObject(6, obj.getFechaProximaDosis(), Types.DATE);
            ps.setObject(7, obj.getIdVeterinario(), Types.OTHER);
            ps.setString(8, obj.getObservaciones());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("No se generó la clave primaria");
                obj.setIdMascotaVacuna(rs.getObject("id_mascota_vacuna", UUID.class));
            }
        }
        return obj;
    }

    /** Solo actualiza si el registro pertenece a la empresa indicada. */
    public boolean actualizar(MascotaVacuna obj) throws SQLException {
        String sql = "UPDATE mascota_vacuna SET id_mascota = ?, id_vacuna = ?, fecha_aplicacion = ?,"
                + " lote = ?, fecha_proxima_dosis = ?, id_veterinario = ?, observaciones = ?"
                + " WHERE id_mascota_vacuna = ? AND id_empresa = ?";
        try (Connection cn = ConexionBD.obtenerConexion();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setObject(1, obj.getIdMascota());
            ps.setObject(2, obj.getIdVacuna());
            ps.setObject(3, obj.getFechaAplicacion());
            ps.setString(4, obj.getLote());
            ps.setObject(5, obj.getFechaProximaDosis(), Types.DATE);
            ps.setObject(6, obj.getIdVeterinario(), Types.OTHER);
            ps.setString(7, obj.getObservaciones());
            ps.setObject(8, obj.getIdMascotaVacuna());
            ps.setObject(9, obj.getIdEmpresa());
            return ps.executeUpdate() > 0;
        }
    }

    /** Solo elimina si el registro pertenece a la empresa indicada (null = SuperUsuario). */
    public boolean eliminar(UUID idMascotaVacuna, UUID idEmpresa) throws SQLException {
        String sql = "DELETE FROM mascota_vacuna WHERE id_mascota_vacuna = ?"
                + (idEmpresa != null ? " AND id_empresa = ?" : "");
        try (Connection cn = ConexionBD.obtenerConexion();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setObject(1, idMascotaVacuna);
            if (idEmpresa != null) ps.setObject(2, idEmpresa);
            return ps.executeUpdate() > 0;
        }
    }

    private MascotaVacuna mapear(ResultSet rs) throws SQLException {
        MascotaVacuna obj = new MascotaVacuna();
        obj.setIdMascotaVacuna(rs.getObject("id_mascota_vacuna", UUID.class));
        obj.setIdEmpresa(rs.getObject("id_empresa", UUID.class));
        obj.setIdMascota(rs.getObject("id_mascota", UUID.class));
        obj.setIdVacuna((Integer) rs.getObject("id_vacuna"));
        obj.setFechaAplicacion(rs.getObject("fecha_aplicacion", LocalDate.class));
        obj.setLote(rs.getString("lote"));
        obj.setFechaProximaDosis(rs.getObject("fecha_proxima_dosis", LocalDate.class));
        obj.setIdVeterinario(rs.getObject("id_veterinario", UUID.class));
        obj.setObservaciones(rs.getString("observaciones"));
        return obj;
    }
}
