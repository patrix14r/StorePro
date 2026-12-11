package com.storepro.controller;

import com.storepro.service.NegocioException;
import com.storepro.service.UsuarioService;
import com.storepro.util.AlertaUtil;
import com.storepro.util.VistaUtil;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.util.Optional;

/** Pantalla de acceso con feedback visual de errores y bloqueo temporal por intentos fallidos. */
public class LoginController {

    private static final int MAX_INTENTOS = 3;
    private static final long BLOQUEO_MS = 30_000;

    @FXML private StackPane raiz;
    @FXML private TextField txtUsuario;
    @FXML private PasswordField txtPassword;
    @FXML private Label lblError;
    @FXML private Button btnIngresar;

    private final UsuarioService usuarioService = new UsuarioService();
    private int intentosFallidos;
    private long bloqueadoHasta;

    @FXML
    public void initialize() {
        Tema.aplicar(raiz);
        ocultarError();
        txtUsuario.textProperty().addListener((o, a, b) -> ocultarError());
        txtPassword.textProperty().addListener((o, a, b) -> ocultarError());
    }

    @FXML
    private void iniciarSesion() {
        long ahora = System.currentTimeMillis();
        if (ahora < bloqueadoHasta) {
            mostrarError("Demasiados intentos fallidos. Espere " + ((bloqueadoHasta - ahora) / 1000 + 1)
                    + " s para reintentar.");
            return;
        }
        String usuario = txtUsuario.getText() == null ? "" : txtUsuario.getText().trim();
        String clave = txtPassword.getText() == null ? "" : txtPassword.getText();
        if (usuario.isEmpty() || clave.isEmpty()) {
            mostrarError("Ingrese su usuario y contraseña.");
            marcar(usuario.isEmpty() ? txtUsuario : txtPassword);
            return;
        }

        try {
            if (usuarioService.login(usuario, clave).isEmpty()) {
                intentosFallidos++;
                txtPassword.clear();
                if (intentosFallidos >= MAX_INTENTOS) {
                    bloqueadoHasta = System.currentTimeMillis() + BLOQUEO_MS;
                    intentosFallidos = 0;
                    mostrarError("Demasiados intentos fallidos. Acceso bloqueado por 30 segundos.");
                } else {
                    mostrarError("Usuario o contraseña incorrectos. Intento "
                            + intentosFallidos + " de " + MAX_INTENTOS + ".");
                }
                marcar(txtUsuario);
                marcar(txtPassword);
                txtPassword.requestFocus();
                return;
            }
            VistaUtil.mostrarMenu((Stage) btnIngresar.getScene().getWindow());
        } catch (NegocioException e) {
            mostrarError(e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            mostrarError("No se pudo abrir el sistema: " + e.getMessage());
        }
    }

    @FXML
    private void recuperarContrasena() {
        Optional<String> user = AlertaUtil.pedirTexto("Recuperar contraseña", "Ingrese su nombre de usuario:", null);
        if (user.isEmpty() || user.get().isEmpty()) {
            return;
        }
        Optional<String> pin = AlertaUtil.pedirTexto("Verificación de seguridad",
                "Ingrese el PIN maestro del Administrador:", null);
        if (pin.isEmpty()) {
            return;
        }
        Optional<String> nueva = AlertaUtil.pedirTexto("Nueva contraseña",
                "Escriba su nueva contraseña (mín. " + UsuarioService.LONGITUD_MINIMA_CLAVE + " caracteres):", null);
        if (nueva.isEmpty()) {
            return;
        }
        try {
            usuarioService.recuperarClave(user.get(), pin.get(), nueva.get());
            AlertaUtil.info("Contraseña actualizada", "¡Listo! Ya puede iniciar sesión con su nueva contraseña.");
        } catch (NegocioException e) {
            AlertaUtil.error("Recuperación de contraseña", e.getMessage());
        }
    }

    private void mostrarError(String mensaje) {
        lblError.setText(mensaje);
        lblError.setVisible(true);
        lblError.setManaged(true);
    }

    private void ocultarError() {
        lblError.setVisible(false);
        lblError.setManaged(false);
        txtUsuario.getStyleClass().remove("input-error");
        txtPassword.getStyleClass().remove("input-error");
    }

    private void marcar(TextField campo) {
        if (!campo.getStyleClass().contains("input-error")) {
            campo.getStyleClass().add("input-error");
        }
    }
}
