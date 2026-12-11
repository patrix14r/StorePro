package com.storepro.dao;

import com.storepro.model.Proveedor;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class ProveedorDAO {

    /** Proveedores ordenados por razón social, con el número de productos de su catálogo. */
    public List<Proveedor> listarProveedores() throws SQLException {
        List<Proveedor> lista = new ArrayList<>();
        String sql = "SELECT pv.id_proveedor, pv.ruc, pv.razon_social, pv.telefono, "
                + "COUNT(pp.id_producto) AS productos "
                + "FROM proveedores pv LEFT JOIN proveedor_producto pp ON pp.id_proveedor = pv.id_proveedor "
                + "GROUP BY pv.id_proveedor, pv.ruc, pv.razon_social, pv.telefono ORDER BY pv.razon_social";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Proveedor p = new Proveedor(rs.getInt("id_proveedor"), rs.getString("ruc"),
                        rs.getString("razon_social"), rs.getString("telefono"));
                p.setCantidadProductos(rs.getInt("productos"));
                lista.add(p);
            }
        }
        return lista;
    }

    /** ¿Otro proveedor (distinto de {@code excluirId}) tiene ya ese RUC? */
    public boolean existeRuc(String ruc, int excluirId) throws SQLException {
        String sql = "SELECT 1 FROM proveedores WHERE ruc = ? AND id_proveedor <> ?";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, ruc);
            ps.setInt(2, excluirId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean existe(int idProveedor) throws SQLException {
        return Consultas.existe("SELECT 1 FROM proveedores WHERE id_proveedor = ?", idProveedor);
    }

    public int contarCompras(int idProveedor) throws SQLException {
        return Consultas.contar("SELECT COUNT(*) FROM compras WHERE id_proveedor = ?", idProveedor);
    }

    /** @return ID generado */
    public int registrarProveedor(Proveedor p) throws SQLException {
        String sql = "INSERT INTO proveedores (ruc, razon_social, telefono) VALUES (?, ?, ?)";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, p.getRuc());
            ps.setString(2, p.getRazonSocial());
            Consultas.textoOpcional(ps, 3, p.getTelefono());
            ps.executeUpdate();
            return Consultas.idGenerado(ps, "proveedor");
        }
    }

    public boolean actualizarProveedor(Proveedor p) throws SQLException {
        String sql = "UPDATE proveedores SET ruc = ?, razon_social = ?, telefono = ? WHERE id_proveedor = ?";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, p.getRuc());
            ps.setString(2, p.getRazonSocial());
            Consultas.textoOpcional(ps, 3, p.getTelefono());
            ps.setInt(4, p.getIdProveedor());
            return ps.executeUpdate() > 0;
        }
    }

    /**
     * Elimina un proveedor. Su catálogo (proveedor_producto) se borra en cascada; si tiene
     * compras registradas la FK lo impide (error 1451).
     */
    public boolean eliminarProveedor(int idProveedor) throws SQLException {
        return Consultas.actualizar("DELETE FROM proveedores WHERE id_proveedor = ?", idProveedor) > 0;
    }
}
