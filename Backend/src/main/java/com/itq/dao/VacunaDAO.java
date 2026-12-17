package com.itq.dao;

import com.itq.config.ConexionBD;
import com.itq.model.Vacuna;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class VacunaDAO {

    private static final String COLUMNAS = "id_vacuna, nombre, intervalo_meses";

    public List<Vacuna> listar() throws SQLException {
        String sql = "SELECT " + COLUMNAS + " FROM vacuna ORDER BY nombre";
        List<Vacuna> lista = new ArrayList<>();
        try (Connection cn = ConexionBD.obtenerConexion(); PreparedStatement ps = cn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) lista.add(mapear(rs));
        }
        return lista;
    }

    public Optional<Vacuna> buscarPorId(Integer idVacuna) throws SQLException {
        String sql = "SELECT " + COLUMNAS + " FROM vacuna WHERE id_vacuna = ?";
        try (Connection cn = ConexionBD.obtenerConexion(); PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setObject(1, idVacuna);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(mapear(rs)) : Optional.empty(); }
        }
    }

    public Vacuna insertar(Vacuna obj) throws SQLException {
        String sql = "INSERT INTO vacuna (nombre, intervalo_meses) VALUES (?, ?) RETURNING id_vacuna";
        try (Connection cn = ConexionBD.obtenerConexion(); PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setString(1, obj.getNombre());
            ps.setObject(2, obj.getIntervaloMeses(), Types.INTEGER);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("No se generó la clave primaria");
                obj.setIdVacuna((Integer) rs.getObject("id_vacuna"));
            }
        }
        return obj;
    }

    public boolean actualizar(Vacuna obj) throws SQLException {
        String sql = "UPDATE vacuna SET nombre = ?, intervalo_meses = ? WHERE id_vacuna = ?";
        try (Connection cn = ConexionBD.obtenerConexion(); PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setString(1, obj.getNombre());
            ps.setObject(2, obj.getIntervaloMeses(), Types.INTEGER);
            ps.setObject(3, obj.getIdVacuna());
            return ps.executeUpdate() > 0;
        }
    }

    public boolean eliminar(Integer idVacuna) throws SQLException {
        String sql = "DELETE FROM vacuna WHERE id_vacuna = ?";
        try (Connection cn = ConexionBD.obtenerConexion(); PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setObject(1, idVacuna);
            return ps.executeUpdate() > 0;
        }
    }

    private Vacuna mapear(ResultSet rs) throws SQLException {
        Vacuna obj = new Vacuna();
        obj.setIdVacuna((Integer) rs.getObject("id_vacuna"));
        obj.setNombre(rs.getString("nombre"));
        obj.setIntervaloMeses((Integer) rs.getObject("intervalo_meses"));
        return obj;
    }
}
