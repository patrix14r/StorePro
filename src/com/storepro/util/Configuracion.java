package com.storepro.util;

import com.storepro.model.DatosNegocio;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Configuración externa de la aplicación.
 * <p>
 * Orden de búsqueda de {@code config.properties}:
 * <ol>
 *   <li>Directorio de trabajo (raíz del proyecto al ejecutar desde IntelliJ).</li>
 *   <li>Classpath ({@code /config.properties}).</li>
 *   <li>Valores por defecto de desarrollo local (localhost:3306, root, sin clave).</li>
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
        Path local = Path.of(ARCHIVO);
        if (Files.isRegularFile(local)) {
            try (Reader r = Files.newBufferedReader(local, StandardCharsets.UTF_8)) {
                props.load(r);
                System.out.println("[StorePro] Configuración cargada desde " + local.toAbsolutePath());
                return props;
            } catch (IOException e) {
                System.err.println("[StorePro] No se pudo leer " + local.toAbsolutePath() + ": " + e.getMessage());
            }
        }
        try (InputStream in = Configuracion.class.getResourceAsStream("/" + ARCHIVO)) {
            if (in != null) {
                props.load(in);
                System.out.println("[StorePro] Configuración cargada desde el classpath.");
                return props;
            }
        } catch (IOException e) {
            System.err.println("[StorePro] No se pudo leer config.properties del classpath: " + e.getMessage());
        }
        System.out.println("[StorePro] No se encontró config.properties. Usando valores por defecto de desarrollo "
                + "(localhost:3306, usuario 'root', sin contraseña). Copia config.properties.example a "
                + "config.properties para personalizarlos.");
        return props;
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
