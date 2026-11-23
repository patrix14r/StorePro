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
        String estado = e.getSQLState() == null ? "" : e.getSQLState();
        String detalle;
        if (estado.startsWith("08") || e.getErrorCode() == 0 && estado.isEmpty()) {
            detalle = "No se pudo conectar con la base de datos. Verifique que MySQL esté iniciado "
                    + "y que config.properties sea correcto.";
        } else {
            switch (e.getErrorCode()) {
                case 1045 -> detalle = "Usuario o contraseña de MySQL incorrectos. Revise config.properties.";
                case 1049 -> detalle = "La base de datos no existe. Ejecute database/storepro.sql.";
                case DUPLICADO -> detalle = "Ya existe un registro con ese valor único (duplicado).";
                case FK_PADRE -> detalle = "El registro tiene movimientos asociados y no puede eliminarse.";
                case FK_HIJO -> detalle = "El registro relacionado no existe.";
                case CHECK -> detalle = "Los datos violan una restricción de la base de datos "
                        + "(precios > 0, stock >= 0, formato de DNI/RUC/teléfono).";
                case SIGNAL -> detalle = e.getMessage();
                default -> detalle = e.getMessage();
            }
        }
        System.err.println("[StorePro] " + contexto + ": " + e.getMessage());
        return new NegocioException(contexto + ".\n" + detalle, e);
    }
}
