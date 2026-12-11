package com.storepro.dao;

import com.storepro.model.DetalleVenta;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

public class CompraDAO {

    private final ProveedorProductoDAO proveedorProductoDAO = new ProveedorProductoDAO();

    /**
     * Registra una compra a proveedor en una única transacción ACID:
     * cabecera, detalle, ingreso de stock vía {@code sp_agregar_stock} y
     * actualización del precio referencial en {@code proveedor_producto}.
     * Las claves foráneas permanecen activas en todo momento.
     *
     * @return ID de la compra generada
     */
    public int registrarCompra(int idUsuario, int idProveedor, double total, List<DetalleVenta> carritoCompra)
            throws SQLException {
        String sqlCompra = "INSERT INTO compras (id_proveedor, id_usuario, total) VALUES (?, ?, ?)";
        String sqlDetalle = "INSERT INTO detalle_compras (id_compra, id_producto, cantidad, precio_compra, subtotal) "
                + "VALUES (?, ?, ?, ?, ?)";
        String sqlSpStock = "{CALL sp_agregar_stock(?, ?)}";

        try (Connection con = Conexion.conectar()) {
            con.setAutoCommit(false);
            try {
                int idCompra;
                try (PreparedStatement ps = con.prepareStatement(sqlCompra, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setInt(1, idProveedor);
                    ps.setInt(2, idUsuario);
                    ps.setDouble(3, total);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        if (!rs.next()) {
                            throw new SQLException("No se obtuvo el ID generado de la compra.");
                        }
                        idCompra = rs.getInt(1);
                    }
                }

                try (PreparedStatement psDetalle = con.prepareStatement(sqlDetalle);
                     CallableStatement csStock = con.prepareCall(sqlSpStock)) {
                    for (DetalleVenta item : carritoCompra) {
                        psDetalle.setInt(1, idCompra);
                        psDetalle.setInt(2, item.getIdProducto());
                        psDetalle.setInt(3, item.getCantidad());
                        psDetalle.setDouble(4, item.getPrecioUnitario());
                        psDetalle.setDouble(5, item.getSubtotal());
                        psDetalle.executeUpdate();

                        csStock.setInt(1, item.getIdProducto());
                        csStock.setInt(2, item.getCantidad());
                        csStock.execute();

                        proveedorProductoDAO.registrarOActualizar(con, idProveedor,
                                item.getIdProducto(), item.getPrecioUnitario());
                    }
                }

                con.commit();
                return idCompra;
            } catch (SQLException | RuntimeException e) {
                Consultas.revertir(con, e);
                throw e;
            } finally {
                Consultas.restaurarAutoCommit(con);
            }
        }
    }
}
