package com.storepro.service;

/** Expone Datos (package-private) a las pruebas de BD. */
public final class PruebasPuente {
    private PruebasPuente() {}

    public interface Op { Object run() throws java.sql.SQLException; }

    public static Object traducir(Op op) {
        return Datos.ejecutar("No se pudo registrar", op::run);
    }
}
