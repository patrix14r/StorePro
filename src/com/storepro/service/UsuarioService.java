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
    /** Tope de la contraseña: PBKDF2 con un texto enorme bloquearía la app (DoS local). */
    public static final int LONGITUD_MAXIMA_CLAVE = 128;

    /**
     * Intentos de acceso y de PIN compartidos por toda la aplicación: cerrar sesión o
     * reabrir el login no reinicia el contador. 3 fallos → 30 s; cada bloqueo seguido
     * dura el doble (máximo 5 min para el login y 15 min para el PIN).
     */
    private static final ControlIntentos INTENTOS_LOGIN = new ControlIntentos(3, 30_000, 5 * 60_000);
    private static final ControlIntentos INTENTOS_PIN = new ControlIntentos(3, 60_000, 15 * 60_000);

    /**
     * Hash de una clave cualquiera para gastar el mismo tiempo cuando el usuario no
     * existe: así la respuesta no revela qué nombres de usuario son válidos.
     */
    private static final String HASH_SENUELO = PasswordUtil.hash("storepro-señuelo");

    private final UsuarioDAO dao = new UsuarioDAO();

    /**
     * Autentica al usuario. Si la contraseña almacenada era texto plano (datos heredados)
     * se migra automáticamente a hash PBKDF2. Al tener éxito inicia la sesión.
     * <p>
     * Tras {@code 3} fallos seguidos el acceso se bloquea temporalmente (también si se
     * cierra y reabre la pantalla de login).
     *
     * @return vacío si el usuario o la contraseña no coinciden
     * @throws NegocioException si el acceso está bloqueado o se acaba de bloquear
     */
    public Optional<Usuario> login(String username, String password) {
        INTENTOS_LOGIN.verificar("volver a intentarlo");
        if (Validacion.vacio(username) || Validacion.vacio(password)) {
            throw new NegocioException("Ingrese usuario y contraseña.");
        }
        Optional<Usuario> encontrado = password.length() > LONGITUD_MAXIMA_CLAVE ? Optional.empty()
                : Datos.ejecutar("No se pudo validar el acceso", () -> dao.buscarPorUsername(username.trim()));
        boolean valido = encontrado.isPresent() && PasswordUtil.verificar(password, encontrado.get().getPassword());
        if (encontrado.isEmpty() && password.length() <= LONGITUD_MAXIMA_CLAVE) {
            PasswordUtil.verificar(password, HASH_SENUELO); // mismo costo que un usuario real
        }
        if (!valido) {
            long bloqueo = INTENTOS_LOGIN.registrarFallo();
            if (bloqueo > 0) {
                throw new NegocioException("Demasiados intentos fallidos. Acceso bloqueado por "
                        + bloqueo + " segundos.");
            }
            return Optional.empty();
        }
        INTENTOS_LOGIN.registrarExito();
        Usuario u = encontrado.get();
        if (!PasswordUtil.esHash(u.getPassword())) {
            Datos.ejecutar("No se pudo migrar la contraseña",
                    () -> dao.cambiarClave(u.getIdUsuario(), PasswordUtil.hash(password)));
        }
        u.setPassword(null); // nunca mantener el hash en memoria de sesión
        SesionUsuario.iniciar(u);
        return Optional.of(u);
    }

    /** Intentos de acceso que quedan antes del bloqueo temporal (para el mensaje del login). */
    public static int intentosRestantes() {
        return INTENTOS_LOGIN.intentosRestantes();
    }

    /** Intentos permitidos antes del bloqueo. */
    public static int maxIntentos() {
        return INTENTOS_LOGIN.maxIntentos();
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
        if (!esModificablePor(idUsuario, sesion.getIdUsuario())) {
            throw new NegocioException("Operación bloqueada: solo el propio Administrador principal (ID "
                    + Usuario.ID_ADMIN_PRINCIPAL + ") puede modificar su usuario, nombre o contraseña.");
        }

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

    /**
     * La cuenta del Administrador principal solo la modifica él mismo: otro administrador
     * no puede cambiarle la contraseña ni el usuario (y así quedarse con la cuenta).
     */
    public static boolean esModificablePor(int idUsuario, int idSesion) {
        return idUsuario != Usuario.ID_ADMIN_PRINCIPAL || idSesion == Usuario.ID_ADMIN_PRINCIPAL;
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

    /**
     * Recuperación de contraseña con el PIN maestro configurado en config.properties.
     * Los fallos de PIN cuentan para un bloqueo temporal (contra la fuerza bruta).
     */
    public void recuperarClave(String username, String pin, String nuevaClave) {
        String pinConfigurado = Configuracion.get(Configuracion.RECOVERY_PIN);
        if (pinConfigurado.isEmpty()) {
            throw new NegocioException("La recuperación de contraseña está deshabilitada. "
                    + "Contacte al Administrador del sistema.");
        }
        INTENTOS_PIN.verificar("volver a ingresar el PIN");
        if (Validacion.vacio(username)) {
            throw new NegocioException("Ingrese su nombre de usuario.");
        }
        if (pin == null || !MessageDigest.isEqual(pin.getBytes(StandardCharsets.UTF_8),
                pinConfigurado.getBytes(StandardCharsets.UTF_8))) {
            long bloqueo = INTENTOS_PIN.registrarFallo();
            throw new NegocioException(bloqueo > 0
                    ? "PIN incorrecto. Recuperación bloqueada por " + bloqueo + " segundos."
                    : "PIN incorrecto. Acceso denegado.");
        }
        validarClave(nuevaClave);
        Usuario u = Datos.ejecutar("Error al buscar el usuario", () -> dao.buscarPorUsername(username.trim()))
                .orElseThrow(() -> new NegocioException("El usuario no existe."));
        Datos.ejecutar("No se pudo actualizar la contraseña",
                () -> dao.cambiarClave(u.getIdUsuario(), PasswordUtil.hash(nuevaClave)));
        INTENTOS_PIN.registrarExito();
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
        if (clave.length() > LONGITUD_MAXIMA_CLAVE) {
            throw new NegocioException("La contraseña no puede superar " + LONGITUD_MAXIMA_CLAVE + " caracteres.");
        }
    }
}
