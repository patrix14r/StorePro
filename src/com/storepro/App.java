package com.storepro;

import com.storepro.util.VistaUtil;
import javafx.application.Application;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.util.Locale;

/** Punto de entrada JavaFX: muestra la pantalla de acceso. */
public class App extends Application {

    /** Ícono oficial (PNG de 1024 px) en {@code src/resources/images}. */
    private static final String ICONO = "storepro-icon.png";
    /** Tamaños que usan la barra de título, la barra de tareas y Alt+Tab. */
    private static final int[] TAMANOS_ICONO = {16, 24, 32, 48, 64, 128, 256};

    @Override
    public void start(Stage stage) throws Exception {
        // Calendarios (DatePicker) en español: meses y días según es-PE. Los montos no se
        // ven afectados porque Formato y los String.format usan su Locale explícito.
        Locale.setDefault(Locale.Category.FORMAT, Locale.forLanguageTag("es-PE"));
        // Para abrir comprobantes guardados (HTML) con el navegador del sistema.
        VistaUtil.setServicios(getHostServices());
        cargarIcono(stage);
        VistaUtil.mostrarLogin(stage);
    }

    /**
     * Pone el ícono de StorePro en la ventana principal (login y dashboard comparten el
     * mismo Stage). Se cargan varios tamaños ya escalados para que el sistema elija el más
     * nítido. Si el recurso falta, la aplicación arranca igual con el ícono por defecto.
     */
    private static void cargarIcono(Stage stage) {
        try {
            String url = VistaUtil.recurso("images", ICONO).toExternalForm();
            for (int lado : TAMANOS_ICONO) {
                stage.getIcons().add(new Image(url, lado, lado, true, true));
            }
        } catch (IllegalStateException e) {
            System.err.println("[StorePro] No se pudo cargar el ícono de la ventana: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
