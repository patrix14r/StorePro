package com.storepro.dao;

import com.storepro.model.Cliente;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.Optional;

public class ClienteDAO {

    public Optional<Cliente> buscarPorDNI(String dni) throws SQLException {
        String sql = "SELECT id_cliente, nombre_completo, dni, telefono FROM clientes WHERE dni = ?";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, dni);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new Cliente(rs.getInt("id_cliente"), rs.getString("nombre_completo"),
                            rs.getString("dni"), rs.getString("telefono")));
                }
            }
        }
        return Optional.empty();
    }

    /** Inserta el cliente y devuelve su ID generado. Lanza SQLException si falla (p. ej. DNI duplicado). */
    public int registrarCliente(String dni, String nombre, String telefono) throws SQLException {
        String sql = "INSERT INTO clientes (dni, nombre_completo, telefono) VALUES (?, ?, ?)";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, dni);
            ps.setString(2, nombre);
            if (telefono == null || telefono.isBlank()) {
                ps.setNull(3, Types.VARCHAR);
            } else {
                ps.setString(3, telefono);
            }
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        throw new SQLException("No se obtuvo el ID generado del cliente.");
    }
}
