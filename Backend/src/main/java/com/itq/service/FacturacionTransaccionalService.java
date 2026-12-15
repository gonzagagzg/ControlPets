package com.itq.service;

import com.itq.config.ConexionBD;
import com.itq.dto.FacturaEmitirRequest;
import com.itq.model.Factura;
import com.itq.model.FacturaDetalle;

import java.math.BigDecimal;
import java.sql.*;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class FacturacionTransaccionalService {

    public Factura emitir(
            FacturaEmitirRequest request,
            UUID idEmpresa,
            UUID idUsuario,
            boolean superUsuario
    ) throws SQLException {

        // =====================================================
        // VALIDACIONES INICIALES
        // =====================================================

        if (superUsuario) {
            throw new IllegalArgumentException(
                    "El SuperUsuario no puede emitir una factura global. Debe operar dentro de una veterinaria."
            );
        }

        if (idEmpresa == null) {
            throw new SecurityException(
                    "El usuario no tiene una empresa asignada"
            );
        }

        if (idUsuario == null) {
            throw new SecurityException(
                    "No se pudo identificar al usuario autenticado"
            );
        }

        if (request == null) {
            throw new IllegalArgumentException(
                    "Los datos de la factura son obligatorios"
            );
        }

        if (request.getIdCliente() == null) {
            throw new IllegalArgumentException(
                    "El cliente es obligatorio"
            );
        }

        if (request.getDetalles() == null ||
                request.getDetalles().isEmpty()) {

            throw new IllegalArgumentException(
                    "La factura debe contener al menos un producto"
            );
        }

        // =====================================================
        // UNA SOLA CONEXIÓN PARA TODA LA OPERACIÓN
        // =====================================================

        try (Connection cn =
                     ConexionBD.obtenerConexion()) {

            cn.setAutoCommit(false);

            try {

                // ---------------------------------------------
                // 1. Validar cliente
                // ---------------------------------------------

                validarCliente(
                        cn,
                        request.getIdCliente(),
                        idEmpresa
                );

                // ---------------------------------------------
                // 2. Validar usuario emisor
                // ---------------------------------------------

                validarUsuario(
                        cn,
                        idUsuario,
                        idEmpresa
                );

                // ---------------------------------------------
                // 2b. Receta despachada (opcional): unidades que
                //     ya salieron del inventario con el despacho.
                // ---------------------------------------------

                Map<UUID, Integer> yaEntregado =
                        request.getIdReceta() == null
                                ? Map.of()
                                : cargarRecetaDespachada(
                                        cn,
                                        request.getIdReceta(),
                                        idEmpresa,
                                        request.getIdCliente()
                                );

                List<Integer> unidadesADescontar =
                        calcularUnidadesADescontar(
                                request.getDetalles(),
                                yaEntregado
                        );

                // ---------------------------------------------
                // 3. Preparar productos y calcular total
                // ---------------------------------------------

                BigDecimal total =
                        BigDecimal.ZERO;

                for (int i = 0; i < request.getDetalles().size(); i++) {

                    FacturaDetalle detalle =
                            request.getDetalles().get(i);

                    prepararDetalle(
                            cn,
                            detalle,
                            idEmpresa,
                            unidadesADescontar.get(i)
                    );

                    total = total.add(
                            detalle.getSubtotal()
                    );
                }

                // ---------------------------------------------
                // 4. Crear cabecera de factura
                // ---------------------------------------------

                UUID idFactura =
                        insertarFactura(
                                cn,
                                idEmpresa,
                                request.getIdCliente(),
                                idUsuario,
                                total,
                                request.getIdReceta()
                        );

                // ---------------------------------------------
                // 5. Detalles + stock + movimiento
                // ---------------------------------------------

                for (int i = 0; i < request.getDetalles().size(); i++) {

                    FacturaDetalle detalle =
                            request.getDetalles().get(i);

                    detalle.setIdFactura(
                            idFactura
                    );

                    insertarDetalle(
                            cn,
                            detalle
                    );

                    // Lo ya entregado por farmacia se cobra pero
                    // no vuelve a salir del inventario.
                    int aDescontar =
                            unidadesADescontar.get(i);

                    if (aDescontar > 0) {

                        descontarStock(
                                cn,
                                detalle.getIdProducto(),
                                idEmpresa,
                                aDescontar
                        );

                        insertarMovimiento(
                                cn,
                                idEmpresa,
                                detalle.getIdProducto(),
                                idFactura,
                                aDescontar
                        );
                    }
                }

                // =============================================
                // TODO SALIÓ BIEN
                // =============================================

                cn.commit();

                Factura factura =
                        new Factura();

                factura.setIdFactura(idFactura);
                factura.setIdEmpresa(idEmpresa);
                factura.setIdCliente(
                        request.getIdCliente()
                );
                factura.setIdUsuario(idUsuario);
                factura.setTotal(total);
                factura.setIdReceta(
                        request.getIdReceta()
                );
                factura.setEstado("EMITIDA");
                factura.setFecha(
                        OffsetDateTime.now()
                );

                return factura;

            } catch (Exception e) {

                // =============================================
                // ALGO FALLÓ → DESHACEMOS TODO
                // =============================================

                try {
                    cn.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(
                            rollbackError
                    );
                }

                if (e instanceof IllegalArgumentException) {
                    throw (IllegalArgumentException) e;
                }

                if (e instanceof SecurityException) {
                    throw (SecurityException) e;
                }

                if (e instanceof SQLException) {
                    throw (SQLException) e;
                }

                throw new SQLException(
                        "No se pudo emitir la factura",
                        e
                );

            } finally {

                try {
                    cn.setAutoCommit(true);
                } catch (SQLException ignored) {
                }
            }
        }
    }

    // =========================================================
    // VALIDAR CLIENTE
    // =========================================================

    private void validarCliente(
            Connection cn,
            UUID idCliente,
            UUID idEmpresa
    ) throws SQLException {

        String sql = """
                SELECT 1
                FROM cliente
                WHERE id_cliente = ?
                  AND id_empresa = ?
                """;

        try (PreparedStatement ps =
                     cn.prepareStatement(sql)) {

            ps.setObject(1, idCliente);
            ps.setObject(2, idEmpresa);

            try (ResultSet rs =
                         ps.executeQuery()) {

                if (!rs.next()) {
                    throw new IllegalArgumentException(
                            "El cliente no pertenece a la empresa autenticada"
                    );
                }
            }
        }
    }

    // =========================================================
    // VALIDAR USUARIO EMISOR
    // =========================================================

    private void validarUsuario(
            Connection cn,
            UUID idUsuario,
            UUID idEmpresa
    ) throws SQLException {

        String sql = """
                SELECT 1
                FROM usuario
                WHERE id_usuario = ?
                  AND id_empresa = ?
                  AND activo = TRUE
                """;

        try (PreparedStatement ps =
                     cn.prepareStatement(sql)) {

            ps.setObject(1, idUsuario);
            ps.setObject(2, idEmpresa);

            try (ResultSet rs =
                         ps.executeQuery()) {

                if (!rs.next()) {
                    throw new SecurityException(
                            "El usuario emisor no pertenece a la empresa autenticada"
                    );
                }
            }
        }
    }

    // =========================================================
    // PREPARAR DETALLE
    // =========================================================

    private void prepararDetalle(
            Connection cn,
            FacturaDetalle detalle,
            UUID idEmpresa,
            int unidadesADescontar
    ) throws SQLException {

        if (detalle == null) {
            throw new IllegalArgumentException(
                    "Existe una línea de factura inválida"
            );
        }

        if (detalle.getIdProducto() == null) {
            throw new IllegalArgumentException(
                    "El producto es obligatorio"
            );
        }

        if (detalle.getCantidad() == null ||
                detalle.getCantidad() <= 0) {

            throw new IllegalArgumentException(
                    "La cantidad debe ser mayor que cero"
            );
        }

        /*
         * FOR UPDATE bloquea la fila durante la transacción,
         * evitando que dos ventas consuman simultáneamente
         * el mismo stock.
         */
        String sql = """
                SELECT precio_unitario,
                       id_iva,
                       stock_actual
                FROM producto
                WHERE id_producto = ?
                  AND id_empresa = ?
                FOR UPDATE
                """;

        try (PreparedStatement ps =
                     cn.prepareStatement(sql)) {

            ps.setObject(
                    1,
                    detalle.getIdProducto()
            );

            ps.setObject(
                    2,
                    idEmpresa
            );

            try (ResultSet rs =
                         ps.executeQuery()) {

                if (!rs.next()) {
                    throw new IllegalArgumentException(
                            "El producto no pertenece a la empresa autenticada"
                    );
                }

                int stockActual =
                        rs.getInt(
                                "stock_actual"
                        );

                if (stockActual <
                        unidadesADescontar) {

                    throw new IllegalArgumentException(
                            "Stock insuficiente para el producto "
                                    + detalle.getIdProducto()
                    );
                }

                BigDecimal precio =
                        rs.getBigDecimal(
                                "precio_unitario"
                        );

                int idIva =
                        rs.getInt(
                                "id_iva"
                        );

                /*
                 * No confiamos en precios,
                 * IVA o subtotal enviados por frontend.
                 */
                detalle.setPrecioUnitario(
                        precio
                );

                detalle.setIdIva(
                        idIva
                );

                detalle.setSubtotal(
                        precio.multiply(
                                BigDecimal.valueOf(
                                        detalle.getCantidad()
                                )
                        )
                );
            }
        }
    }

    // =========================================================
    // INSERTAR CABECERA
    // =========================================================

    private UUID insertarFactura(
            Connection cn,
            UUID idEmpresa,
            UUID idCliente,
            UUID idUsuario,
            BigDecimal total,
            UUID idReceta
    ) throws SQLException {

        String sql = """
                INSERT INTO factura
                (
                    id_empresa,
                    id_cliente,
                    id_usuario,
                    total,
                    estado,
                    fecha,
                    id_receta
                )
                VALUES (?, ?, ?, ?, 'EMITIDA', CURRENT_TIMESTAMP, ?)
                RETURNING id_factura
                """;

        try (PreparedStatement ps =
                     cn.prepareStatement(sql)) {

            ps.setObject(1, idEmpresa);
            ps.setObject(2, idCliente);
            ps.setObject(3, idUsuario);
            ps.setBigDecimal(4, total);
            ps.setObject(5, idReceta, Types.OTHER);

            try (ResultSet rs =
                         ps.executeQuery()) {

                if (!rs.next()) {
                    throw new SQLException(
                            "No se pudo generar la factura"
                    );
                }

                return rs.getObject(
                        "id_factura",
                        UUID.class
                );
            }
        }
    }

    // =========================================================
    // INSERTAR DETALLE
    // =========================================================

    private void insertarDetalle(
            Connection cn,
            FacturaDetalle detalle
    ) throws SQLException {

        String sql = """
                INSERT INTO factura_detalle
                (
                    id_factura,
                    id_producto,
                    id_iva,
                    cantidad,
                    precio_unitario,
                    subtotal
                )
                VALUES (?, ?, ?, ?, ?, ?)
                RETURNING id_detalle
                """;

        try (PreparedStatement ps =
                     cn.prepareStatement(sql)) {

            ps.setObject(
                    1,
                    detalle.getIdFactura()
            );

            ps.setObject(
                    2,
                    detalle.getIdProducto()
            );

            ps.setInt(
                    3,
                    detalle.getIdIva()
            );

            ps.setInt(
                    4,
                    detalle.getCantidad()
            );

            ps.setBigDecimal(
                    5,
                    detalle.getPrecioUnitario()
            );

            ps.setBigDecimal(
                    6,
                    detalle.getSubtotal()
            );

            try (ResultSet rs =
                         ps.executeQuery()) {

                if (!rs.next()) {
                    throw new SQLException(
                            "No se pudo guardar el detalle de factura"
                    );
                }

                detalle.setIdDetalle(
                        rs.getObject(
                                "id_detalle",
                                UUID.class
                        )
                );
            }
        }
    }

    // =========================================================
    // DESCONTAR STOCK
    // =========================================================

    private void descontarStock(
            Connection cn,
            UUID idProducto,
            UUID idEmpresa,
            int cantidad
    ) throws SQLException {

        String sql = """
                UPDATE producto
                SET stock_actual =
                    stock_actual - ?
                WHERE id_producto = ?
                  AND id_empresa = ?
                  AND stock_actual >= ?
                """;

        try (PreparedStatement ps =
                     cn.prepareStatement(sql)) {

            ps.setInt(1, cantidad);
            ps.setObject(2, idProducto);
            ps.setObject(3, idEmpresa);
            ps.setInt(4, cantidad);

            int filas =
                    ps.executeUpdate();

            if (filas != 1) {
                throw new SQLException(
                        "No fue posible descontar el stock del producto "
                                + idProducto
                );
            }
        }
    }

    // =========================================================
    // MOVIMIENTO DE INVENTARIO
    // =========================================================

    private void insertarMovimiento(
            Connection cn,
            UUID idEmpresa,
            UUID idProducto,
            UUID idFactura,
            int cantidad
    ) throws SQLException {

        String sql = """
                INSERT INTO movimiento_inventario
                (
                    id_empresa,
                    id_producto,
                    id_factura,
                    tipo,
                    cantidad,
                    fecha
                )
                VALUES (?, ?, ?, 'VENTA', ?, CURRENT_TIMESTAMP)
                """;

        try (PreparedStatement ps =
                     cn.prepareStatement(sql)) {

            ps.setObject(1, idEmpresa);
            ps.setObject(2, idProducto);
            ps.setObject(3, idFactura);
            ps.setInt(4, cantidad);

            if (ps.executeUpdate() != 1) {
                throw new SQLException(
                        "No se pudo registrar el movimiento de inventario"
                );
            }
        }
    }

    // =========================================================
    // RECETA DESPACHADA
    // =========================================================

    /**
     * Valida la receta que se está cobrando y devuelve las unidades que
     * farmacia ya entregó por producto.
     * - Debe ser de esta veterinaria y estar "Despachada".
     * - Debe ser de una mascota del cliente que se factura.
     * - No puede estar ya cobrada en otra factura vigente.
     */
    private Map<UUID, Integer> cargarRecetaDespachada(
            Connection cn,
            UUID idReceta,
            UUID idEmpresa,
            UUID idCliente
    ) throws SQLException {

        String sql = """
                SELECT r.estado, m.id_cliente
                FROM receta r
                JOIN historial_clinico h ON h.id_historial = r.id_historial
                JOIN cita c              ON c.id_cita = h.id_cita
                JOIN mascota m           ON m.id_mascota = c.id_mascota
                WHERE r.id_receta = ?
                  AND r.id_empresa = ?
                FOR UPDATE OF r
                """;

        try (PreparedStatement ps = cn.prepareStatement(sql)) {
            ps.setObject(1, idReceta);
            ps.setObject(2, idEmpresa);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException(
                            "La receta no existe en esta veterinaria");
                }
                if (!"Despachada".equalsIgnoreCase(rs.getString("estado"))) {
                    throw new IllegalArgumentException(
                            "La receta aún no se despacha en farmacia");
                }
                if (!idCliente.equals(rs.getObject("id_cliente", UUID.class))) {
                    throw new IllegalArgumentException(
                            "La receta pertenece a una mascota de otro cliente");
                }
            }
        }

        String sqlFacturada = """
                SELECT 1 FROM factura
                WHERE id_receta = ?
                  AND LOWER(estado) <> 'anulada'
                LIMIT 1
                """;

        try (PreparedStatement ps = cn.prepareStatement(sqlFacturada)) {
            ps.setObject(1, idReceta);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    throw new IllegalArgumentException(
                            "Esta receta ya fue facturada");
                }
            }
        }

        String sqlLineas = """
                SELECT id_producto, SUM(cantidad) AS cantidad
                FROM receta_detalle
                WHERE id_receta = ?
                GROUP BY id_producto
                """;

        Map<UUID, Integer> entregado = new HashMap<>();

        try (PreparedStatement ps = cn.prepareStatement(sqlLineas)) {
            ps.setObject(1, idReceta);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    entregado.put(
                            rs.getObject("id_producto", UUID.class),
                            rs.getInt("cantidad"));
                }
            }
        }

        return entregado;
    }

    /**
     * Para cada línea de la factura, cuántas unidades hay que descontar
     * del inventario: las que exceden lo que farmacia ya entregó.
     * Ej.: se entregaron 3 Amoxicilinas y se facturan 5 -> descontar 2.
     * Productos que no estaban en la receta se descuentan completos.
     */
    static List<Integer> calcularUnidadesADescontar(
            List<FacturaDetalle> detalles,
            Map<UUID, Integer> yaEntregado
    ) {

        Map<UUID, Integer> pendiente = new HashMap<>(yaEntregado);
        List<Integer> resultado = new ArrayList<>();

        for (FacturaDetalle d : detalles) {

            int cantidad =
                    d == null || d.getCantidad() == null ? 0 : d.getCantidad();

            int cubierto = 0;

            if (d != null && d.getIdProducto() != null) {
                int disponible = pendiente.getOrDefault(d.getIdProducto(), 0);
                cubierto = Math.min(Math.max(cantidad, 0), disponible);
                pendiente.put(d.getIdProducto(), disponible - cubierto);
            }

            resultado.add(Math.max(cantidad - cubierto, 0));
        }

        return resultado;
    }
}