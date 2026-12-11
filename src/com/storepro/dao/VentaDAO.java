package com.storepro.dao;

import com.storepro.model.DetalleVenta;
import com.storepro.model.EstadoVenta;
import com.storepro.model.Venta;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class VentaDAO {

    /**
     * Registra la venta (cabecera + detalle) y descuenta stock en una única transacción.
     * El descuento usa {@code WHERE stock >= ?}: si otra caja vendió el stock
     * entretanto, se hace rollback completo y se lanza {@link StockInsuficienteException}.
     *
     * @return ID de la venta generada
     */
    public int registrarVenta(int idUsuario, int idCliente, double total, List<DetalleVenta> carrito)
            throws SQLException {
        String sqlVenta = "INSERT INTO ventas (id_usuario, id_cliente, total) VALUES (?, ?, ?)";
        // El costo se copia del producto en el mismo instante: la ganancia histórica no cambia
        // si después se edita el precio de compra.
        String sqlDetalle = "INSERT INTO detalle_ventas "
                + "(id_venta, id_producto, cantidad, precio_unitario, subtotal, costo_unitario) "
                + "SELECT ?, id_producto, ?, ?, ?, precio_compra FROM productos WHERE id_producto = ?";
        String sqlStock = "UPDATE productos SET stock = stock - ? WHERE id_producto = ? AND stock >= ?";

        try (Connection con = Conexion.conectar()) {
            con.setAutoCommit(false);
            try {
                int idVenta;
                try (PreparedStatement ps = con.prepareStatement(sqlVenta, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, idUsuario);
                    ps.setInt(2, idCliente);
                    ps.setDouble(3, total);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        if (!rs.next()) {
                            throw new SQLException("No se obtuvo el ID generado de la venta.");
                        }
                        idVenta = rs.getInt(1);
                    }
                }

                try (PreparedStatement psDetalle = con.prepareStatement(sqlDetalle);
                     PreparedStatement psStock = con.prepareStatement(sqlStock)) {
                    for (DetalleVenta item : carrito) {
                        psStock.setInt(1, item.getCantidad());
                        psStock.setInt(2, item.getIdProducto());
                        psStock.setInt(3, item.getCantidad());
                        if (psStock.executeUpdate() == 0) {
                            throw new StockInsuficienteException(item.getIdProducto(), item.getNombreProducto());
                        }

                        psDetalle.setInt(1, idVenta);
                        psDetalle.setInt(2, item.getCantidad());
                        psDetalle.setDouble(3, item.getPrecioUnitario());
                        psDetalle.setDouble(4, item.getSubtotal());
                        psDetalle.setInt(5, item.getIdProducto());
                        if (psDetalle.executeUpdate() != 1) {
                            throw new SQLException("No se pudo registrar el detalle de «"
                                    + item.getNombreProducto() + "».");
                        }
                    }
                }

                con.commit();
                return idVenta;
            } catch (SQLException | RuntimeException e) {
                Consultas.revertir(con, e);
                throw e;
            } finally {
                Consultas.restaurarAutoCommit(con);
            }
        }
    }

    private static final String SELECT_VENTA = "SELECT v.id_venta, v.id_usuario, u.nombre_completo AS cajero, "
            + "c.nombre_completo AS cliente, c.documento, DATE_FORMAT(v.fecha, '%d/%m/%Y %H:%i') AS fecha, "
            + "v.total, v.estado, DATE_FORMAT(v.anulada_en, '%d/%m/%Y %H:%i') AS anulada_en, "
            + "ua.nombre_completo AS anulada_por, "
            + "(SELECT COALESCE(SUM(d.cantidad), 0) FROM detalle_ventas d WHERE d.id_venta = v.id_venta) AS productos "
            + "FROM ventas v "
            + "LEFT JOIN usuarios u ON u.id_usuario = v.id_usuario "
            + "LEFT JOIN usuarios ua ON ua.id_usuario = v.id_usuario_anula "
            + "LEFT JOIN clientes c ON c.id_cliente = v.id_cliente ";

    /**
     * Historial filtrado (todos los filtros se combinan con Y). El texto busca en el
     * nombre y el documento del cliente y, si es numérico, también en el N° de venta.
     *
     * @param estado {@code null} para todas
     * @param limite máximo de filas (las más recientes primero)
     */
    public List<Venta> buscarVentas(LocalDateTime desde, LocalDateTime hasta, String texto, EstadoVenta estado,
                                    int limite) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_VENTA).append("WHERE v.fecha >= ? AND v.fecha < ? ");
        List<Object> parametros = new ArrayList<>(List.of(desde, hasta));
        if (estado != null) {
            sql.append("AND v.estado = ? ");
            parametros.add(estado.getValor());
        }
        if (texto != null && !texto.isBlank()) {
            String patron = "%" + escaparLike(texto.trim()) + "%";
            sql.append("AND (c.nombre_completo LIKE ? OR c.documento LIKE ?");
            parametros.add(patron);
            parametros.add(patron);
            if (texto.trim().matches("\\d{1,9}")) {
                sql.append(" OR v.id_venta = ?");
                parametros.add(Integer.parseInt(texto.trim()));
            }
            sql.append(") ");
        }
        sql.append("ORDER BY v.fecha DESC, v.id_venta DESC LIMIT ?");
        parametros.add(limite);

        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql.toString())) {
            for (int i = 0; i < parametros.size(); i++) {
                ps.setObject(i + 1, parametros.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                return leerVentas(rs);
            }
        }
    }

    /** Las ventas más recientes (activas y anuladas), para el panel principal. */
    public List<Venta> ultimasVentas(int limite) throws SQLException {
        String sql = SELECT_VENTA + "ORDER BY v.fecha DESC, v.id_venta DESC LIMIT ?";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, limite);
            try (ResultSet rs = ps.executeQuery()) {
                return leerVentas(rs);
            }
        }
    }

    public Optional<Venta> buscarPorId(int idVenta) throws SQLException {
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(SELECT_VENTA + "WHERE v.id_venta = ?")) {
            ps.setInt(1, idVenta);
            try (ResultSet rs = ps.executeQuery()) {
                List<Venta> ventas = leerVentas(rs);
                return ventas.isEmpty() ? Optional.empty() : Optional.of(ventas.get(0));
            }
        }
    }

    /** Productos de una venta con cantidad, precio unitario y subtotal tal como se cobraron. */
    public List<DetalleVenta> listarDetalle(int idVenta) throws SQLException {
        String sql = "SELECT d.id_detalle_venta, d.id_producto, p.nombre, d.cantidad, d.precio_unitario "
                + "FROM detalle_ventas d JOIN productos p ON p.id_producto = d.id_producto "
                + "WHERE d.id_venta = ? ORDER BY d.id_detalle_venta";
        List<DetalleVenta> lista = new ArrayList<>();
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, idVenta);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    DetalleVenta d = new DetalleVenta(rs.getInt("id_producto"), rs.getString("nombre"),
                            rs.getInt("cantidad"), rs.getDouble("precio_unitario"));
                    d.setIdDetalleVenta(rs.getInt("id_detalle_venta"));
                    d.setIdVenta(idVenta);
                    lista.add(d);
                }
            }
        }
        return lista;
    }

    /** Ventas activas de un día: [cantidad, monto total]. */
    public double[] resumenDia(LocalDate dia) throws SQLException {
        String sql = "SELECT COUNT(*), COALESCE(SUM(total), 0) FROM ventas "
                + "WHERE estado = 'Activa' AND fecha >= ? AND fecha < ?";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, dia.atStartOfDay());
            ps.setObject(2, dia.plusDays(1).atStartOfDay());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new double[]{rs.getInt(1), rs.getDouble(2)};
            }
        }
    }

    /**
     * Anula una venta activa y devuelve el stock de sus productos en una única transacción.
     * La venta no se borra: pasa a estado 'Anulada' con fecha y usuario. El UPDATE con
     * {@code estado = 'Activa'} bloquea la fila, así que dos anulaciones simultáneas de la
     * misma venta no pueden devolver el stock dos veces.
     *
     * @return {@code true} si la venta estaba activa y quedó anulada
     */
    public boolean anularVenta(int idVenta, int idUsuarioAnula) throws SQLException {
        String sqlVenta = "UPDATE ventas SET estado = 'Anulada', anulada_en = NOW(), id_usuario_anula = ? "
                + "WHERE id_venta = ? AND estado = 'Activa'";
        String sqlRestituir = "UPDATE productos p "
                + "JOIN (SELECT id_producto, SUM(cantidad) AS cantidad FROM detalle_ventas "
                + "      WHERE id_venta = ? GROUP BY id_producto) d ON d.id_producto = p.id_producto "
                + "SET p.stock = p.stock + d.cantidad";

        try (Connection con = Conexion.conectar()) {
            con.setAutoCommit(false);
            try {
                int filas;
                try (PreparedStatement ps = con.prepareStatement(sqlVenta)) {
                    ps.setInt(1, idUsuarioAnula);
                    ps.setInt(2, idVenta);
                    filas = ps.executeUpdate();
                }
                if (filas == 0) {
                    con.rollback();
                    return false;
                }
                try (PreparedStatement ps = con.prepareStatement(sqlRestituir)) {
                    ps.setInt(1, idVenta);
                    ps.executeUpdate();
                }
                con.commit();
                return true;
            } catch (SQLException | RuntimeException e) {
                Consultas.revertir(con, e);
                throw e;
            } finally {
                Consultas.restaurarAutoCommit(con);
            }
        }
    }

    private static List<Venta> leerVentas(ResultSet rs) throws SQLException {
        List<Venta> lista = new ArrayList<>();
        while (rs.next()) {
            Venta v = new Venta();
            v.setIdVenta(rs.getInt("id_venta"));
            v.setIdUsuario(rs.getInt("id_usuario"));
            v.setCajero(rs.getString("cajero"));
            v.setCliente(rs.getString("cliente"));
            v.setDocumentoCliente(rs.getString("documento"));
            v.setFecha(rs.getString("fecha"));
            v.setTotal(rs.getDouble("total"));
            v.setEstado(EstadoVenta.desde(rs.getString("estado")));
            v.setAnuladaEn(rs.getString("anulada_en"));
            v.setAnuladaPor(rs.getString("anulada_por"));
            v.setProductos(rs.getInt("productos"));
            lista.add(v);
        }
        return lista;
    }

    /** Escapa los comodines de LIKE para que "%" o "_" escritos por el usuario se busquen literalmente. */
    private static String escaparLike(String texto) {
        return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
