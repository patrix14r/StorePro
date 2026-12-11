package com.storepro.util;

import com.storepro.model.DatosNegocio;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Configuración externa de la aplicación.
 * <p>
 * Orden de búsqueda de {@code config.properties} (siempre leído en UTF-8):
 * <ol>
 *   <li>Ruta indicada con {@code -Dstorepro.config=/ruta/config.properties}.</li>
 *   <li>Directorio de trabajo (raíz del proyecto al ejecutar desde IntelliJ).</li>
 *   <li>Carpeta de configuración del usuario ({@link Plataforma#carpetaConfiguracion()}):
 *       {@code ~/Library/Application Support/StorePro} en macOS y {@code %APPDATA%\StorePro}
 *       en Windows. Es la que usa la app instalada (.dmg / .exe), cuyo directorio de trabajo
 *       no es predecible.</li>
 *   <li>Classpath ({@code /config.properties}).</li>
 *   <li>Valores por defecto de desarrollo local (localhost:3306, root, sin clave). En ese
 *       caso se deja una plantilla en la carpeta del usuario para que sea fácil editarla.</li>
 * </ol>
 * El archivo real está ignorado en Git; usa {@code config.properties.example} como plantilla.
 */
public final class Configuracion {

    public static final String DB_URL = "db.url";
    public static final String DB_USER = "db.user";
    public static final String DB_PASSWORD = "db.password";
    public static final String RECOVERY_PIN = "app.recovery.pin";
    public static final String STOCK_MINIMO = "app.stock.minimo";
    public static final String NEGOCIO_NOMBRE = "negocio.nombre";
    public static final String NEGOCIO_RUC = "negocio.ruc";
    public static final String NEGOCIO_DIRECCION = "negocio.direccion";
    public static final String NEGOCIO_TELEFONO = "negocio.telefono";
    public static final String NEGOCIO_TITULO = "negocio.comprobante.titulo";
    public static final String NEGOCIO_PIE = "negocio.comprobante.pie";
    /** Separador de columnas del CSV: {@code auto} (según la región del equipo), {@code ;} o {@code ,}. */
    public static final String CSV_SEPARADOR = "csv.separador";

    private static final String ARCHIVO = "config.properties";
    private static Path origen;
    private static final Properties PROPS = cargar();

    private Configuracion() {
    }

    private static Properties cargar() {
        Properties defaults = new Properties();
        defaults.setProperty(DB_URL, "jdbc:mysql://localhost:3306/storepro_db"
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=America/Lima");
        defaults.setProperty(DB_USER, "root");
        defaults.setProperty(DB_PASSWORD, "");
        defaults.setProperty(RECOVERY_PIN, "");
        defaults.setProperty(STOCK_MINIMO, "10");
        defaults.setProperty(NEGOCIO_NOMBRE, "StorePro POS");
        defaults.setProperty(NEGOCIO_TITULO, "TICKET DE VENTA");
        defaults.setProperty(NEGOCIO_PIE, "Gracias por su compra");
        defaults.setProperty(CSV_SEPARADOR, "auto");

        Properties props = new Properties(defaults);
        for (Path candidato : candidatos()) {
            if (Files.isRegularFile(candidato)) {
                try (Reader r = Files.newBufferedReader(candidato, StandardCharsets.UTF_8)) {
                    props.load(r);
                    origen = candidato.toAbsolutePath().normalize();
                    System.out.println("[StorePro] Configuración cargada desde " + origen);
                    return props;
                } catch (IOException | IllegalArgumentException e) {
                    System.err.println("[StorePro] No se pudo leer " + candidato.toAbsolutePath() + ": "
                            + e.getMessage());
                }
            }
        }
        try (InputStream in = Configuracion.class.getResourceAsStream("/" + ARCHIVO)) {
            if (in != null) {
                // Properties.load(InputStream) usa ISO-8859-1: con un Reader UTF-8 las tildes
                // y la ñ del nombre del negocio salen bien también desde el classpath.
                try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                    props.load(r);
                }
                System.out.println("[StorePro] Configuración cargada desde el classpath.");
                return props;
            }
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("[StorePro] No se pudo leer config.properties del classpath: " + e.getMessage());
        }
        Path plantilla = crearPlantillaUsuario();
        System.out.println("[StorePro] No se encontró config.properties. Usando valores por defecto de desarrollo "
                + "(localhost:3306, usuario 'root', sin contraseña)."
                + (plantilla == null ? " Copia config.properties.example a config.properties para personalizarlos."
                : " Se creó una plantilla para editar en " + plantilla));
        return props;
    }

    /** Rutas donde se busca {@code config.properties}, en orden de prioridad. */
    static List<Path> candidatos() {
        List<Path> rutas = new ArrayList<>();
        String explicita = System.getProperty("storepro.config", "").trim();
        if (!explicita.isEmpty()) {
            rutas.add(Path.of(explicita));
        }
        rutas.add(Path.of(ARCHIVO));
        rutas.add(archivoUsuario());
        return rutas;
    }

    /** {@code config.properties} en la carpeta de configuración del usuario. */
    public static Path archivoUsuario() {
        return Plataforma.carpetaConfiguracion().resolve(ARCHIVO);
    }

    /**
     * Archivo del que se leyó la configuración, o {@code null} si se usan los valores por
     * defecto (o el classpath).
     */
    public static Path origen() {
        return origen;
    }

    /**
     * Si la app instalada arranca sin configuración, copia la plantilla incluida en el
     * paquete ({@code /config.properties.example}) a la carpeta del usuario para que el
     * dueño solo tenga que completarla. No sobrescribe nada.
     *
     * @return la ruta creada, o {@code null} si no se creó
     */
    private static Path crearPlantillaUsuario() {
        Path destino = archivoUsuario();
        try (InputStream in = Configuracion.class.getResourceAsStream("/config.properties.example")) {
            if (in == null || Files.exists(destino)) {
                return null;
            }
            Files.createDirectories(destino.getParent());
            Files.copy(in, destino);
            return destino;
        } catch (IOException | SecurityException e) {
            System.err.println("[StorePro] No se pudo crear la plantilla en " + destino + ": " + e.getMessage());
            return null;
        }
    }

    public static String get(String clave) {
        String valor = PROPS.getProperty(clave);
        return valor == null ? "" : valor.trim();
    }

    public static int getInt(String clave, int porDefecto) {
        try {
            return Integer.parseInt(get(clave));
        } catch (NumberFormatException e) {
            return porDefecto;
        }
    }

    /** Datos del negocio para el encabezado y el pie de la boleta. */
    public static DatosNegocio negocio() {
        return new DatosNegocio(get(NEGOCIO_NOMBRE), get(NEGOCIO_RUC), get(NEGOCIO_DIRECCION),
                get(NEGOCIO_TELEFONO), get(NEGOCIO_TITULO), get(NEGOCIO_PIE));
    }
}
