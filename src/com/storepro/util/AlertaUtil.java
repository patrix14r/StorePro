package com.storepro.util;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.Region;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.List;
import java.util.Optional;

/**
 * Diálogos estandarizados de la aplicación (sustituye los {@code mostrarAlerta}
 * duplicados en cada controlador).
 * <p>
 * Cada diálogo se ancla a la ventana activa ({@code initOwner}) con modalidad de
 * ventana. Sin dueño, macOS abre el diálogo como ventana independiente y, si la app
 * está en pantalla completa, salta a otro escritorio (Space); con dueño se muestra
 * encima de la misma ventana, en el mismo escritorio. Si no hay ninguna ventana
 * activa, el diálogo bloquea toda la aplicación: nunca queda un botón utilizable
 * detrás (doble registro de una compra o una venta).
 * <p>
 * En Windows y Linux JavaFX recorta con "…" los mensajes largos de un {@link Alert};
 * aquí el diálogo crece hasta mostrar el texto completo.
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
        anclar(dlg);
        VistaUtil.aplicarEstilos(dlg.getDialogPane());
        return dlg.showAndWait().map(String::trim);
    }

    /**
     * Ventana principal activa: la que tiene el foco o, si ninguna lo tiene (por ejemplo,
     * mientras la app pasa a pantalla completa), la primera ventana visible sin dueño.
     * Solo considera {@link Stage}: los popups (tooltips, menús) no sirven de dueño.
     */
    public static Window ventanaActiva() {
        List<Stage> visibles = Window.getWindows().stream()
                .filter(Window::isShowing)
                .filter(Stage.class::isInstance)
                .map(Stage.class::cast)
                .toList();
        return visibles.stream().filter(Window::isFocused).findFirst()
                .or(() -> visibles.stream().filter(s -> s.getOwner() == null).findFirst())
                .orElse(null);
    }

    private static void mostrar(Alert.AlertType tipo, String titulo, String mensaje) {
        crear(tipo, titulo, mensaje).showAndWait();
    }

    private static Alert crear(Alert.AlertType tipo, String titulo, String mensaje) {
        Alert alert = new Alert(tipo);
        alert.setTitle(titulo);
        alert.setHeaderText(null);
        alert.setContentText(mensaje);
        alert.setResizable(true);
        alert.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        anclar(alert);
        VistaUtil.aplicarEstilos(alert.getDialogPane());
        return alert;
    }

    /** Ancla el diálogo a la ventana activa para que no abra otro escritorio en macOS. */
    private static void anclar(Dialog<?> dialogo) {
        Window dueno = ventanaActiva();
        if (dueno != null) {
            dialogo.initOwner(dueno);
            dialogo.initModality(Modality.WINDOW_MODAL);
        } else {
            dialogo.initModality(Modality.APPLICATION_MODAL);
        }
    }
}
