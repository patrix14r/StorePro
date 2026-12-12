package com.storepro;

import java.util.ArrayList;
import java.util.List;

/** Mini arnés de pruebas (sin JUnit): cuenta aciertos y fallos por sección. */
public final class Prueba {
    private static int ok;
    private static final List<String> FALLOS = new ArrayList<>();
    private static String seccion = "";

    private Prueba() {}

    public static void seccion(String nombre) {
        seccion = nombre;
        System.out.println("\n## " + nombre);
    }

    public static void check(String nombre, boolean condicion) {
        if (condicion) {
            ok++;
            System.out.println("  [OK]   " + nombre);
        } else {
            FALLOS.add(seccion + " :: " + nombre);
            System.out.println("  [FALLA] " + nombre);
        }
    }

    public interface Accion { void ejecutar() throws Exception; }

    /** La acción debe lanzar una excepción cuyo mensaje contenga {@code fragmento}. */
    public static void lanza(String nombre, String fragmento, Accion a) {
        try {
            a.ejecutar();
            check(nombre + " (no lanzó)", false);
        } catch (Exception e) {
            boolean coincide = fragmento == null || (e.getMessage() != null && e.getMessage().contains(fragmento));
            if (!coincide) {
                System.out.println("         mensaje: " + e.getMessage());
            }
            check(nombre, coincide);
        }
    }

    public static int resumen() {
        System.out.println("\n==============================");
        System.out.println("Pruebas OK: " + ok + " · Fallos: " + FALLOS.size());
        FALLOS.forEach(f -> System.out.println("  FALLO: " + f));
        return FALLOS.size();
    }
}
