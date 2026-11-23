package com.storepro;

import com.storepro.util.VistaUtil;
import javafx.application.Application;
import javafx.stage.Stage;

/** Punto de entrada JavaFX: muestra la pantalla de acceso. */
public class App extends Application {

    @Override
    public void start(Stage stage) throws Exception {
        VistaUtil.mostrarLogin(stage);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
