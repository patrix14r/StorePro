package com.storepro.dao;

import com.storepro.model.Cliente;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Acceso a la tabla clientes. La columna {@code documento} guarda un DNI (8 dígitos)
 * o un RUC (11). El cliente ID 1 (Público General) está protegido por triggers en MySQL.
 */
public class ClienteDAO {

    /** Clientes ordenados por nombre (Público General primero), con su número de ventas. */
    public List<Cliente> listar() throws SQLException {
        List<Cliente> lista = new ArrayList<>();
        String sql = "SELECT c.id_cliente, c.nombre_completo, c.documento, c.telefono, "
                + "COUNT(v.id_venta) AS ventas "
                + "FROM clientes c LEFT JOIN ventas v ON v.id_cliente = c.id_cliente "
                + "GROUP BY c.id_cliente, c.nombre_completo, c.documento, c.telefono "
                + "ORDER BY c.id_cliente <> 1, c.nombre_completo";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Cliente c = mapear(rs);
                c.setCantidadVentas(rs.getInt("ventas"));
                lista.add(c);
            }
        }
        return lista;
    }

    public Optional<Cliente> buscarPorDocumento(String documento) throws SQLException {
        String sql = "SELECT id_cliente, nombre_completo, documento, telefono FROM clientes WHERE documento = ?";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, documento);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        }
    }

    /** ¿Otro cliente (distinto de {@code excluirId}) tiene ya ese documento? */
    public boolean existeDocumento(String documento, int excluirId) throws SQLException {
        String sql = "SELECT 1 FROM clientes WHERE documento = ? AND id_cliente <> ?";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, documento);
            ps.setInt(2, excluirId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public int contarVentas(int idCliente) throws SQLException {
        return Consultas.contar("SELECT COUNT(*) FROM ventas WHERE id_cliente = ?", idCliente);
    }

    /** Inserta el cliente y devuelve su ID generado. Lanza SQLException si falla (p. ej. documento duplicado). */
    public int registrarCliente(String documento, String nombre, String telefono) throws SQLException {
        String sql = "INSERT INTO clientes (documento, nombre_completo, telefono) VALUES (?, ?, ?)";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, documento);
            ps.setString(2, nombre);
            Consultas.textoOpcional(ps, 3, telefono);
            ps.executeUpdate();
            return Consultas.idGenerado(ps, "cliente");
        }
    }

    public boolean actualizarCliente(Cliente c) throws SQLException {
        String sql = "UPDATE clientes SET documento = ?, nombre_completo = ?, telefono = ? WHERE id_cliente = ?";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, c.getNumDocumento());
            ps.setString(2, c.getNombre());
            Consultas.textoOpcional(ps, 3, c.getTelefono());
            ps.setInt(4, c.getId());
            return ps.executeUpdate() > 0;
        }
    }

    /** Falla con error 1451 si el cliente tiene ventas, o con SIGNAL si es Público General. */
    public boolean eliminarCliente(int idCliente) throws SQLException {
        return Consultas.actualizar("DELETE FROM clientes WHERE id_cliente = ?", idCliente) > 0;
    }

    private Cliente mapear(ResultSet rs) throws SQLException {
        return new Cliente(rs.getInt("id_cliente"), rs.getString("nombre_completo"),
                rs.getString("documento"), rs.getString("telefono"));
    }
}
