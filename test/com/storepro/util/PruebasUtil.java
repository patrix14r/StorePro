package com.storepro.util;

import com.storepro.model.Comprobante;
import com.storepro.model.DatosNegocio;
import com.storepro.model.DetalleVenta;
import com.storepro.model.EstadoVenta;
import com.storepro.model.Venta;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static com.storepro.Prueba.check;
import static com.storepro.Prueba.seccion;

public final class PruebasUtil {

    private static final String[] XSS = {
            "<script>alert('x')</script>",
            "\"><img src=x onerror=alert(1)>",
            "</div><svg/onload=alert`1`>",
            "<a href=\"javascript:alert(1)\">clic</a>",
            "Bodega & Hijos \u0007\u0000",
    };

    public static void ejecutar(Path tmp) throws Exception {
        xssTicket();
        csv(tmp);
        plataforma(tmp);
        password();
        validacion();
    }

    static void xssTicket() {
        seccion("XSS en la boleta HTML (TicketUtil)");
        for (String p : XSS) {
            String e = TicketUtil.esc(p);
            check("esc() neutraliza: " + p.replaceAll("\\p{Cntrl}", "?"),
                    !e.contains("<") && !e.contains(">") && !e.contains("\"") && !e.contains("'")
                            && !e.contains("`") && !e.contains("\u0007") && !e.contains("\u0000"));
        }
        Venta v = new Venta(123, 2, XSS[0], 10.0);
        v.setCajero(XSS[1]);
        v.setCliente(XSS[2]);
        v.setDocumentoCliente("<b>45879632</b>");
        v.setEstado(EstadoVenta.ANULADA);
        v.setAnuladaEn(XSS[3]);
        DetalleVenta d = new DetalleVenta(100, XSS[1] + " producto", 2, 5.0);
        Comprobante c = new Comprobante(v, List.of(d), 20.0, 10.0);
        DatosNegocio n = new DatosNegocio(XSS[0], "<i>10456789012</i>", XSS[2], XSS[3], XSS[1], XSS[4]);
        String html = TicketUtil.html(c, n);
        String cuerpo = html.substring(html.indexOf("<body>"));
        check("HTML sin <script> inyectado", !html.contains("<script>"));
        check("HTML sin <img> ni <svg> inyectados", !html.contains("<img") && !html.contains("<svg"));
        check("HTML sin atributos de evento inyectados (onerror/onload)",
                !html.matches("(?s).*<[^>]*\\son(error|load)=.*"));
        check("HTML sin enlace javascript: activo", !html.contains("href=\"javascript:"));
        check("Nombre del negocio escapado en <title>", html.contains("<title>TICKET") || html.contains("&lt;script&gt;"));
        check("Los textos se muestran escapados (&lt;script&gt;)", cuerpo.contains("&lt;script&gt;"));
        check("Único <script>-like permitido: el botón Imprimir (onclick propio)",
                html.split("onclick=").length == 2);
        check("Documento del cliente escapado", cuerpo.contains("&lt;b&gt;45879632&lt;/b&gt;"));
        check("Carácter de control descartado", !html.contains("\u0007"));
    }

    static void csv(Path tmp) throws Exception {
        seccion("Inyección CSV y codificación (CsvUtil)");
        CsvUtil.Dialecto coma = new CsvUtil.Dialecto(',', '.');
        CsvUtil.Dialecto pyc = new CsvUtil.Dialecto(';', ',');
        String[] peligrosos = {"=1+1", "+1", "-1", "@SUM(A1:A9)", "\t=1", "\r=1", "  =cmd|' /C calc'!A0",
                "\uFF1D1+1", "\uFF0B1", "\u00A0=HYPERLINK(\"http://x\")", "=HYPERLINK(\"http://evil\",\"clic\")"};
        for (String p : peligrosos) {
            String celda = CsvUtil.celda(p, coma);
            String sinComillas = celda.startsWith("\"") ? celda.substring(1) : celda;
            check("Fórmula neutralizada: " + p.replace("\t", "\\t").replace("\r", "\\r"),
                    sinComillas.startsWith("'"));
        }
        check("Texto normal intacto", CsvUtil.celda("Gaseosa Inca Kola", coma).equals("Gaseosa Inca Kola"));
        check("Guion interno no se altera", CsvUtil.celda("Coca-Cola", coma).equals("Coca-Cola"));
        check("Separador dentro del texto → comillas", CsvUtil.celda("Arroz; 1kg", pyc).equals("\"Arroz; 1kg\""));
        check("Comillas duplicadas", CsvUtil.celda("Dice \"hola\"", coma).equals("\"Dice \"\"hola\"\"\""));
        check("Salto de línea → comillas", CsvUtil.celda("a\nb", coma).startsWith("\""));
        check("DNI con cero inicial como texto =\"0…\"", CsvUtil.celda(new CsvUtil.Id("01234567"), coma)
                .equals("\"=\"\"01234567\"\"\""));
        check("Id no numérico pasa por la neutralización", CsvUtil.celda(new CsvUtil.Id("=evil()"), coma)
                .startsWith("'"));
        check("Número negativo sigue siendo número", CsvUtil.celda(-5.5, coma).equals("-5.50"));
        check("Decimal con coma en dialecto ;", CsvUtil.celda(1234.5, pyc).equals("1234,50"));
        check("NaN/Infinito → celda vacía", CsvUtil.celda(Double.NaN, coma).isEmpty()
                && CsvUtil.celda(Double.POSITIVE_INFINITY, coma).isEmpty());

        List<List<?>> filas = List.of(List.of("Producto", "Precio (S/)"),
                Arrays.asList("Azúcar Rubia Cartavio ñ", 3.8), Arrays.asList("=1+1", null));
        String contenido = CsvUtil.contenido(filas, pyc);
        Path carpeta = tmp.resolve("Exportación con espacios ñandú");
        Files.createDirectories(carpeta);
        Path archivo = TicketUtil.conExtension(carpeta.resolve("inventario 2026 (copia)"), ".csv");
        Files.writeString(archivo, contenido, StandardCharsets.UTF_8);
        byte[] bytes = Files.readAllBytes(archivo);
        check("Archivo con BOM UTF-8 (EF BB BF)", bytes.length > 3 && (bytes[0] & 0xFF) == 0xEF
                && (bytes[1] & 0xFF) == 0xBB && (bytes[2] & 0xFF) == 0xBF);
        String leido = new String(bytes, StandardCharsets.UTF_8);
        check("Tildes y ñ se conservan en UTF-8", leido.contains("Azúcar Rubia Cartavio ñ"));
        check("Fin de línea CRLF (Excel en Windows)", leido.contains("\r\n"));
        check("Extensión .csv añadida en ruta con espacios y tildes",
                archivo.getFileName().toString().equals("inventario 2026 (copia).csv") && Files.exists(archivo));
    }

    static void plataforma(Path tmp) throws Exception {
        seccion("Compatibilidad Windows / macOS (Plataforma, rutas)");
        check("os.name 'Mac OS X' → MAC", Plataforma.desde("Mac OS X") == Plataforma.So.MAC);
        check("os.name 'Windows 11' → WINDOWS", Plataforma.desde("Windows 11") == Plataforma.So.WINDOWS);
        check("os.name 'Linux' → LINUX", Plataforma.desde("Linux") == Plataforma.So.LINUX);
        check("Atajo macOS = ⌘K", Plataforma.atajo(Plataforma.So.MAC, "K").equals("\u2318K"));
        check("Atajo Windows = Ctrl K", Plataforma.atajo(Plataforma.So.WINDOWS, "K").equals("Ctrl K"));
        check("Equipo actual (macOS) muestra ⌘K", Plataforma.atajo("K").equals("\u2318K"));

        Path boleta = tmp.resolve("Mis Documentos José ñandú").resolve("boleta 000123 & copia (1).html");
        Files.createDirectories(boleta.getParent());
        Files.writeString(boleta, "<p>ok</p>", StandardCharsets.UTF_8);
        List<String> mac = Plataforma.comandoAbrir(Plataforma.So.MAC, boleta);
        List<String> win = Plataforma.comandoAbrir(Plataforma.So.WINDOWS, boleta);
        check("macOS: open + ruta como argumento único", mac.size() == 2 && mac.get(0).equals("open")
                && Files.exists(Path.of(mac.get(1))));
        check("Windows: explorer.exe + ruta sin pasar por cmd (sin escapes de & ^ %)",
                win.size() == 2 && win.get(0).equals("explorer.exe") && win.get(1).contains("& copia"));
        check("La ruta conserva espacios, tildes y ñ", mac.get(1).contains("Mis Documentos José ñandú"));
        check("URI de respaldo codifica espacios y tildes (HostServices)",
                boleta.toUri().toString().contains("%20") && boleta.toUri().toString().startsWith("file:"));

        Path winCfg = Plataforma.carpetaConfiguracion(Plataforma.So.WINDOWS, "C:\\Users\\José",
                Map.of("APPDATA", "C:\\Users\\José\\AppData\\Roaming"));
        check("Windows: config en %APPDATA%\\StorePro", winCfg.toString().endsWith("StorePro")
                && winCfg.toString().contains("AppData"));
        Path macCfg = Plataforma.carpetaConfiguracion(Plataforma.So.MAC, "/Users/jose", Map.of());
        check("macOS: config en ~/Library/Application Support/StorePro",
                macCfg.equals(Path.of("/Users/jose", "Library", "Application Support", "StorePro")));
        Path linCfg = Plataforma.carpetaConfiguracion(Plataforma.So.LINUX, "/home/jose", Map.of());
        check("Linux: config en ~/.config/storepro", linCfg.equals(Path.of("/home/jose/.config/storepro")));
        Path docs = Plataforma.carpetaDocumentos(Plataforma.So.MAC, tmp.toString(), Map.of());
        check("Sin carpeta Documents → carpeta personal", docs.equals(tmp));
        Files.createDirectories(tmp.resolve("Documentos"));
        check("Carpeta 'Documentos' en español se reconoce",
                Plataforma.carpetaDocumentos(Plataforma.So.WINDOWS, tmp.toString(), Map.of())
                        .equals(tmp.resolve("Documentos")));
        check("Configuración: -Dstorepro.config tiene prioridad",
                Configuracion.candidatos().get(0).equals(Path.of(System.getProperty("storepro.config"))));
        check("Configuración leída en UTF-8 (tildes en negocio.nombre)",
                Configuracion.get(Configuracion.NEGOCIO_NOMBRE).equals("Bodega Ñandú & Hijos"));
        check("Configuración: carpeta de usuario es candidata",
                Configuracion.candidatos().contains(Configuracion.archivoUsuario()));
        int separadores = 0;
        for (Path f : List.of(Path.of("src/com/storepro"))) {
            try (var s = Files.walk(f)) {
                for (Path j : s.filter(x -> x.toString().endsWith(".java")).toList()) {
                    String t = Files.readString(j, StandardCharsets.UTF_8);
                    if (t.matches("(?s).*(\"[A-Za-z]:\\\\\\\\|File\\.separator|new File\\(\"[^\"]*[/\\\\]).*")) {
                        separadores++;
                        System.out.println("         ruta fija en " + j);
                    }
                }
            }
        }
        check("Sin rutas de archivo con separadores fijos en src/", separadores == 0);
    }

    static void password() {
        seccion("Contraseñas (PasswordUtil PBKDF2)");
        String h1 = PasswordUtil.hash("admin123");
        String h2 = PasswordUtil.hash("admin123");
        check("Formato pbkdf2_sha256$120000$sal$hash", h1.matches("pbkdf2_sha256\\$120000\\$[A-Za-z0-9+/=]+\\$[A-Za-z0-9+/=]+"));
        check("Sal aleatoria: dos hashes distintos", !h1.equals(h2));
        check("Verifica la clave correcta", PasswordUtil.verificar("admin123", h1));
        check("Rechaza la clave incorrecta", !PasswordUtil.verificar("admin124", h1));
        String[] p = h1.split("\\$");
        check("Rechaza hash alterado", !PasswordUtil.verificar("admin123", p[0] + "$" + p[1] + "$" + p[2] + "$AAAA" + p[3].substring(4)));
        check("Rechaza hash malformado", !PasswordUtil.verificar("x", "pbkdf2_sha256$abc$$"));
        check("Rechaza iteraciones negativas", !PasswordUtil.verificar("x", "pbkdf2_sha256$-1$AAAA$AAAA"));
        check("Null seguro", !PasswordUtil.verificar(null, h1) && !PasswordUtil.verificar("x", null));
    }

    static void validacion() {
        seccion("Entradas extremas (Validacion)");
        check("NaN no es precio válido", !Validacion.esPrecioValido(Double.NaN));
        check("Infinito no es precio válido", !Validacion.esPrecioValido(Double.POSITIVE_INFINITY));
        check("0.004 (redondea a 0.00) no es válido", !Validacion.esPrecioValido(0.004));
        check("0.005 (redondea a 0.01) es válido", Validacion.esPrecioValido(0.005));
        check("Precio enorme 1e12 rechazado", !Validacion.esPrecioValido(1e12));
        check("Máximo 9,999,999.99 aceptado", Validacion.esPrecioValido(9_999_999.99));
        check("Negativo rechazado", !Validacion.esPrecioValido(-1));
        boolean lanza;
        try { Validacion.redondear(Double.NaN); lanza = false; } catch (IllegalArgumentException e) { lanza = true; }
        check("redondear(NaN) lanza en vez de propagar basura", lanza);
        check("Redondeo HALF_UP 2.675 → 2.68", Validacion.redondear(2.675) == 2.68);
        check("Texto con 10 000 espacios se normaliza", Validacion.normalizarEspacios(" a" + " ".repeat(10_000) + "b ").equals("a b"));
    }
}
