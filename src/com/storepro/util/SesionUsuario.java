package com.storepro.util;

import com.storepro.model.Usuario;
import com.storepro.service.NegocioException;

/**
 * Sesión del usuario autenticado (una por instancia de la aplicación de escritorio).
 */
public final class SesionUsuario {

    private static Usuario actual;

    private SesionUsuario() {
    }

    public static void iniciar(Usuario usuario) {
        actual = usuario;
    }

    public static void cerrar() {
        actual = null;
    }

    public static Usuario get() {
        return actual;
    }

    public static boolean activa() {
        return actual != null;
    }

    public static boolean esAdmin() {
        return actual != null && actual.esAdmin();
    }

    public static int idUsuario() {
        return actual == null ? -1 : actual.getIdUsuario();
    }

    /** Exige una sesión activa; lanza {@link NegocioException} si no la hay. */
    public static Usuario requerir() {
        if (actual == null) {
            throw new NegocioException("La sesión ha expirado. Inicie sesión nuevamente.");
        }
        return actual;
    }

    /** Exige que el usuario en sesión sea Administrador. */
    public static Usuario requerirAdmin() {
        Usuario u = requerir();
        if (!u.esAdmin()) {
            throw new NegocioException("Acceso denegado: esta operación requiere rol Administrador.");
        }
        return u;
    }
}
