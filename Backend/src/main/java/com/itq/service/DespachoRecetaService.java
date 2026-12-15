package com.itq.service;

import com.itq.config.ConexionBD;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Despacho de recetas en farmacia.
 *
 * Al despachar, en UNA sola transacción:
 *   1. Se bloquea la receta (FOR UPDATE) y se verifica que esté "Pendiente".
 *   2. Se bloquean los productos recetados y se verifica stock y caducidad.
 *   3. Se descuenta el stock y se registra un movimiento de inventario
 *      tipo DESPACHO por cada producto.
 *   4. La receta pasa a "Despachada" con fecha y usuario que la entregó.
 * Si algo falla, no se descuenta nada (rollback).
 *
 * La factura NO se genera aquí: la emite Recepción.
 */
public class DespachoRecetaService {

    public static final String ESTADO_PENDIENTE = "Pendiente";
    public static final String ESTADO_DESPACHADA = "Despachada";

    /** Lo que se necesita para verificar una línea de la receta. */
    record Linea(UUID idProducto, String nombre, int cantidad, int stockActual, LocalDate fechaCaducidad) {
    }

    public void despachar(UUID idReceta, UUID idEmpresa, UUID idUsuario) throws SQLException {

        if (idReceta == null) {
            throw new IllegalArgumentException("La receta es obligatoria");
        }
        if (idEmpresa == null) {
            throw new IllegalArgumentException("El usuario no tiene una empresa asignada");
        }

        try (Connection cn = ConexionBD.obtenerConexion()) {

            boolean autoCommitOriginal = cn.getAutoCommit();
            cn.setAutoCommit(false);

            try {
                String estado = bloquearReceta(cn, idReceta, idEmpresa);

                if (ESTADO_DESPACHADA.equalsIgnoreCase(estado)) {
                    throw new IllegalArgumentException("La receta ya fue despachada");
                }

                List<Linea> lineas = bloquearLineas(cn, idReceta, idEmpresa);

                Map<UUID, Integer> aDescontar = verificarDisponibilidad(lineas, LocalDate.now());

                for (Map.Entry<UUID, Integer> e : aDescontar.entrySet()) {
                    descontarStock(cn, e.getKey(), idEmpresa, e.getValue());
                    registrarMovimiento(cn, idEmpresa, e.getKey(), e.getValue());
                }

                marcarDespachada(cn, idReceta, idEmpresa, idUsuario);

                cn.commit();

            } catch (SQLException | RuntimeException e) {
                cn.rollback();
                throw e;
            } finally {
                cn.setAutoCommit(autoCommitOriginal);
            }
        }
    }

    // =========================================================
    // REGLA DE NEGOCIO (estática para probarla sin base de datos)
    // =========================================================

    /**
     * Suma las cantidades por producto (un mismo medicamento puede estar en
     * varias líneas) y verifica que haya stock suficiente y que no esté caducado.
     *
     * @return unidades a descontar por producto
     */
    static Map<UUID, Integer> verificarDisponibilidad(List<Linea> lineas, LocalDate hoy) {

        if (lineas == null || lineas.isEmpty()) {
            throw new IllegalArgumentException("La receta no tiene medicamentos para despachar");
        }

        Map<UUID, Integer> totales = new LinkedHashMap<>();
        Map<UUID, Linea> porProducto = new LinkedHashMap<>();

        for (Linea l : lineas) {
            totales.merge(l.idProducto(), l.cantidad(), Integer::sum);
            porProducto.putIfAbsent(l.idProducto(), l);
        }

        List<String> problemas = new ArrayList<>();

        for (Map.Entry<UUID, Integer> e : totales.entrySet()) {
            Linea l = porProducto.get(e.getKey());
            if (l.fechaCaducidad() != null && l.fechaCaducidad().isBefore(hoy)) {
                problemas.add(l.nombre() + " está caducado");
            } else if (l.stockActual() < e.getValue()) {
                problemas.add(l.nombre() + ": se necesitan " + e.getValue()
                        + " y hay " + Math.max(l.stockActual(), 0));
            }
        }

        if (!problemas.isEmpty()) {
            throw new IllegalArgumentException(
                    "No se puede despachar. " + String.join("; ", problemas));
        }

        return totales;
    }

    // =========================================================
    // ACCESO A DATOS (dentro de la transacción)
    // =========================================================

    private String bloquearReceta(Connection cn, UUID idReceta, UUID idEmpresa) throws SQLException {
        String sql = "SELECT estado FROM receta WHERE id_receta = ? AND id_empresa = ? FOR UPDATE";
        try (PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setObject(1, idReceta);
            ps.setObject(2, idEmpresa);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("La receta no existe en esta veterinaria");
                }
                return rs.getString("estado");
            }
        }
    }

    private List<Linea> bloquearLineas(Connection cn, UUID idReceta, UUID idEmpresa) throws SQLException {
        String sql = """
                SELECT rd.id_producto, p.nombre, rd.cantidad, p.stock_actual, p.fecha_caducidad
                FROM receta_detalle rd
                JOIN producto p ON p.id_producto = rd.id_producto
                WHERE rd.id_receta = ?
                  AND p.id_empresa = ?
                FOR UPDATE OF p
                """;
        List<Linea> lineas = new ArrayList<>();
        try (PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setObject(1, idReceta);
            ps.setObject(2, idEmpresa);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lineas.add(new Linea(
                            rs.getObject("id_producto", UUID.class),
                            rs.getString("nombre"),
                            rs.getInt("cantidad"),
                            rs.getInt("stock_actual"),
                            rs.getObject("fecha_caducidad", LocalDate.class)));
                }
            }
        }
        return lineas;
    }

    private void descontarStock(Connection cn, UUID idProducto, UUID idEmpresa, int cantidad) throws SQLException {
        String sql = """
                UPDATE producto
                SET stock_actual = stock_actual - ?
                WHERE id_producto = ?
                  AND id_empresa = ?
                  AND stock_actual >= ?
                """;
        try (PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setInt(1, cantidad);
            ps.setObject(2, idProducto);
            ps.setObject(3, idEmpresa);
            ps.setInt(4, cantidad);
            if (ps.executeUpdate() != 1) {
                throw new IllegalArgumentException("Stock insuficiente para despachar la receta");
            }
        }
    }

    private void registrarMovimiento(Connection cn, UUID idEmpresa, UUID idProducto, int cantidad) throws SQLException {
        String sql = """
                INSERT INTO movimiento_inventario (id_empresa, id_producto, id_factura, tipo, cantidad, fecha)
                VALUES (?, ?, NULL, 'DESPACHO', ?, CURRENT_TIMESTAMP)
                """;
        try (PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setObject(1, idEmpresa);
            ps.setObject(2, idProducto);
            ps.setInt(3, cantidad);
            if (ps.executeUpdate() != 1) {
                throw new SQLException("No se pudo registrar el movimiento de inventario");
            }
        }
    }

    private void marcarDespachada(Connection cn, UUID idReceta, UUID idEmpresa, UUID idUsuario) throws SQLException {
        String sql = """
                UPDATE receta
                SET estado = 'Despachada',
                    fecha_despacho = CURRENT_TIMESTAMP,
                    id_usuario_despacho = ?
                WHERE id_receta = ? AND id_empresa = ?
                """;
        try (PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setObject(1, idUsuario);
            ps.setObject(2, idReceta);
            ps.setObject(3, idEmpresa);
            ps.executeUpdate();
        }
    }
}
