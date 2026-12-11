package com.storepro.dao;

import com.storepro.model.ProveedorProducto;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Consultas sobre la tabla intermedia proveedor_producto. */
public class ProveedorProductoDAO {

    private static final String SELECT_BASE =
            "SELECT pp.id_proveedor, pv.razon_social, pp.id_producto, p.nombre, pp.precio_referencial "
                    + "FROM proveedor_producto pp "
                    + "JOIN proveedores pv ON pv.id_proveedor = pp.id_proveedor "
                    + "JOIN productos p ON p.id_producto = pp.id_producto ";

    /** Proveedores que venden un producto, del más barato al más caro. */
    public List<ProveedorProducto> listarPorProducto(int idProducto) throws SQLException {
        return consultar(SELECT_BASE + "WHERE pp.id_producto = ? ORDER BY pp.precio_referencial, pv.razon_social",
                idProducto);
    }

    /** Productos que ofrece un proveedor. */
    public List<ProveedorProducto> listarPorProveedor(int idProveedor) throws SQLException {
        return consultar(SELECT_BASE + "WHERE pp.id_proveedor = ? ORDER BY p.nombre", idProveedor);
    }

    /** Asigna un producto al catálogo del proveedor o actualiza su precio referencial. */
    public void guardar(int idProveedor, int idProducto, double precio) throws SQLException {
        try (Connection con = Conexion.conectar()) {
            registrarOActualizar(con, idProveedor, idProducto, precio);
        }
    }

    /** Quita un producto del catálogo del proveedor (no afecta compras ya registradas). */
    public boolean eliminar(int idProveedor, int idProducto) throws SQLException {
        return Consultas.actualizar("DELETE FROM proveedor_producto WHERE id_proveedor = ? AND id_producto = ?",
                idProveedor, idProducto) > 0;
    }

    /**
     * Inserta o actualiza el precio referencial usando la conexión recibida (puede ser
     * la de una transacción en curso: no la cierra ni hace commit).
     */
    void registrarOActualizar(Connection con, int idProveedor, int idProducto, double precio) throws SQLException {
        String sql = "INSERT INTO proveedor_producto (id_proveedor, id_producto, precio_referencial) "
                + "VALUES (?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE precio_referencial = VALUES(precio_referencial)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, idProveedor);
            ps.setInt(2, idProducto);
            ps.setDouble(3, precio);
            ps.executeUpdate();
        }
    }

    private List<ProveedorProducto> consultar(String sql, int parametro) throws SQLException {
        List<ProveedorProducto> lista = new ArrayList<>();
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, parametro);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(new ProveedorProducto(rs.getInt(1), rs.getString(2), rs.getInt(3),
                            rs.getString(4), rs.getDouble(5)));
                }
            }
        }
        return lista;
    }
}
