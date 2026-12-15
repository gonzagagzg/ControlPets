package com.itq.service;

import com.itq.config.ConexionBD;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Recetas ya despachadas en farmacia que todavía no se han cobrado,
 * para que Recepción las facture al dueño de la mascota.
 * Solo expone lo necesario para cobrar: productos y cantidades entregadas.
 */
public class RecetaPorFacturarService {

    public record Linea(UUID idProducto, int cantidad) {
    }

    public record RecetaPorFacturar(
            UUID idReceta,
            OffsetDateTime fechaDespacho,
            String mascota,
            List<Linea> lineas
    ) {
    }

    public List<RecetaPorFacturar> listar(UUID idEmpresa, UUID idCliente) throws SQLException {

        if (idEmpresa == null) {
            throw new IllegalArgumentException("El usuario no tiene una empresa asignada");
        }
        if (idCliente == null) {
            throw new IllegalArgumentException("El cliente es obligatorio");
        }

        String sql = """
                SELECT r.id_receta, r.fecha_despacho, m.nombre AS mascota,
                       rd.id_producto, SUM(rd.cantidad) AS cantidad
                FROM receta r
                JOIN historial_clinico h ON h.id_historial = r.id_historial
                JOIN cita c              ON c.id_cita = h.id_cita
                JOIN mascota m           ON m.id_mascota = c.id_mascota
                JOIN receta_detalle rd   ON rd.id_receta = r.id_receta
                WHERE r.id_empresa = ?
                  AND m.id_cliente = ?
                  AND r.estado = 'Despachada'
                  AND NOT EXISTS (
                      SELECT 1 FROM factura f
                      WHERE f.id_receta = r.id_receta
                        AND LOWER(f.estado) <> 'anulada'
                  )
                GROUP BY r.id_receta, r.fecha_despacho, m.nombre, rd.id_producto
                ORDER BY r.fecha_despacho DESC
                """;

        Map<UUID, RecetaPorFacturar> recetas = new LinkedHashMap<>();

        try (Connection cn = ConexionBD.obtenerConexion();
             PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setObject(1, idEmpresa);
            ps.setObject(2, idCliente);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    UUID idReceta = rs.getObject("id_receta", UUID.class);
                    RecetaPorFacturar receta = recetas.computeIfAbsent(idReceta, id -> {
                        try {
                            return new RecetaPorFacturar(
                                    id,
                                    rs.getObject("fecha_despacho", OffsetDateTime.class),
                                    rs.getString("mascota"),
                                    new ArrayList<>());
                        } catch (SQLException e) {
                            throw new IllegalStateException(e);
                        }
                    });
                    receta.lineas().add(new Linea(
                            rs.getObject("id_producto", UUID.class),
                            rs.getInt("cantidad")));
                }
            }
        }

        return new ArrayList<>(recetas.values());
    }
}
