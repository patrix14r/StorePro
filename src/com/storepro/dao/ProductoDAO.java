package com.storepro.dao;

import com.storepro.model.Producto;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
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

    /** Inserta un producto nuevo. @return ID generado */
    public int registrarProducto(Producto p) throws SQLException {
        String sql = "INSERT INTO productos (codigo_barras, nombre, precio_compra, precio_venta, stock, id_categoria) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, p.getCodigoBarras());
            ps.setString(2, p.getNombre());
            ps.setDouble(3, p.getPrecioCompra());
            ps.setDouble(4, p.getPrecioVenta());
            ps.setInt(5, p.getStock());
            categoria(ps, 6, p.getIdCategoria());
            ps.executeUpdate();
            return Consultas.idGenerado(ps, "producto");
        }
    }

    /**
     * Actualiza todos los datos del producto en una única transacción: nombre, precio de
     * venta y stock pasan por {@code sp_actualizar_producto} (que revalida precio &gt; 0 y
     * stock &gt;= 0); código, costo y categoría se actualizan después en la misma conexión.
     */
    public boolean actualizarProducto(Producto p) throws SQLException {
        String sqlSp = "{CALL sp_actualizar_producto(?, ?, ?, ?)}";
        String sqlResto = "UPDATE productos SET codigo_barras = ?, precio_compra = ?, id_categoria = ? "
                + "WHERE id_producto = ?";
        try (Connection con = Conexion.conectar()) {
            con.setAutoCommit(false);
            try {
                try (CallableStatement cs = con.prepareCall(sqlSp)) {
                    cs.setInt(1, p.getIdProducto());
                    cs.setString(2, p.getNombre());
                    cs.setDouble(3, p.getPrecioVenta());
                    cs.setInt(4, p.getStock());
                    cs.execute();
                }
                int filas;
                try (PreparedStatement ps = con.prepareStatement(sqlResto)) {
                    ps.setString(1, p.getCodigoBarras());
                    ps.setDouble(2, p.getPrecioCompra());
                    categoria(ps, 3, p.getIdCategoria());
                    ps.setInt(4, p.getIdProducto());
                    filas = ps.executeUpdate();
                }
                con.commit();
                return filas > 0;
            } catch (SQLException | RuntimeException e) {
                Consultas.revertir(con, e);
                throw e;
            } finally {
                Consultas.restaurarAutoCommit(con);
            }
        }
    }

    /**
     * Elimina un producto. Su catálogo en proveedor_producto se borra en cascada; si tiene
     * ventas o compras registradas la FK lo impide (error 1451).
     */
    public boolean eliminarProducto(int idProducto) throws SQLException {
        return Consultas.actualizar("DELETE FROM productos WHERE id_producto = ?", idProducto) > 0;
    }

    /** ¿Otro producto usa ya ese código de barras? */
    public boolean existeCodigo(String codigo, int excluirId) throws SQLException {
        String sql = "SELECT 1 FROM productos WHERE codigo_barras = ? AND id_producto <> ?";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, codigo);
            ps.setInt(2, excluirId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Líneas de venta y de compra que referencian al producto (historial que no se puede perder). */
    public int contarMovimientos(int idProducto) throws SQLException {
        return Consultas.contar("SELECT (SELECT COUNT(*) FROM detalle_ventas WHERE id_producto = ?) "
                + "+ (SELECT COUNT(*) FROM detalle_compras WHERE id_producto = ?)", idProducto, idProducto);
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

    /** Categoría opcional: un ID &lt;= 0 se guarda como NULL. */
    private static void categoria(PreparedStatement ps, int indice, int idCategoria) throws SQLException {
        if (idCategoria > 0) {
            ps.setInt(indice, idCategoria);
        } else {
            ps.setNull(indice, Types.INTEGER);
        }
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
