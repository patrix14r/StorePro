package com.storepro.model;

/**
 * Datos del negocio que encabezan la boleta. Se leen de {@code config.properties}
 * (claves {@code negocio.*}); los opcionales vacíos no se imprimen.
 *
 * @param nombre    nombre comercial de la bodega
 * @param ruc       RUC de 11 dígitos (opcional)
 * @param direccion dirección del local (opcional)
 * @param telefono  teléfono de contacto (opcional)
 * @param titulo    título del comprobante (por defecto, "TICKET DE VENTA")
 * @param pie       mensaje al pie (opcional)
 */
public record DatosNegocio(String nombre,
                           String ruc,
                           String direccion,
                           String telefono,
                           String titulo,
                           String pie) {

    public DatosNegocio {
        nombre = limpio(nombre).isEmpty() ? "StorePro POS" : limpio(nombre);
        ruc = limpio(ruc);
        direccion = limpio(direccion);
        telefono = limpio(telefono);
        titulo = limpio(titulo).isEmpty() ? "TICKET DE VENTA" : limpio(titulo);
        pie = limpio(pie);
    }

    private static String limpio(String valor) {
        return valor == null ? "" : valor.trim();
    }
}
