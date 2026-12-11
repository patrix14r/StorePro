package com.storepro.util;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Diferencias entre sistemas operativos en un solo lugar: atajos de teclado, carpetas
 * del usuario y el comando para abrir un archivo con su programa predeterminado.
 * Sin dependencias de JavaFX, para poder probarlo con cualquier valor de {@code os.name}.
 */
public final class Plataforma {

    /** Familia de sistema operativo. */
    public enum So { MAC, WINDOWS, LINUX }

    private Plataforma() {
    }

    public static So actual() {
        return desde(System.getProperty("os.name", ""));
    }

    /** Clasifica un valor de {@code os.name} ("Mac OS X", "Windows 11", "Linux"…). */
    public static So desde(String osName) {
        String os = osName == null ? "" : osName.toLowerCase(Locale.ROOT);
        if (os.contains("mac") || os.contains("darwin")) {
            return So.MAC;
        }
        if (os.contains("win")) {
            return So.WINDOWS;
        }
        return So.LINUX;
    }

    public static boolean esMac() {
        return actual() == So.MAC;
    }

    public static boolean esWindows() {
        return actual() == So.WINDOWS;
    }

    /**
     * Texto del atajo con la tecla modificadora del sistema: "⌘K" en macOS y "Ctrl K"
     * en Windows y Linux. (El atajo real usa {@code KeyCombination.SHORTCUT_DOWN}, que
     * JavaFX traduce a Cmd o Ctrl según el sistema).
     */
    public static String atajo(String tecla) {
        return atajo(actual(), tecla);
    }

    static String atajo(So so, String tecla) {
        return so == So.MAC ? "⌘" + tecla : "Ctrl " + tecla;
    }

    /**
     * Carpeta inicial para guardar archivos (CSV, boletas): "Documentos" del usuario.
     * En Windows con OneDrive la carpeta suele estar redirigida a {@code %OneDrive%\Documents}.
     * Si no existe ninguna, la carpeta personal.
     */
    public static Path carpetaDocumentos() {
        return carpetaDocumentos(actual(), System.getProperty("user.home"), System.getenv());
    }

    static Path carpetaDocumentos(So so, String home, Map<String, String> entorno) {
        Path personal = Path.of(home == null || home.isBlank() ? "." : home);
        if (so == So.WINDOWS) {
            String oneDrive = entorno.get("OneDrive");
            if (oneDrive != null && !oneDrive.isBlank()) {
                for (String nombre : List.of("Documents", "Documentos")) {
                    Path p = Path.of(oneDrive, nombre);
                    if (p.toFile().isDirectory()) {
                        return p;
                    }
                }
            }
        }
        for (String nombre : List.of("Documents", "Documentos")) {
            Path p = personal.resolve(nombre);
            if (p.toFile().isDirectory()) {
                return p;
            }
        }
        return personal;
    }

    /**
     * Carpeta de configuración del usuario, donde se busca {@code config.properties}
     * cuando StorePro se instala como aplicación:
     * <ul>
     *   <li>macOS: {@code ~/Library/Application Support/StorePro}</li>
     *   <li>Windows: {@code %APPDATA%\StorePro}</li>
     *   <li>Linux: {@code $XDG_CONFIG_HOME/storepro} o {@code ~/.config/storepro}</li>
     * </ul>
     */
    public static Path carpetaConfiguracion() {
        return carpetaConfiguracion(actual(), System.getProperty("user.home"), System.getenv());
    }

    static Path carpetaConfiguracion(So so, String home, Map<String, String> entorno) {
        Path personal = Path.of(home == null || home.isBlank() ? "." : home);
        return switch (so) {
            case MAC -> personal.resolve(Path.of("Library", "Application Support", "StorePro"));
            case WINDOWS -> {
                String appData = entorno.get("APPDATA");
                yield appData == null || appData.isBlank()
                        ? personal.resolve(Path.of("AppData", "Roaming", "StorePro"))
                        : Path.of(appData, "StorePro");
            }
            case LINUX -> {
                String xdg = entorno.get("XDG_CONFIG_HOME");
                yield xdg == null || xdg.isBlank()
                        ? personal.resolve(Path.of(".config", "storepro"))
                        : Path.of(xdg, "storepro");
            }
        };
    }

    /**
     * Comando para abrir un archivo con el programa predeterminado. Recibe la ruta como
     * un argumento aparte (sin pasar por una consola), así que espacios, tildes, eñes y
     * símbolos como {@code &} no necesitan comillas ni escapes:
     * <ul>
     *   <li>macOS: {@code open <ruta>}</li>
     *   <li>Windows: {@code explorer.exe <ruta>} (usa la API Unicode de Windows; no
     *       {@code cmd /c start}, que interpreta {@code & ^ %})</li>
     *   <li>Linux: {@code xdg-open <ruta>}</li>
     * </ul>
     */
    public static List<String> comandoAbrir(So so, Path archivo) {
        String ruta = archivo.toAbsolutePath().normalize().toString();
        return switch (so) {
            case MAC -> List.of("open", ruta);
            case WINDOWS -> List.of("explorer.exe", ruta);
            case LINUX -> List.of("xdg-open", ruta);
        };
    }
}
