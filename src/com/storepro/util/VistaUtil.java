package com.storepro.util;

import javafx.application.HostServices;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.DialogPane;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Carga centralizada de vistas FXML y hojas de estilo.
 * <p>
 * Los recursos viven en {@code src/resources} (marcado como <i>Resources Root</i>),
 * por lo que se resuelven como {@code /fxml/...} y {@code /css/...}. Si el IDE no
 * tiene marcado ese directorio, se usa como respaldo {@code /resources/fxml/...}.
 */
public final class VistaUtil {

    private static final String CSS = "storepro.css";

    /** Servicios del sistema (navegador, visor de archivos); los registra {@code App} al iniciar. */
    private static HostServices servicios;

    private VistaUtil() {
    }

    public static void setServicios(HostServices hostServices) {
        servicios = hostServices;
    }

    /**
     * Abre un archivo con la aplicación predeterminada del sistema (por ejemplo, un
     * comprobante HTML en el navegador o un CSV en Excel).
     * <p>
     * Usa el comando nativo de cada sistema ({@link Plataforma#comandoAbrir}) con la ruta
     * como argumento propio, de modo que rutas con espacios, tildes o eñes
     * ({@code C:\Users\José\Mis documentos\boleta-000123.html}) abren bien en Windows y
     * macOS. Si el comando no arranca, se recurre a {@link HostServices}.
     *
     * @return {@code false} si no se pudo abrir
     */
    public static boolean abrirDocumento(Path archivo) {
        if (archivo == null || !Files.exists(archivo)) {
            return false;
        }
        try {
            new ProcessBuilder(Plataforma.comandoAbrir(Plataforma.actual(), archivo))
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start();
            return true;
        } catch (IOException | SecurityException | UnsupportedOperationException e) {
            System.err.println("[StorePro] No se pudo abrir " + archivo + " con el comando del sistema: "
                    + e.getMessage());
        }
        if (servicios == null) {
            return false;
        }
        servicios.showDocument(archivo.toAbsolutePath().normalize().toUri().toString());
        return true;
    }

    public static URL recurso(String carpeta, String archivo) {
        URL url = VistaUtil.class.getResource("/" + carpeta + "/" + archivo);
        if (url == null) {
            url = VistaUtil.class.getResource("/resources/" + carpeta + "/" + archivo);
        }
        if (url == null) {
            throw new IllegalStateException("No se encontró el recurso '" + carpeta + "/" + archivo
                    + "'. Verifique que src/resources esté marcado como Resources Root.");
        }
        return url;
    }

    public static FXMLLoader loader(String fxml) {
        return new FXMLLoader(recurso("fxml", fxml));
    }

    public static String hojaEstilos() {
        return recurso("css", CSS).toExternalForm();
    }

    public static void aplicarEstilos(Scene scene) {
        scene.getStylesheets().setAll(hojaEstilos());
    }

    public static void aplicarEstilos(DialogPane pane) {
        try {
            pane.getStylesheets().setAll(hojaEstilos());
            pane.getStyleClass().add("dialogo");
        } catch (IllegalStateException e) {
            // Sin hoja de estilos el diálogo sigue siendo funcional.
        }
    }

    /** Muestra la pantalla de login en el Stage indicado. */
    public static void mostrarLogin(Stage stage) throws IOException {
        Parent root = loader("login.fxml").load();
        cambiarEscena(stage, root, 960, 620, "StorePro POS · Acceso al sistema");
        stage.setResizable(false);
    }

    /** Muestra el dashboard principal en el Stage indicado. */
    public static void mostrarMenu(Stage stage) throws IOException {
        Parent root = loader("menu.fxml").load();
        stage.setResizable(true);
        cambiarEscena(stage, root, 1320, 820, "StorePro POS · Punto de Venta");
        stage.setMinWidth(1150);
        stage.setMinHeight(720);
    }

    private static void cambiarEscena(Stage stage, Parent root, double w, double h, String titulo) {
        Scene scene = new Scene(root, w, h);
        aplicarEstilos(scene);
        stage.setMinWidth(0);
        stage.setMinHeight(0);
        stage.setTitle(titulo);
        stage.setScene(scene);
        stage.sizeToScene();
        stage.centerOnScreen();
        stage.show();
    }
}
