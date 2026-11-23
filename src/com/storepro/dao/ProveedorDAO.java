package com.storepro.dao;

import com.storepro.model.Proveedor;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class ProveedorDAO {

    public List<Proveedor> listarProveedores() throws SQLException {
        List<Proveedor> lista = new ArrayList<>();
        String sql = "SELECT id_proveedor, ruc, razon_social, telefono FROM proveedores ORDER BY razon_social";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(new Proveedor(rs.getInt("id_proveedor"), rs.getString("ruc"),
                        rs.getString("razon_social"), rs.getString("telefono")));
            }
        }
        return lista;
    }

    public boolean existeRuc(String ruc) throws SQLException {
        String sql = "SELECT 1 FROM proveedores WHERE ruc = ?";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, ruc);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean existe(int idProveedor) throws SQLException {
        String sql = "SELECT 1 FROM proveedores WHERE id_proveedor = ?";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, idProveedor);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public void registrarProveedor(Proveedor p) throws SQLException {
        String sql = "INSERT INTO proveedores (ruc, razon_social, telefono) VALUES (?, ?, ?)";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, p.getRuc());
            ps.setString(2, p.getRazonSocial());
            if (p.getTelefono() == null || p.getTelefono().isBlank()) {
                ps.setNull(3, Types.VARCHAR);
            } else {
                ps.setString(3, p.getTelefono());
            }
            ps.executeUpdate();
        }
    }
}
