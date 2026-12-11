package com.storepro.util;

import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Exportación a CSV pensada para abrirse con doble clic en Excel en español.
 * <ul>
 *   <li><b>UTF-8 con BOM:</b> Excel reconoce la codificación y muestra bien tildes, ñ y "S/".</li>
 *   <li><b>Separador:</b> el de la región del equipo, como hace Excel (coma decimal → columnas
 *       con {@code ;}; punto decimal → columnas con {@code ,}). Se puede fijar con
 *       {@code csv.separador} en {@code config.properties}.</li>
 *   <li><b>Números</b> sin separador de miles y con el decimal que corresponde al separador,
 *       para que Excel los sume. La moneda va en el encabezado: "Total (S/)".</li>
 *   <li><b>Fechas</b> en formato ISO ({@code 2026-12-11 14:30}), que Excel interpreta bien en
 *       cualquier región (dd/MM podría leerse como MM/dd).</li>
 *   <li><b>Códigos y documentos</b> ({@link Id}) se escriben como texto para que Excel no
 *       borre los ceros iniciales de un DNI ni muestre un código de barras como 7,75E+12.</li>
 *   <li><b>Seguridad:</b> un texto cuyo primer carácter visible es {@code = + - @} (o su
 *       variante de ancho completo), o que empieza con tabulador o retorno, se antepone con
 *       un apóstrofo para que Excel o LibreOffice no lo ejecuten como fórmula (inyección de CSV).</li>
 * </ul>
 */
public final class CsvUtil {

    private static final char BOM = '\uFEFF';
    private static final String FIN_LINEA = "\r\n";
    /** Fechas en ISO (2026-12-11 14:30): Excel las reconoce igual en cualquier región. */
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private CsvUtil() {
    }

    /** Código o documento que debe conservarse tal cual (ceros iniciales, 13 dígitos). */
    public record Id(String valor) {
    }

    /** Dialecto de las columnas: separador de columnas y separador decimal. */
    public record Dialecto(char separador, char decimal) {

        /** Lee {@code csv.separador} ({@code auto}, {@code ;} o {@code ,}). */
        public static Dialecto configurado() {
            return desde(Configuracion.get(Configuracion.CSV_SEPARADOR), regionDelEquipo());
        }

        static Dialecto desde(String configurado, Locale region) {
            String valor = configurado == null ? "" : configurado.trim();
            if (valor.equals(";")) {
                return new Dialecto(';', ',');
            }
            if (valor.equals(",")) {
                return new Dialecto(',', '.');
            }
            char decimal = DecimalFormatSymbols.getInstance(region).getDecimalSeparator();
            return decimal == ',' ? new Dialecto(';', ',') : new Dialecto(',', '.');
        }

        /**
         * Región del sistema operativo. No se usa {@code Locale.getDefault(FORMAT)} porque
         * {@code App} la fija en es-PE para los calendarios.
         */
        private static Locale regionDelEquipo() {
            String idioma = System.getProperty("user.language", "es");
            String pais = System.getProperty("user.country", "");
            return pais.isBlank() ? Locale.of(idioma) : Locale.of(idioma, pais);
        }
    }

    /**
     * Arma el contenido completo del archivo (con BOM). Cada fila es una lista de celdas:
     * {@link Number} se escribe como número, {@link Id} como texto literal, las fechas en ISO, {@code null}
     * como celda vacía y cualquier otro valor con su {@code toString()}.
     */
    public static String contenido(List<? extends List<?>> filas, Dialecto formato) {
        StringBuilder sb = new StringBuilder(4096).append(BOM);
        for (List<?> fila : filas) {
            for (int i = 0; i < fila.size(); i++) {
                if (i > 0) {
                    sb.append(formato.separador());
                }
                sb.append(celda(fila.get(i), formato));
            }
            sb.append(FIN_LINEA);
        }
        return sb.toString();
    }

    static String celda(Object valor, Dialecto formato) {
        return switch (valor) {
            case null -> "";
            case Integer n -> String.valueOf(n);
            case Long n -> String.valueOf(n);
            case Number n when !Double.isFinite(n.doubleValue()) -> "";
            case Number n -> decimal(n.doubleValue(), formato);
            case Id id -> identificador(id.valor(), formato);
            case LocalDateTime t -> t.format(FECHA_HORA);
            case LocalDate d -> d.toString();
            default -> texto(valor.toString(), formato);
        };
    }

    private static String decimal(double valor, Dialecto formato) {
        String s = String.format(Locale.ROOT, "%.2f", valor);
        return formato.decimal() == ',' ? s.replace('.', ',') : s;
    }

    /** Solo dígitos → {@code ="00123"} (Excel lo muestra como texto); otro valor → texto normal. */
    private static String identificador(String valor, Dialecto formato) {
        if (valor == null || valor.isBlank()) {
            return "";
        }
        String v = valor.trim();
        return v.matches("\\d{1,30}") ? comillas("=\"" + v + "\"") : texto(v, formato);
    }

    /** Caracteres con los que una hoja de cálculo empieza una fórmula (incluye ancho completo). */
    private static final String INICIO_FORMULA = "=+-@\uFF1D\uFF0B\uFF0D\uFF20";

    /**
     * ¿El texto podría interpretarse como fórmula? Se mira el primer carácter visible,
     * porque algunas hojas de cálculo recortan los espacios iniciales al importar.
     */
    static boolean pareceFormula(String v) {
        if (v.isEmpty()) {
            return false;
        }
        char primero = v.charAt(0);
        if (primero == '\t' || primero == '\r' || primero == '\n') {
            return true;
        }
        for (int i = 0; i < v.length(); i++) {
            char c = v.charAt(i);
            if (!Character.isWhitespace(c) && !Character.isSpaceChar(c)) {
                return INICIO_FORMULA.indexOf(c) >= 0;
            }
        }
        return false;
    }

    private static String texto(String valor, Dialecto formato) {
        String v = valor;
        if (pareceFormula(v)) {
            v = "'" + v;
        }
        boolean requiereComillas = v.indexOf(formato.separador()) >= 0 || v.indexOf('"') >= 0
                || v.indexOf('\n') >= 0 || v.indexOf('\r') >= 0
                || (!v.isEmpty() && (Character.isWhitespace(v.charAt(0))
                || Character.isWhitespace(v.charAt(v.length() - 1))));
        return requiereComillas ? comillas(v) : v;
    }

    private static String comillas(String v) {
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    /** Nombre de archivo con la fecha de hoy: {@code inventario-2026-12-11.csv}. */
    public static String nombreConFecha(String base) {
        return base + "-" + LocalDate.now() + ".csv";
    }

    /**
     * Pide dónde guardar (diálogo anclado a la ventana dueña) y escribe el CSV.
     *
     * @return la ruta guardada, o {@code null} si el usuario canceló o hubo un error
     *         (el error ya se informó con {@link AlertaUtil})
     */
    public static Path guardar(Window dueno, String titulo, String nombreSugerido, List<? extends List<?>> filas) {
        FileChooser fc = new FileChooser();
        fc.setTitle(titulo);
        fc.setInitialFileName(nombreSugerido);
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV para Excel (*.csv)", "*.csv"));
        Path documentos = Plataforma.carpetaDocumentos();
        if (Files.isDirectory(documentos)) {
            fc.setInitialDirectory(documentos.toFile());
        }
        File elegido = fc.showSaveDialog(dueno);
        if (elegido == null) {
            return null;
        }
        Path destino = TicketUtil.conExtension(elegido.toPath(), ".csv");
        try {
            Files.writeString(destino, contenido(filas, Dialecto.configurado()), StandardCharsets.UTF_8);
            return destino;
        } catch (IOException | SecurityException e) {
            AlertaUtil.error("No se pudo exportar", "No se pudo guardar el archivo en\n" + destino
                    + "\n\nSi lo tiene abierto en Excel, ciérrelo e intente de nuevo.\nDetalle: " + e.getMessage());
            return null;
        }
    }

    /** Aviso final con la ruta y la opción de abrir el archivo en Excel. */
    public static void avisarGuardado(Path destino, String detalle) {
        if (destino == null) {
            return;
        }
        if (AlertaUtil.confirmar("Exportación lista", detalle + "\nArchivo: " + destino
                + "\n\n¿Desea abrirlo ahora?") && !VistaUtil.abrirDocumento(destino)) {
            AlertaUtil.advertencia("Exportación lista", "No se pudo abrir el archivo automáticamente. "
                    + "Ábralo desde la carpeta donde lo guardó.");
        }
    }
}
