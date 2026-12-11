package com.storepro;

import com.storepro.util.VistaUtil;
import javafx.application.Application;
import javafx.stage.Stage;

import java.util.Locale;

/** Punto de entrada JavaFX: muestra la pantalla de acceso. */
public class App extends Application {

    @Override
    public void start(Stage stage) throws Exception {
        // Calendarios (DatePicker) en español: meses y días según es-PE. Los montos no se
        // ven afectados porque Formato y los String.format usan su Locale explícito.
        Locale.setDefault(Locale.Category.FORMAT, Locale.forLanguageTag("es-PE"));
        // Para abrir comprobantes guardados (HTML) con el navegador del sistema.
        VistaUtil.setServicios(getHostServices());
        VistaUtil.mostrarLogin(stage);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
