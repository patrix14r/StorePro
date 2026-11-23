package com.storepro.service;

/**
 * Violación de una regla de negocio o error recuperable. El mensaje está
 * pensado para mostrarse directamente al usuario.
 */
public class NegocioException extends RuntimeException {

    public NegocioException(String mensaje) {
        super(mensaje);
    }

    public NegocioException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
