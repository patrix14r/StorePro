package com.storepro.dao;

import com.storepro.model.Categoria;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class CategoriaDAO {

    /** Categorías ordenadas por nombre, con el número de productos asociados. */
    public List<Categoria> listarCategorias() throws SQLException {
        List<Categoria> lista = new ArrayList<>();
        String sql = "SELECT c.id_categoria, c.nombre, c.descripcion, COUNT(p.id_producto) AS productos "
                + "FROM categorias c LEFT JOIN productos p ON p.id_categoria = c.id_categoria "
                + "GROUP BY c.id_categoria, c.nombre, c.descripcion ORDER BY c.nombre";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Categoria c = new Categoria(rs.getInt("id_categoria"), rs.getString("nombre"),
                        rs.getString("descripcion"));
                c.setCantidadProductos(rs.getInt("productos"));
                lista.add(c);
            }
        }
        return lista;
    }

    public boolean existe(int idCategoria) throws SQLException {
        return Consultas.existe("SELECT 1 FROM categorias WHERE id_categoria = ?", idCategoria);
    }

    /**
     * ¿Hay otra categoría con ese nombre? La colación de la columna ignora mayúsculas
     * y tildes, así que "bebidas" coincide con "Bebidas".
     */
    public boolean existeNombre(String nombre, int excluirId) throws SQLException {
        String sql = "SELECT 1 FROM categorias WHERE nombre = ? AND id_categoria <> ?";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, nombre);
            ps.setInt(2, excluirId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public int contarProductos(int idCategoria) throws SQLException {
        return Consultas.contar("SELECT COUNT(*) FROM productos WHERE id_categoria = ?", idCategoria);
    }

    /** @return ID generado */
    public int registrar(Categoria c) throws SQLException {
        String sql = "INSERT INTO categorias (nombre, descripcion) VALUES (?, ?)";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, c.getNombre());
            Consultas.textoOpcional(ps, 2, c.getDescripcion());
            ps.executeUpdate();
            return Consultas.idGenerado(ps, "categoría");
        }
    }

    public boolean actualizar(Categoria c) throws SQLException {
        String sql = "UPDATE categorias SET nombre = ?, descripcion = ? WHERE id_categoria = ?";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, c.getNombre());
            Consultas.textoOpcional(ps, 2, c.getDescripcion());
            ps.setInt(3, c.getIdCategoria());
            return ps.executeUpdate() > 0;
        }
    }

    /** La FK de productos es RESTRICT: falla con error 1451 si aún tiene productos. */
    public boolean eliminar(int idCategoria) throws SQLException {
        return Consultas.actualizar("DELETE FROM categorias WHERE id_categoria = ?", idCategoria) > 0;
    }
}
