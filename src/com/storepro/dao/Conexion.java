package com.storepro.dao;

import com.storepro.util.Configuracion;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Fábrica de conexiones JDBC a MySQL. Las credenciales se leen de
 * {@code config.properties} (ver {@link Configuracion}); nunca se escriben en el código.
 * <p>
 * Cada llamada devuelve una conexión nueva que el llamador DEBE cerrar
 * (usar siempre try-with-resources).
 */
public final class Conexion {

    private Conexion() {
    }

    public static Connection conectar() throws SQLException {
        String url = Configuracion.get(Configuracion.DB_URL);
        String user = Configuracion.get(Configuracion.DB_USER);
        try {
            return DriverManager.getConnection(url, user, Configuracion.get(Configuracion.DB_PASSWORD));
        } catch (SQLException e) {
            System.err.println("[StorePro] No se pudo conectar a MySQL.\n"
                    + "  URL     : " + url + "\n"
                    + "  Usuario : " + user + "\n"
                    + "  Detalle : " + e.getMessage() + "\n"
                    + "  Verifique que MySQL esté iniciado, que exista la BD 'storepro_db' "
                    + "(ejecute database/storepro.sql), que el driver mysql-connector-j esté en el "
                    + "classpath y que config.properties tenga las credenciales correctas.");
            throw e;
        }
    }
}
