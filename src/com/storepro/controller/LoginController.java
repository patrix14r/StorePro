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

/**
 * Pantalla de acceso con feedback visual de errores. El bloqueo temporal por intentos
 * fallidos lo aplica {@link UsuarioService} (no esta pantalla), así que cerrar sesión o
 * reabrir el login no reinicia el contador.
 */
public class LoginController {

    @FXML private StackPane raiz;
    @FXML private TextField txtUsuario;
    @FXML private PasswordField txtPassword;
    @FXML private Label lblError;
    @FXML private Button btnIngresar;

    private final UsuarioService usuarioService = new UsuarioService();

    @FXML
    public void initialize() {
        Tema.aplicar(raiz);
        ocultarError();
        txtUsuario.textProperty().addListener((o, a, b) -> ocultarError());
        txtPassword.textProperty().addListener((o, a, b) -> ocultarError());
    }

    @FXML
    private void iniciarSesion() {
        String usuario = txtUsuario.getText() == null ? "" : txtUsuario.getText().trim();
        String clave = txtPassword.getText() == null ? "" : txtPassword.getText();
        if (usuario.isEmpty() || clave.isEmpty()) {
            mostrarError("Ingrese su usuario y contraseña.");
            marcar(usuario.isEmpty() ? txtUsuario : txtPassword);
            return;
        }

        try {
            if (usuarioService.login(usuario, clave).isEmpty()) {
                int quedan = UsuarioService.intentosRestantes();
                mostrarError("Usuario o contraseña incorrectos. Intento "
                        + (UsuarioService.maxIntentos() - quedan) + " de " + UsuarioService.maxIntentos() + ".");
                fallo();
                return;
            }
            txtPassword.clear();
            VistaUtil.mostrarMenu((Stage) btnIngresar.getScene().getWindow());
        } catch (NegocioException e) {
            mostrarError(e.getMessage());
            fallo();
        } catch (Exception e) {
            // El detalle técnico va a la consola; al usuario, un mensaje comprensible.
            e.printStackTrace();
            mostrarError("No se pudo abrir el sistema. Cierre StorePro y vuelva a abrirlo; "
                    + "si el problema sigue, avise al administrador.");
        }
    }

    private void fallo() {
        txtPassword.clear();
        marcar(txtUsuario);
        marcar(txtPassword);
        txtPassword.requestFocus();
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
