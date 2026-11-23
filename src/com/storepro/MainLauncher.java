package com.storepro;

/**
 * Lanzador para ejecutar desde IntelliJ con JavaFX en el classpath
 * (evita el error "JavaFX runtime components are missing" al no extender Application).
 */
public class MainLauncher {
    public static void main(String[] args) {
        App.main(args);
    }
}
