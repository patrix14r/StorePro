package com.storepro.dao;

import com.storepro.model.Producto;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ProductoDAO {

    private static final String SELECT_BASE =
            "SELECT p.id_producto, p.codigo_barras, p.nombre, p.precio_compra, p.precio_venta, "
                    + "p.stock, p.id_categoria, c.nombre AS categoria "
                    + "FROM productos p LEFT JOIN categorias c ON c.id_categoria = p.id_categoria ";

    public List<Producto> listarTodos() throws SQLException {
        return consultar(SELECT_BASE + "ORDER BY p.id_producto", null);
    }

    public List<Producto> listarStockBajo(int umbral) throws SQLException {
        return consultar(SELECT_BASE + "WHERE p.stock <= ? ORDER BY p.stock, p.nombre", umbral);
    }

    public Optional<Producto> buscarPorId(int idProducto) throws SQLException {
        List<Producto> r = consultar(SELECT_BASE + "WHERE p.id_producto = ?", idProducto);
        return r.isEmpty() ? Optional.empty() : Optional.of(r.get(0));
    }

    /** Actualiza nombre, precio de venta y stock mediante sp_actualizar_producto. */
    public boolean editarProducto(Producto p) throws SQLException {
        String sql = "{CALL sp_actualizar_producto(?, ?, ?, ?)}";
        try (Connection con = Conexion.conectar();
             CallableStatement cs = con.prepareCall(sql)) {
            cs.setInt(1, p.getIdProducto());
            cs.setString(2, p.getNombre());
            cs.setDouble(3, p.getPrecioVenta());
            cs.setInt(4, p.getStock());
            cs.execute();
            return true;
        }
    }

    /** Métricas: [total productos, productos con stock bajo, valor de inventario a costo]. */
    public double[] resumenInventario(int umbral) throws SQLException {
        String sql = "SELECT COUNT(*), COALESCE(SUM(stock <= ?), 0), "
                + "COALESCE(SUM(stock * precio_compra), 0) FROM productos";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, umbral);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new double[]{rs.getInt(1), rs.getInt(2), rs.getDouble(3)};
            }
        }
    }

    private List<Producto> consultar(String sql, Integer parametro) throws SQLException {
        List<Producto> lista = new ArrayList<>();
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            if (parametro != null) {
                ps.setInt(1, parametro);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(mapear(rs));
                }
            }
        }
        return lista;
    }

    private Producto mapear(ResultSet rs) throws SQLException {
        Producto p = new Producto();
        p.setIdProducto(rs.getInt("id_producto"));
        p.setCodigoBarras(rs.getString("codigo_barras"));
        p.setNombre(rs.getString("nombre"));
        p.setPrecioCompra(rs.getDouble("precio_compra"));
        p.setPrecioVenta(rs.getDouble("precio_venta"));
        p.setStock(rs.getInt("stock"));
        p.setIdCategoria(rs.getInt("id_categoria"));
        p.setCategoria(rs.getString("categoria"));
        return p;
    }
}
