package com.storepro.util;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TextInputDialog;

import java.util.Optional;

/**
 * Diálogos estandarizados de la aplicación (sustituye los {@code mostrarAlerta}
 * duplicados en cada controlador).
 */
public final class AlertaUtil {

    private AlertaUtil() {
    }

    public static void info(String titulo, String mensaje) {
        mostrar(Alert.AlertType.INFORMATION, titulo, mensaje);
    }

    public static void advertencia(String titulo, String mensaje) {
        mostrar(Alert.AlertType.WARNING, titulo, mensaje);
    }

    public static void error(String titulo, String mensaje) {
        mostrar(Alert.AlertType.ERROR, titulo, mensaje);
    }

    /** Muestra un diálogo de confirmación; devuelve {@code true} si el usuario acepta. */
    public static boolean confirmar(String titulo, String mensaje) {
        Alert alert = crear(Alert.AlertType.CONFIRMATION, titulo, mensaje);
        Optional<ButtonType> r = alert.showAndWait();
        return r.isPresent() && r.get() == ButtonType.OK;
    }

    /** Solicita un texto al usuario. El formatter es opcional (puede ser null). */
    public static Optional<String> pedirTexto(String titulo, String encabezado, TextFormatter<String> formatter) {
        TextInputDialog dlg = new TextInputDialog();
        dlg.setTitle(titulo);
        dlg.setHeaderText(encabezado);
        dlg.setGraphic(null);
        if (formatter != null) {
            dlg.getEditor().setTextFormatter(formatter);
        }
        VistaUtil.aplicarEstilos(dlg.getDialogPane());
        return dlg.showAndWait().map(String::trim);
    }

    private static void mostrar(Alert.AlertType tipo, String titulo, String mensaje) {
        crear(tipo, titulo, mensaje).showAndWait();
    }

    private static Alert crear(Alert.AlertType tipo, String titulo, String mensaje) {
        Alert alert = new Alert(tipo);
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(mensaje);
        VistaUtil.aplicarEstilos(alert.getDialogPane());
        return alert;
    }
}
