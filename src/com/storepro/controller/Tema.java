package com.storepro.controller;

import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.ListChangeListener;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Window;

import java.util.prefs.Preferences;

/**
 * Servicio centralizado de tema (claro / oscuro) que cambia en tiempo real.
 * <p>
 * Todos los colores de {@code storepro.css} son <i>looked-up colors</i> definidos en
 * {@code .root} y {@code .dialog-pane}; el modo oscuro solo redefine esos tokens bajo la
 * clase {@code tema-oscuro}. Este servicio pone o quita esa clase en la raíz de cada
 * ventana abierta (incluidos diálogos de {@code AlertaUtil} y popups), así que ningún
 * controlador decide colores por su cuenta. La preferencia se recuerda entre sesiones.
 */
public final class Tema {

    public enum Modo { CLARO, OSCURO }

    private static final String CLASE_OSCURO = "tema-oscuro";
    private static final String CLAVE_PREFERENCIA = "tema";
    private static final Preferences PREFERENCIAS = Preferences.userNodeForPackage(Tema.class);

    private static final ReadOnlyObjectWrapper<Modo> MODO = new ReadOnlyObjectWrapper<>(leerPreferencia());
    private static boolean seguimientoInstalado;

    private Tema() {
    }

    public static ReadOnlyObjectProperty<Modo> modoProperty() {
        return MODO.getReadOnlyProperty();
    }

    public static boolean esOscuro() {
        return MODO.get() == Modo.OSCURO;
    }

    /** Cambia el tema de toda la aplicación sin reiniciar y lo guarda como preferencia. */
    public static void establecer(Modo modo) {
        if (modo == null || modo == MODO.get()) {
            return;
        }
        MODO.set(modo);
        PREFERENCIAS.put(CLAVE_PREFERENCIA, modo.name());
        for (Window w : Window.getWindows()) {
            aplicar(w);
        }
    }

    /**
     * Aplica el tema actual a la raíz de una vista que aún puede no estar en escena
     * (se llama desde el {@code initialize()} de Login y Menú) y activa el seguimiento
     * de ventanas nuevas para que los diálogos y popups abran ya con el tema correcto.
     */
    public static void aplicar(Parent raiz) {
        instalarSeguimiento();
        marcar(raiz);
    }

    private static void instalarSeguimiento() {
        if (seguimientoInstalado) {
            return;
        }
        seguimientoInstalado = true;
        Window.getWindows().addListener((ListChangeListener<Window>) cambio -> {
            while (cambio.next()) {
                cambio.getAddedSubList().forEach(Tema::aplicar);
            }
        });
    }

    private static void aplicar(Window ventana) {
        Scene escena = ventana.getScene();
        if (escena == null || escena.getRoot() == null) {
            return;
        }
        marcar(escena.getRoot());
        // Los diálogos tienen su propia hoja de estilos en el DialogPane.
        escena.getRoot().lookupAll(".dialog-pane").forEach(Tema::marcar);
    }

    private static void marcar(Node nodo) {
        if (esOscuro()) {
            if (!nodo.getStyleClass().contains(CLASE_OSCURO)) {
                nodo.getStyleClass().add(CLASE_OSCURO);
            }
        } else {
            nodo.getStyleClass().remove(CLASE_OSCURO);
        }
    }

    private static Modo leerPreferencia() {
        try {
            return Modo.valueOf(PREFERENCIAS.get(CLAVE_PREFERENCIA, Modo.CLARO.name()));
        } catch (IllegalArgumentException e) {
            return Modo.CLARO;
        }
    }
}
