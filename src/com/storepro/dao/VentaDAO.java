package com.storepro.dao;

import com.storepro.model.DetalleVenta;
import com.storepro.model.Venta;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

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
        String sqlDetalle = "INSERT INTO detalle_ventas (id_venta, id_producto, cantidad, precio_unitario, subtotal) "
                + "VALUES (?, ?, ?, ?, ?)";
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
                        psDetalle.setInt(2, item.getIdProducto());
                        psDetalle.setInt(3, item.getCantidad());
                        psDetalle.setDouble(4, item.getPrecioUnitario());
                        psDetalle.setDouble(5, item.getSubtotal());
                        psDetalle.executeUpdate();
                    }
                }

                con.commit();
                return idVenta;
            } catch (SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    /** Historial de ventas con nombre de cajero y cliente. */
    public List<Venta> listarVentas() throws SQLException {
        List<Venta> lista = new ArrayList<>();
        String sql = "SELECT v.id_venta, v.id_usuario, u.nombre_completo AS cajero, "
                + "c.nombre_completo AS cliente, DATE_FORMAT(v.fecha, '%d/%m/%Y %H:%i') AS fecha, v.total "
                + "FROM ventas v "
                + "LEFT JOIN usuarios u ON u.id_usuario = v.id_usuario "
                + "LEFT JOIN clientes c ON c.id_cliente = v.id_cliente "
                + "ORDER BY v.fecha DESC, v.id_venta DESC";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Venta v = new Venta();
                v.setIdVenta(rs.getInt("id_venta"));
                v.setIdUsuario(rs.getInt("id_usuario"));
                v.setCajero(rs.getString("cajero"));
                v.setCliente(rs.getString("cliente"));
                v.setFecha(rs.getString("fecha"));
                v.setTotal(rs.getDouble("total"));
                lista.add(v);
            }
        }
        return lista;
    }

    /** Métricas del día: [cantidad de ventas, monto total]. */
    public double[] resumenHoy() throws SQLException {
        String sql = "SELECT COUNT(*), COALESCE(SUM(total), 0) FROM ventas WHERE DATE(fecha) = CURDATE()";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return new double[]{rs.getInt(1), rs.getDouble(2)};
        }
    }

    /**
     * Anula una venta: devuelve el stock de cada producto, borra el detalle y la
     * cabecera, todo en una única transacción.
     *
     * @return {@code true} si la venta existía y fue anulada
     */
    public boolean anularVenta(int idVenta) throws SQLException {
        String sqlRestituir = "UPDATE productos p JOIN detalle_ventas d ON d.id_producto = p.id_producto "
                + "SET p.stock = p.stock + d.cantidad WHERE d.id_venta = ?";
        String sqlDetalle = "DELETE FROM detalle_ventas WHERE id_venta = ?";
        String sqlVenta = "DELETE FROM ventas WHERE id_venta = ?";

        try (Connection con = Conexion.conectar()) {
            con.setAutoCommit(false);
            try {
                ejecutar(con, sqlRestituir, idVenta);
                ejecutar(con, sqlDetalle, idVenta);
                int filas = ejecutar(con, sqlVenta, idVenta);
                if (filas == 0) {
                    con.rollback();
                    return false;
                }
                con.commit();
                return true;
            } catch (SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    private int ejecutar(Connection con, String sql, int id) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate();
        }
    }
}
