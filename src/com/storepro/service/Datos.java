package com.storepro.service;

import java.sql.SQLException;

/**
 * Traduce excepciones JDBC a {@link NegocioException} con mensajes comprensibles,
 * para que los controladores nunca tengan que manejar SQLException.
 */
final class Datos {

    private static final int DUPLICADO = 1062;
    private static final int FK_PADRE = 1451;
    private static final int FK_HIJO = 1452;
    private static final int CHECK = 3819;
    private static final int SIGNAL = 1644;
    private static final int DEMASIADO_LARGO = 1406;
    private static final int FUERA_DE_RANGO = 1264;
    private static final int VALOR_INVALIDO = 1366;
    private static final int NULO = 1048;
    private static final int BLOQUEO = 1205;
    private static final int INTERBLOQUEO = 1213;

    private Datos() {
    }

    @FunctionalInterface
    interface Operacion<T> {
        T ejecutar() throws SQLException;
    }

    @FunctionalInterface
    interface OperacionVoid {
        void ejecutar() throws SQLException;
    }

    static <T> T ejecutar(String contexto, Operacion<T> op) {
        try {
            return op.ejecutar();
        } catch (SQLException e) {
            throw traducir(contexto, e);
        }
    }

    static void ejecutarVoid(String contexto, OperacionVoid op) {
        ejecutar(contexto, () -> {
            op.ejecutar();
            return null;
        });
    }

    static NegocioException traducir(String contexto, SQLException e) {
        // El detalle técnico (SQL, tablas, columnas) va solo al log de la consola; al usuario
        // se le muestra un mensaje comprensible y nunca el texto crudo del driver.
        System.err.println("[StorePro] " + contexto + " (SQLState " + e.getSQLState() + ", código "
                + e.getErrorCode() + "): " + e.getMessage());
        return new NegocioException(contexto + ".\n" + mensajeUsuario(e), e);
    }

    /** Mensaje para el usuario según el error de MySQL (sin detalles internos). */
    static String mensajeUsuario(SQLException e) {
        String estado = e.getSQLState() == null ? "" : e.getSQLState();
        if (estado.startsWith("08") || e.getErrorCode() == 0 && estado.isEmpty()) {
            return "No se pudo conectar con la base de datos. Verifique que MySQL esté iniciado "
                    + "y que config.properties sea correcto.";
        }
        // SIGNAL de nuestros triggers y procedimientos: el texto ya está pensado para el usuario.
        if (e.getErrorCode() == SIGNAL || "45000".equals(estado)) {
            return e.getMessage() == null ? "Operación rechazada por la base de datos." : e.getMessage();
        }
        return switch (e.getErrorCode()) {
            case 1045 -> "Usuario o contraseña de MySQL incorrectos. Revise config.properties.";
            case 1049 -> "La base de datos no existe. Ejecute database/storepro.sql.";
            case 1040 -> "MySQL no acepta más conexiones en este momento. Intente de nuevo en unos segundos.";
            case DUPLICADO -> "Ya existe un registro con ese valor único (duplicado).";
            case FK_PADRE -> "El registro tiene movimientos asociados y no puede eliminarse.";
            case FK_HIJO -> "El registro relacionado no existe.";
            case CHECK -> "Los datos violan una restricción de la base de datos "
                    + "(precios > 0, stock >= 0, formato de DNI/RUC/teléfono).";
            case DEMASIADO_LARGO -> "Uno de los textos es demasiado largo para guardarse.";
            case FUERA_DE_RANGO -> "Uno de los montos o cantidades supera el máximo permitido.";
            case VALOR_INVALIDO, NULO -> "Uno de los datos tiene un valor no válido.";
            case BLOQUEO, INTERBLOQUEO -> "La base de datos está ocupada con otra operación. "
                    + "Intente de nuevo; no se guardó ningún cambio.";
            default -> "Error inesperado de la base de datos (código " + e.getErrorCode() + "). "
                    + "No se guardó ningún cambio.";
        };
    }
}
