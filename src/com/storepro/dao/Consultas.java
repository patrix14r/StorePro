package com.storepro.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;

/**
 * Utilidades JDBC compartidas por los DAO (consultas de un solo parámetro entero,
 * conteos, columnas de texto opcionales e IDs generados). Siempre con
 * try-with-resources; nunca deja conexiones abiertas.
 */
final class Consultas {

    private Consultas() {
    }

    /** ¿La consulta devuelve al menos una fila? Los parámetros son enteros en orden. */
    static boolean existe(String sql, int... parametros) throws SQLException {
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            enlazar(ps, parametros);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Ejecuta un {@code SELECT COUNT(*) …} y devuelve el número. */
    static int contar(String sql, int... parametros) throws SQLException {
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            enlazar(ps, parametros);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /** Ejecuta un INSERT/UPDATE/DELETE con parámetros enteros y devuelve las filas afectadas. */
    static int actualizar(String sql, int... parametros) throws SQLException {
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            enlazar(ps, parametros);
            return ps.executeUpdate();
        }
    }

    /** Texto opcional: vacío o en blanco se guarda como NULL. */
    static void textoOpcional(PreparedStatement ps, int indice, String valor) throws SQLException {
        if (valor == null || valor.isBlank()) {
            ps.setNull(indice, Types.VARCHAR);
        } else {
            ps.setString(indice, valor.trim());
        }
    }

    /** ID autogenerado del último INSERT (la sentencia debe crearse con RETURN_GENERATED_KEYS). */
    static int idGenerado(PreparedStatement ps, String entidad) throws SQLException {
        try (ResultSet rs = ps.getGeneratedKeys()) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        }
        throw new SQLException("No se obtuvo el ID generado de " + entidad + ".");
    }

    /**
     * Deshace la transacción tras un error sin ocultarlo: si el propio {@code rollback}
     * falla, ese error se adjunta como suprimido y se relanza el original.
     */
    static void revertir(Connection con, Exception causa) {
        try {
            con.rollback();
        } catch (SQLException | RuntimeException e) {
            causa.addSuppressed(e);
        }
    }

    /**
     * Devuelve la conexión a auto-commit en el {@code finally} de una transacción. Un
     * fallo aquí no debe tapar el resultado (la conexión se cierra justo después).
     */
    static void restaurarAutoCommit(Connection con) {
        try {
            con.setAutoCommit(true);
        } catch (SQLException e) {
            System.err.println("[StorePro] No se pudo restaurar auto-commit: " + e.getMessage());
        }
    }

    private static void enlazar(PreparedStatement ps, int... parametros) throws SQLException {
        for (int i = 0; i < parametros.length; i++) {
            ps.setInt(i + 1, parametros[i]);
        }
    }
}
