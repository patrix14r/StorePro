package com.storepro.util;

import com.storepro.model.Comprobante;
import com.storepro.model.DatosNegocio;
import com.storepro.model.DetalleVenta;
import com.storepro.model.Venta;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.print.PageLayout;
import javafx.print.Printer;
import javafx.print.PrinterJob;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Boleta (ticket) de una venta: impresión nativa con {@link PrinterJob} de JavaFX, sin
 * librerías externas, y copia en HTML imprimible para equipos sin impresora.
 * <p>
 * El contenido se arma una sola vez como una lista de {@link Linea}s y se dibuja de dos
 * formas: como nodos de JavaFX para la impresora y como HTML para guardar. Así el papel
 * y el archivo siempre dicen lo mismo.
 * <ul>
 *   <li><b>Impresora térmica de 80 mm:</b> el ticket mide 72 mm de ancho (el área
 *       imprimible del rollo).</li>
 *   <li><b>Impresora normal (A4 o carta):</b> el ticket se imprime con el mismo ancho,
 *       arriba a la izquierda, y si es muy largo continúa en otra hoja sin cortar filas.</li>
 * </ul>
 * El papel siempre es blanco con tinta negra, sin importar el tema de la aplicación.
 */
public final class TicketUtil {

    /** Ancho imprimible de un rollo de 80 mm (72 mm) en puntos de impresión (1/72 de pulgada). */
    public static final double ANCHO_80MM = 72 / 25.4 * 72;

    private static final double CUERPO = 8.5;
    private static final String DOCUMENTO_PUBLICO_GENERAL = "00000000";

    private TicketUtil() {
    }

    // ════════════════════════════════════════════════════════════
    //  CONTENIDO (común a la impresión y al HTML)
    // ════════════════════════════════════════════════════════════

    /** Tipo de línea del ticket; cada uno se dibuja igual en papel y en HTML. */
    enum Estilo { NEGOCIO, CENTRO, TITULO, AVISO, TEXTO, PRODUCTO, ENCABEZADO, IMPORTE, TOTAL, SEPARADOR }

    /** Una línea del ticket: texto a la izquierda (o centrado) e importe opcional a la derecha. */
    record Linea(Estilo estilo, String texto, String importe) {

        static Linea de(Estilo estilo, String texto) {
            return new Linea(estilo, texto, "");
        }

        static Linea separador() {
            return new Linea(Estilo.SEPARADOR, "", "");
        }
    }

    /** N° de venta con seis dígitos: 000123. */
    public static String numero(Comprobante c) {
        return String.format(Locale.ROOT, "%06d", c.venta().getIdVenta());
    }

    static List<Linea> lineas(Comprobante c, DatosNegocio negocio) {
        Venta v = c.venta();
        List<Linea> l = new ArrayList<>();
        l.add(Linea.de(Estilo.NEGOCIO, negocio.nombre()));
        if (!negocio.ruc().isEmpty()) {
            l.add(Linea.de(Estilo.CENTRO, "RUC " + negocio.ruc()));
        }
        if (!negocio.direccion().isEmpty()) {
            l.add(Linea.de(Estilo.CENTRO, negocio.direccion()));
        }
        if (!negocio.telefono().isEmpty()) {
            l.add(Linea.de(Estilo.CENTRO, "Tel. " + negocio.telefono()));
        }
        l.add(Linea.separador());
        l.add(Linea.de(Estilo.TITULO, negocio.titulo()));
        l.add(Linea.de(Estilo.TITULO, "N° " + numero(c)));
        if (v.esAnulada()) {
            l.add(Linea.de(Estilo.AVISO, "VENTA ANULADA"
                    + (v.getAnuladaEn() == null ? "" : " el " + v.getAnuladaEn())));
        }
        l.add(Linea.de(Estilo.TEXTO, "Fecha: " + texto(v.getFecha())));
        l.add(Linea.de(Estilo.TEXTO, "Cajero: " + texto(v.getCajero())));
        l.add(Linea.de(Estilo.TEXTO, "Cliente: " + texto(v.getCliente())));
        String doc = v.getDocumentoCliente();
        if (doc != null && !doc.isBlank() && !DOCUMENTO_PUBLICO_GENERAL.equals(doc.trim())) {
            l.add(Linea.de(Estilo.TEXTO, c.tipoDocumento() + ": " + doc.trim()));
        }
        l.add(Linea.separador());
        l.add(new Linea(Estilo.ENCABEZADO, "Descripción", "Importe"));
        for (DetalleVenta d : c.items()) {
            l.add(Linea.de(Estilo.PRODUCTO, d.getNombreProducto()));
            l.add(new Linea(Estilo.IMPORTE, d.getCantidad() + " x " + Formato.moneda(d.getPrecioUnitario()),
                    Formato.moneda(d.getSubtotal())));
        }
        l.add(Linea.separador());
        int unidades = c.unidades();
        l.add(new Linea(Estilo.IMPORTE, "Subtotal (" + unidades + (unidades == 1 ? " unidad)" : " unidades)"),
                Formato.moneda(c.subtotal())));
        l.add(new Linea(Estilo.TOTAL, "TOTAL", Formato.moneda(v.getTotal())));
        if (c.tienePago()) {
            l.add(new Linea(Estilo.IMPORTE, "Efectivo", Formato.moneda(c.efectivo())));
            l.add(new Linea(Estilo.IMPORTE, "Vuelto", Formato.moneda(c.vuelto())));
        }
        if (!negocio.pie().isEmpty()) {
            l.add(Linea.separador());
            l.add(Linea.de(Estilo.CENTRO, negocio.pie()));
        }
        return l;
    }

    private static String texto(String valor) {
        return valor == null || valor.isBlank() ? "-" : valor.trim();
    }

    // ════════════════════════════════════════════════════════════
    //  IMPRESIÓN
    // ════════════════════════════════════════════════════════════

    /**
     * Abre el diálogo de impresión del sistema (anclado a la ventana dueña) e imprime la
     * boleta. Si el equipo no tiene impresoras, ofrece guardarla como HTML.
     */
    public static void imprimir(Comprobante c, Window dueno) {
        if (Printer.getAllPrinters().isEmpty()) {
            ofrecerGuardar(c, dueno, "No hay ninguna impresora instalada en este equipo.");
            return;
        }
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) {
            ofrecerGuardar(c, dueno, "No se pudo conectar con la impresora.");
            return;
        }
        job.getJobSettings().setJobName("Boleta N° " + numero(c));
        if (!job.showPrintDialog(dueno)) {
            job.cancelJob();
            return;
        }
        PageLayout pagina = job.getJobSettings().getPageLayout();
        double ancho = Math.min(pagina.getPrintableWidth(), ANCHO_80MM);
        VBox ticket = nodo(c, Configuracion.negocio(), ancho);

        // Escena fuera de pantalla solo para calcular el layout del ticket.
        Group hoja = new Group(ticket);
        new Scene(hoja);
        hoja.applyCss();
        hoja.layout();

        boolean ok = true;
        for (double[] corte : cortes(ticket, pagina.getPrintableHeight())) {
            ticket.setTranslateY(-corte[0]);
            hoja.setClip(new Rectangle(0, 0, ancho, corte[1] - corte[0]));
            if (!job.printPage(pagina, hoja)) {
                ok = false;
                break;
            }
        }
        if (ok && job.endJob()) {
            return;
        }
        job.cancelJob();
        ofrecerGuardar(c, dueno, "La impresora no aceptó el trabajo (estado: " + job.getJobStatus() + ").");
    }

    /**
     * Divide el ticket en páginas sin cortar filas: cada página termina en el borde
     * inferior de la última fila que entra completa.
     *
     * @return pares [desde, hasta] en coordenadas del ticket
     */
    private static List<double[]> cortes(VBox ticket, double altoPagina) {
        double alto = ticket.getHeight();
        List<double[]> paginas = new ArrayList<>();
        double desde = 0;
        while (desde < alto - 0.5) {
            double hasta = Math.min(alto, desde + altoPagina);
            if (hasta < alto) {
                double ultimoBorde = desde;
                for (Node fila : ticket.getChildren()) {
                    Bounds b = fila.getBoundsInParent();
                    if (b.getMaxY() <= hasta && b.getMaxY() > ultimoBorde) {
                        ultimoBorde = b.getMaxY();
                    }
                }
                if (ultimoBorde > desde) {
                    hasta = ultimoBorde;
                }
            }
            paginas.add(new double[]{desde, hasta});
            desde = hasta;
        }
        if (paginas.isEmpty()) {
            paginas.add(new double[]{0, Math.max(alto, 1)});
        }
        return paginas;
    }

    /** Ticket como nodos de JavaFX ({@link Text} y {@link Line} usan tinta negra por defecto). */
    static VBox nodo(Comprobante c, DatosNegocio negocio, double ancho) {
        VBox ticket = new VBox(2);
        ticket.setMinWidth(ancho);
        ticket.setPrefWidth(ancho);
        ticket.setMaxWidth(ancho);
        for (Linea linea : lineas(c, negocio)) {
            ticket.getChildren().add(switch (linea.estilo()) {
                case NEGOCIO -> centrado(linea.texto(), fuente(FontWeight.BOLD, 12), ancho);
                case TITULO -> centrado(linea.texto(), fuente(FontWeight.BOLD, 10), ancho);
                case AVISO -> centrado(linea.texto(), fuente(FontWeight.BOLD, 9.5), ancho);
                case CENTRO -> centrado(linea.texto(), fuente(FontWeight.NORMAL, CUERPO), ancho);
                case TEXTO, PRODUCTO -> parrafo(linea.texto(), fuente(FontWeight.NORMAL, CUERPO), ancho);
                case ENCABEZADO -> fila(linea, fuente(FontWeight.BOLD, CUERPO));
                case IMPORTE -> fila(linea, fuente(FontWeight.NORMAL, CUERPO));
                case TOTAL -> fila(linea, fuente(FontWeight.BOLD, 11));
                case SEPARADOR -> separador(ancho);
            });
        }
        return ticket;
    }

    private static Font fuente(FontWeight peso, double tamano) {
        return Font.font("System", peso, tamano);
    }

    private static Text parrafo(String texto, Font fuente, double ancho) {
        Text t = new Text(texto);
        t.setFont(fuente);
        t.setWrappingWidth(ancho);
        return t;
    }

    private static Text centrado(String texto, Font fuente, double ancho) {
        Text t = parrafo(texto, fuente, ancho);
        t.setTextAlignment(TextAlignment.CENTER);
        return t;
    }

    private static HBox fila(Linea linea, Font fuente) {
        Text izquierda = new Text(linea.texto());
        izquierda.setFont(fuente);
        Text derecha = new Text(linea.importe());
        derecha.setFont(fuente);
        Region espacio = new Region();
        HBox.setHgrow(espacio, Priority.ALWAYS);
        return new HBox(6, izquierda, espacio, derecha);
    }

    private static Node separador(double ancho) {
        Line l = new Line(0, 0, ancho, 0);
        l.getStrokeDashArray().addAll(2.0, 2.0);
        l.setStrokeWidth(0.6);
        VBox caja = new VBox(l);
        caja.setMinHeight(7);
        caja.setPrefHeight(7);
        caja.setMaxHeight(7);
        caja.setFillWidth(false);
        caja.setAlignment(Pos.CENTER_LEFT);
        return caja;
    }

    // ════════════════════════════════════════════════════════════
    //  COMPROBANTE EN HTML (vista previa / imprimir más tarde)
    // ════════════════════════════════════════════════════════════

    private static void ofrecerGuardar(Comprobante c, Window dueno, String motivo) {
        if (AlertaUtil.confirmar("No se pudo imprimir", motivo
                + "\n\n¿Desea guardar la boleta como archivo para verla o imprimirla más tarde?")) {
            guardar(c, dueno);
        }
    }

    /**
     * Guarda la boleta como página HTML imprimible (se abre en cualquier navegador y se
     * imprime o se guarda como PDF desde ahí). Al terminar ofrece abrirla.
     */
    public static void guardar(Comprobante c, Window dueno) {
        FileChooser fc = new FileChooser();
        fc.setTitle("Guardar boleta N° " + numero(c));
        fc.setInitialFileName("boleta-" + numero(c) + ".html");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Página web imprimible (*.html)", "*.html"));
        Path documentos = Plataforma.carpetaDocumentos();
        if (Files.isDirectory(documentos)) {
            fc.setInitialDirectory(documentos.toFile());
        }
        File elegido = fc.showSaveDialog(dueno);
        if (elegido == null) {
            return;
        }
        Path destino = conExtension(elegido.toPath(), ".html");
        try {
            Files.writeString(destino, html(c, Configuracion.negocio()), StandardCharsets.UTF_8);
        } catch (IOException | SecurityException e) {
            AlertaUtil.error("No se pudo guardar", "No se pudo guardar la boleta en\n" + destino
                    + "\n\nDetalle: " + e.getMessage());
            return;
        }
        if (AlertaUtil.confirmar("Boleta guardada", "La boleta se guardó en:\n" + destino
                + "\n\n¿Desea abrirla ahora para verla o imprimirla?") && !VistaUtil.abrirDocumento(destino)) {
            AlertaUtil.advertencia("Boleta guardada", "No se pudo abrir el archivo automáticamente. "
                    + "Ábralo desde la carpeta donde lo guardó.");
        }
    }

    /** Agrega la extensión si el usuario no la escribió. */
    static Path conExtension(Path archivo, String extension) {
        String nombre = archivo.getFileName().toString();
        return nombre.toLowerCase(Locale.ROOT).endsWith(extension) ? archivo : archivo.resolveSibling(nombre + extension);
    }

    /** Boleta como documento HTML autónomo (UTF-8, sin recursos externos). */
    public static String html(Comprobante c, DatosNegocio negocio) {
        StringBuilder h = new StringBuilder(4096);
        h.append("<!DOCTYPE html>\n<html lang=\"es\">\n<head>\n<meta charset=\"UTF-8\">\n")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
                .append("<title>").append(esc(negocio.titulo())).append(" N° ").append(numero(c))
                .append(" · ").append(esc(negocio.nombre())).append("</title>\n<style>\n")
                .append(":root { color-scheme: light; }\n")
                .append("body { margin: 0; background: #F5F5F7; color: #111;")
                .append(" font: 12px/1.4 -apple-system, BlinkMacSystemFont, \"Segoe UI\", Roboto, sans-serif; }\n")
                .append(".acciones { text-align: center; padding: 18px 0 0; }\n")
                .append(".acciones button { font: inherit; font-weight: 700; padding: 8px 18px; border: 0;")
                .append(" border-radius: 8px; background: #0A66FF; color: #fff; cursor: pointer; }\n")
                .append(".ayuda { color: #5E5E63; margin-top: 8px; }\n")
                .append(".ticket { width: 72mm; box-sizing: border-box; margin: 16px auto 32px; padding: 5mm 4mm;")
                .append(" background: #fff; border: 1px solid #E4E4E9; border-radius: 4px; }\n")
                .append(".c { text-align: center; }\n")
                .append(".negocio { font-size: 15px; font-weight: 700; }\n")
                .append(".titulo { font-size: 13px; font-weight: 700; }\n")
                .append(".aviso { font-weight: 700; text-align: center; border: 1px solid #111; padding: 2px; margin: 3px 0; }\n")
                .append(".fila { display: flex; justify-content: space-between; gap: 8px; }\n")
                .append(".fila span:last-child { white-space: nowrap; }\n")
                .append(".enc { font-weight: 700; }\n")
                .append(".total { font-size: 14px; font-weight: 700; }\n")
                .append("hr { border: 0; border-top: 1px dashed #111; margin: 6px 0; }\n")
                .append("@media print {\n")
                .append("  @page { margin: 4mm; }\n")
                .append("  body { background: #fff; }\n")
                .append("  .acciones { display: none; }\n")
                .append("  .ticket { margin: 0; padding: 0; border: 0; }\n")
                .append("}\n</style>\n</head>\n<body>\n")
                .append("<div class=\"acciones\"><button type=\"button\" onclick=\"window.print()\">Imprimir</button>")
                .append("<div class=\"ayuda\">También puede usar Archivo &gt; Imprimir o guardarla como PDF.</div></div>\n")
                .append("<main class=\"ticket\">\n");
        for (Linea l : lineas(c, negocio)) {
            switch (l.estilo()) {
                case NEGOCIO -> div(h, "c negocio", l.texto());
                case CENTRO -> div(h, "c", l.texto());
                case TITULO -> div(h, "c titulo", l.texto());
                case AVISO -> div(h, "aviso", l.texto());
                case TEXTO, PRODUCTO -> div(h, "", l.texto());
                case ENCABEZADO -> filaHtml(h, "fila enc", l);
                case IMPORTE -> filaHtml(h, "fila", l);
                case TOTAL -> filaHtml(h, "fila total", l);
                case SEPARADOR -> h.append("<hr>\n");
            }
        }
        return h.append("</main>\n</body>\n</html>\n").toString();
    }

    private static void div(StringBuilder h, String clase, String texto) {
        h.append(clase.isEmpty() ? "<div>" : "<div class=\"" + clase + "\">").append(esc(texto)).append("</div>\n");
    }

    private static void filaHtml(StringBuilder h, String clase, Linea l) {
        h.append("<div class=\"").append(clase).append("\"><span>").append(esc(l.texto()))
                .append("</span><span>").append(esc(l.importe())).append("</span></div>\n");
    }

    /**
     * Escapa texto para HTML: todo campo dinámico (negocio, cliente, documento, cajero,
     * productos, fechas) pasa por aquí antes de entrar al comprobante. Además de los cinco
     * caracteres especiales, descarta caracteres de control invisibles.
     */
    static String esc(String texto) {
        if (texto == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(texto.length() + 16);
        for (char ch : texto.toCharArray()) {
            switch (ch) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&#39;");
                case '`' -> sb.append("&#96;");
                default -> {
                    if (ch >= 0x20 || ch == '\n' || ch == '\t') {
                        sb.append(ch);
                    }
                }
            }
        }
        return sb.toString();
    }
}
