package com.storepro.dao;

import com.storepro.model.Usuario;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Acceso a la tabla usuarios. Las contraseñas se reciben YA hasheadas desde
 * la capa de servicio; este DAO nunca compara contraseñas en SQL.
 */
public class UsuarioDAO {

    private static final String SELECT_BASE =
            "SELECT id_usuario, username, password, nombre_completo, rol FROM usuarios ";

    public Optional<Usuario> buscarPorUsername(String username) throws SQLException {
        return uno(SELECT_BASE + "WHERE username = ?", ps -> ps.setString(1, username));
    }

    public Optional<Usuario> buscarPorId(int idUsuario) throws SQLException {
        return uno(SELECT_BASE + "WHERE id_usuario = ?", ps -> ps.setInt(1, idUsuario));
    }

    /** Lista usuarios SIN el hash de contraseña. */
    public List<Usuario> listar() throws SQLException {
        List<Usuario> lista = new ArrayList<>();
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(SELECT_BASE + "ORDER BY id_usuario");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Usuario u = mapear(rs);
                u.setPassword(null);
                lista.add(u);
            }
        }
        return lista;
    }

    public void registrarUsuario(Usuario u) throws SQLException {
        String sql = "INSERT INTO usuarios (username, password, nombre_completo, rol) VALUES (?, ?, ?, ?)";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, u.getUsername());
            ps.setString(2, u.getPassword());
            ps.setString(3, u.getNombre());
            ps.setString(4, u.getRol());
            ps.executeUpdate();
        }
    }

    /** Actualiza datos; si {@code u.getPassword()} es null se conserva la contraseña actual. */
    public boolean actualizarUsuario(Usuario u) throws SQLException {
        boolean conClave = u.getPassword() != null;
        String sql = conClave
                ? "UPDATE usuarios SET username = ?, nombre_completo = ?, rol = ?, password = ? WHERE id_usuario = ?"
                : "UPDATE usuarios SET username = ?, nombre_completo = ?, rol = ? WHERE id_usuario = ?";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            int i = 1;
            ps.setString(i++, u.getUsername());
            ps.setString(i++, u.getNombre());
            ps.setString(i++, u.getRol());
            if (conClave) {
                ps.setString(i++, u.getPassword());
            }
            ps.setInt(i, u.getIdUsuario());
            return ps.executeUpdate() > 0;
        }
    }

    public boolean eliminarUsuario(int idUsuario) throws SQLException {
        String sql = "DELETE FROM usuarios WHERE id_usuario = ?";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, idUsuario);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean cambiarClave(int idUsuario, String hashClave) throws SQLException {
        String sql = "UPDATE usuarios SET password = ? WHERE id_usuario = ?";
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, hashClave);
            ps.setInt(2, idUsuario);
            return ps.executeUpdate() > 0;
        }
    }

    // ─── Helpers ────────────────────────────────────────────────

    @FunctionalInterface
    private interface Parametros {
        void aplicar(PreparedStatement ps) throws SQLException;
    }

    private Optional<Usuario> uno(String sql, Parametros parametros) throws SQLException {
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            parametros.aplicar(ps);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapear(rs)) : Optional.empty();
            }
        }
    }

    private Usuario mapear(ResultSet rs) throws SQLException {
        return new Usuario(rs.getInt("id_usuario"), rs.getString("username"), rs.getString("password"),
                rs.getString("nombre_completo"), rs.getString("rol"));
    }
}
