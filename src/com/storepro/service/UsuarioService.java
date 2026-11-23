package com.storepro.service;

import com.storepro.dao.UsuarioDAO;
import com.storepro.model.Usuario;
import com.storepro.util.Configuracion;
import com.storepro.util.PasswordUtil;
import com.storepro.util.SesionUsuario;
import com.storepro.util.Validacion;

import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

public class UsuarioService {

    public static final int LONGITUD_MINIMA_CLAVE = 6;

    private final UsuarioDAO dao = new UsuarioDAO();

    /**
     * Autentica al usuario. Si la contraseña almacenada era texto plano (datos heredados)
     * se migra automáticamente a hash PBKDF2. Al tener éxito inicia la sesión.
     */
    public Optional<Usuario> login(String username, String password) {
        if (Validacion.vacio(username) || Validacion.vacio(password)) {
            throw new NegocioException("Ingrese usuario y contraseña.");
        }
        Optional<Usuario> encontrado = Datos.ejecutar("No se pudo validar el acceso",
                () -> dao.buscarPorUsername(username.trim()));
        if (encontrado.isEmpty() || !PasswordUtil.verificar(password, encontrado.get().getPassword())) {
            return Optional.empty();
        }
        Usuario u = encontrado.get();
        if (!PasswordUtil.esHash(u.getPassword())) {
            Datos.ejecutar("No se pudo migrar la contraseña",
                    () -> dao.cambiarClave(u.getIdUsuario(), PasswordUtil.hash(password)));
        }
        u.setPassword(null); // nunca mantener el hash en memoria de sesión
        SesionUsuario.iniciar(u);
        return Optional.of(u);
    }

    public List<Usuario> listar() {
        SesionUsuario.requerirAdmin();
        return Datos.ejecutar("Error al listar usuarios", dao::listar);
    }

    public void registrar(String username, String password, String nombre, String rol) {
        SesionUsuario.requerirAdmin();
        validarDatos(username, nombre, rol);
        validarClave(password);
        Usuario u = new Usuario(0, username.trim(), PasswordUtil.hash(password), nombre.trim(), rol);
        Datos.ejecutarVoid("No se pudo registrar el empleado (¿usuario duplicado?)", () -> dao.registrarUsuario(u));
    }

    /**
     * Modifica un usuario. Si {@code nuevaClave} está vacía se conserva la actual.
     * Reglas: el Administrador principal y el usuario en sesión no pueden perder el rol Administrador.
     */
    public void actualizar(int idUsuario, String username, String nuevaClave, String nombre, String rol) {
        Usuario sesion = SesionUsuario.requerirAdmin();
        validarDatos(username, nombre, rol);
        Usuario actual = Datos.ejecutar("Error al buscar el usuario", () -> dao.buscarPorId(idUsuario))
                .orElseThrow(() -> new NegocioException("No existe un usuario con ID " + idUsuario + "."));

        boolean degradaAdmin = actual.esAdmin() && !Usuario.ROL_ADMIN.equals(rol);
        if (degradaAdmin && actual.esAdminPrincipal()) {
            throw new NegocioException("El Administrador principal (ID " + Usuario.ID_ADMIN_PRINCIPAL
                    + ") no puede cambiar de rol.");
        }
        if (degradaAdmin && idUsuario == sesion.getIdUsuario()) {
            throw new NegocioException("No puede quitarse a sí mismo el rol de Administrador.");
        }

        Usuario editado = new Usuario(idUsuario, username.trim(), null, nombre.trim(), rol);
        if (!Validacion.vacio(nuevaClave)) {
            validarClave(nuevaClave);
            editado.setPassword(PasswordUtil.hash(nuevaClave));
        }
        boolean ok = Datos.ejecutar("No se pudo modificar el empleado (¿usuario duplicado?)",
                () -> dao.actualizarUsuario(editado));
        if (!ok) {
            throw new NegocioException("No se pudo modificar el empleado con ID " + idUsuario + ".");
        }
        if (idUsuario == sesion.getIdUsuario()) {
            sesion.setUsername(editado.getUsername());
            sesion.setNombre(editado.getNombre());
        }
    }

    /** Elimina un usuario. Bloquea al Administrador principal y al usuario con sesión activa. */
    public void eliminar(int idUsuario) {
        Usuario sesion = SesionUsuario.requerirAdmin();
        validarEliminable(idUsuario, sesion);
        boolean ok = Datos.ejecutar("No se pudo eliminar el empleado", () -> dao.eliminarUsuario(idUsuario));
        if (!ok) {
            throw new NegocioException("No existe un usuario con ID " + idUsuario + ".");
        }
    }

    /** Regla de protección de cuentas críticas (usada también por la UI para deshabilitar botones). */
    public static boolean esEliminable(int idUsuario) {
        return idUsuario != Usuario.ID_ADMIN_PRINCIPAL && idUsuario != SesionUsuario.idUsuario();
    }

    private void validarEliminable(int idUsuario, Usuario sesion) {
        if (idUsuario == Usuario.ID_ADMIN_PRINCIPAL) {
            throw new NegocioException("Operación bloqueada: el Administrador principal (ID "
                    + Usuario.ID_ADMIN_PRINCIPAL + ") está protegido y no puede eliminarse.");
        }
        if (idUsuario == sesion.getIdUsuario()) {
            throw new NegocioException("Operación bloqueada: no puede eliminar su propia cuenta "
                    + "mientras tiene la sesión activa.");
        }
    }

    /** Recuperación de contraseña con el PIN maestro configurado en config.properties. */
    public void recuperarClave(String username, String pin, String nuevaClave) {
        String pinConfigurado = Configuracion.get(Configuracion.RECOVERY_PIN);
        if (pinConfigurado.isEmpty()) {
            throw new NegocioException("La recuperación de contraseña está deshabilitada. "
                    + "Contacte al Administrador del sistema.");
        }
        if (pin == null || !MessageDigest.isEqual(pin.getBytes(StandardCharsets.UTF_8),
                pinConfigurado.getBytes(StandardCharsets.UTF_8))) {
            throw new NegocioException("PIN incorrecto. Acceso denegado.");
        }
        validarClave(nuevaClave);
        Usuario u = Datos.ejecutar("Error al buscar el usuario", () -> dao.buscarPorUsername(username.trim()))
                .orElseThrow(() -> new NegocioException("El usuario no existe."));
        Datos.ejecutar("No se pudo actualizar la contraseña",
                () -> dao.cambiarClave(u.getIdUsuario(), PasswordUtil.hash(nuevaClave)));
    }

    private void validarDatos(String username, String nombre, String rol) {
        if (!Validacion.esUsername(username == null ? null : username.trim())) {
            throw new NegocioException("El usuario debe tener entre 3 y 20 caracteres "
                    + "(letras, números, punto o guion bajo).");
        }
        if (Validacion.vacio(nombre) || nombre.trim().length() > 100) {
            throw new NegocioException("El nombre completo es obligatorio (máx. 100 caracteres).");
        }
        if (!Usuario.ROL_ADMIN.equals(rol) && !Usuario.ROL_CAJERO.equals(rol)) {
            throw new NegocioException("Seleccione un rol válido.");
        }
    }

    private void validarClave(String clave) {
        if (clave == null || clave.length() < LONGITUD_MINIMA_CLAVE) {
            throw new NegocioException("La contraseña debe tener al menos " + LONGITUD_MINIMA_CLAVE + " caracteres.");
        }
    }
}
