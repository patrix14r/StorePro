package com.storepro.controller;

import com.storepro.model.AnaliticaPeriodo;
import com.storepro.model.PeriodoGrafico;
import com.storepro.model.Producto;
import com.storepro.model.ProductoVendido;
import com.storepro.model.PuntoSerie;
import com.storepro.model.RangoFechas;
import com.storepro.model.ResumenDashboard;
import com.storepro.model.ResumenVentas;
import com.storepro.model.Venta;
import com.storepro.service.DashboardService;
import com.storepro.service.NegocioException;
import com.storepro.service.ProductoService;
import com.storepro.service.ReporteService;
import com.storepro.service.VentaService;
import com.storepro.util.AlertaUtil;
import com.storepro.util.Formato;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Panel principal: ventas del día; rendimiento de un periodo (7 días, este mes o
 * 6 meses) con lo vendido, la ganancia estimada, las compras a proveedores, las barras
 * y el Top 5 de productos; estado del inventario, alertas de stock y últimas ventas.
 * <p>
 * Todas las cifras llegan agregadas desde los servicios; aquí solo se formatean.
 */
public class InicioController implements Refrescable {

    private static final Locale ES = Locale.forLanguageTag("es-PE");
    private static final DateTimeFormatter FECHA_VENTA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("d MMM", ES);
    private static final DateTimeFormatter DETALLE_DIA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES);
    private static final DateTimeFormatter MES_ANIO = DateTimeFormatter.ofPattern("MMMM yyyy", ES);
    private static final DateTimeFormatter RANGO_CORTO = DateTimeFormatter.ofPattern("d MMM yyyy", ES);
    private static final int MAX_ALERTAS = 8;
    /** Por debajo de este ancho la columna principal oculta la dona para no apretar la leyenda. */
    private static final double ANCHO_MINIMO_DONA = 640;
    private static final int MAX_VENTAS = 8;
    /** Tope de la lista de alertas (unas 5 filas); a partir de ahí se desplaza. */
    private static final double ALTURA_MAX_ALERTAS = 264;

    @FXML private Label lblMontoHoy;
    @FXML private Label lblComparativa;
    @FXML private Label lblVentasHoy;
    @FXML private Label lblTicketPromedio;
    @FXML private Label lblMontoAyer;

    @FXML private VBox columnaPrincipal;
    @FXML private Label lblRangoPeriodo;
    @FXML private ToggleButton tgl7Dias;
    @FXML private ToggleButton tglMes;
    @FXML private ToggleButton tgl6Meses;
    @FXML private Label lblVendidoPeriodo;
    @FXML private Label lblTicketsPeriodo;
    @FXML private Label lblGananciaPeriodo;
    @FXML private Label lblMargenPeriodo;
    @FXML private Label lblComprasPeriodo;
    @FXML private Label lblNumeroCompras;
    @FXML private HBox graficoBarras;
    @FXML private Label lblTopPeriodo;
    @FXML private VBox listaTop;

    @FXML private StackPane contenedorDona;
    @FXML private Label lblDisponibles;
    @FXML private Label lblLeyendaBajo;
    @FXML private Label lblBajos;
    @FXML private Label lblAgotados;
    @FXML private Label lblValorInventario;

    @FXML private Label lblConteoAlertas;
    @FXML private Label lblUmbral;
    @FXML private ScrollPane scrollAlertas;
    @FXML private VBox listaAlertas;
    @FXML private VBox listaVentas;

    private final DashboardService dashboardService = new DashboardService();
    private final ProductoService productoService = new ProductoService();
    private final VentaService ventaService = new VentaService();
    private final ReporteService reporteService = new ReporteService();

    private PeriodoGrafico periodo = PeriodoGrafico.ULTIMOS_7_DIAS;

    private Runnable irCompras = () -> { };
    private Runnable irInventario = () -> { };

    @FXML
    public void initialize() {
        int umbral = ProductoService.umbralStockBajo();
        lblUmbral.setText("Productos con " + umbral + " unidades o menos.");
        lblLeyendaBajo.setText("Stock bajo (1 a " + umbral + ")");
        // La lista de alertas mide lo que su contenido (con tope): así no queda un hueco
        // vacío entre las filas y los botones cuando hay pocas alertas.
        scrollAlertas.prefViewportHeightProperty().bind(
                Bindings.min(listaAlertas.heightProperty(), ALTURA_MAX_ALERTAS));

        tgl7Dias.setUserData(PeriodoGrafico.ULTIMOS_7_DIAS);
        tglMes.setUserData(PeriodoGrafico.ESTE_MES);
        tgl6Meses.setUserData(PeriodoGrafico.ULTIMOS_6_MESES);
        TablaUtil.selector(nuevo -> {
            periodo = (PeriodoGrafico) nuevo.getUserData();
            try {
                mostrarAnalitica(reporteService.analitica(periodo));
            } catch (NegocioException e) {
                AlertaUtil.error("Panel principal", e.getMessage());
            }
        }, tgl7Dias, tglMes, tgl6Meses);

        // En ventanas angostas la dona se oculta y la leyenda conserva su espacio.
        columnaPrincipal.widthProperty().addListener((o, a, ancho) -> {
            boolean visible = ancho.doubleValue() >= ANCHO_MINIMO_DONA;
            contenedorDona.setVisible(visible);
            contenedorDona.setManaged(visible);
        });
    }

    /** Accesos rápidos que inyecta el {@link MenuController} (respetan el control de roles). */
    void setAccesos(Runnable irCompras, Runnable irInventario) {
        this.irCompras = irCompras;
        this.irInventario = irInventario;
    }

    @FXML
    private void irCompras() {
        irCompras.run();
    }

    @FXML
    private void irInventario() {
        irInventario.run();
    }

    @Override
    public void refrescar() {
        try {
            ResumenDashboard r = dashboardService.resumen();
            List<Producto> stockBajo = productoService.listarStockBajo();

            mostrarVentasDelDia(r);
            mostrarAnalitica(reporteService.analitica(periodo));
            mostrarInventario(r, stockBajo);
            mostrarAlertas(stockBajo);
            mostrarUltimasVentas(ventaService.ultimasVentas(MAX_VENTAS));
        } catch (NegocioException e) {
            AlertaUtil.error("Panel principal", e.getMessage());
        }
    }

    // ════════════════════════════════════════════════════════════
    //  VENTAS DE HOY
    // ════════════════════════════════════════════════════════════

    private void mostrarVentasDelDia(ResumenDashboard r) {
        double montoHoy = r.montoVentasHoy();
        lblMontoHoy.setText(Formato.moneda(montoHoy));
        lblVentasHoy.setText(String.valueOf(r.ventasHoy()));
        lblTicketPromedio.setText(Formato.moneda(r.ventasHoy() == 0 ? 0 : montoHoy / r.ventasHoy()));
        lblMontoAyer.setText(Formato.moneda(r.montoVentasAyer()));
        mostrarComparativa(montoHoy, r.montoVentasAyer());
    }

    private void mostrarComparativa(double hoy, double ayer) {
        lblComparativa.getStyleClass().removeAll("chip-ok", "chip-neutro");
        double diferencia = hoy - ayer;
        if (ayer <= 0 && hoy <= 0) {
            lblComparativa.setText("Aún sin ventas hoy");
            lblComparativa.getStyleClass().add("chip-neutro");
        } else if (Math.abs(diferencia) < 0.005) {
            lblComparativa.setText("Igual que ayer");
            lblComparativa.getStyleClass().add("chip-neutro");
        } else if (diferencia > 0) {
            lblComparativa.setText(Formato.moneda(diferencia) + " más que ayer");
            lblComparativa.getStyleClass().add("chip-ok");
        } else {
            lblComparativa.setText(Formato.moneda(-diferencia) + " menos que ayer");
            lblComparativa.getStyleClass().add("chip-neutro");
        }
    }

    private void mostrarUltimasVentas(List<Venta> ventas) {
        listaVentas.getChildren().clear();
        if (ventas.isEmpty()) {
            listaVentas.getChildren().add(Listas.estadoVacio(Iconos.RECIBO, "icono-acento",
                    "Aún no hay ventas registradas.\nAparecerán aquí al cobrar en Caja."));
            return;
        }
        LocalDate hoy = LocalDate.now();
        for (int i = 0; i < ventas.size(); i++) {
            Venta v = ventas.get(i);
            LocalDateTime fecha = leerFecha(v);
            String cuando = fecha == null ? v.getFecha()
                    : fecha.toLocalDate().equals(hoy) ? "Hoy, " + fecha.format(HORA)
                    : fecha.format(DIA_MES) + ", " + fecha.format(HORA);
            String cliente = v.getCliente() == null ? "Público General" : v.getCliente();

            Label titulo = new Label("Venta N° " + v.getIdVenta());
            titulo.getStyleClass().add("fila-titulo");
            Label sub = new Label(cliente);
            sub.getStyleClass().add("fila-sub");
            VBox textos = new VBox(1, titulo, sub);
            textos.setMinWidth(0);
            HBox.setHgrow(textos, Priority.ALWAYS);

            Label monto = new Label(Formato.moneda(v.getTotal()));
            monto.getStyleClass().add(v.esAnulada() ? "fila-monto-anulado" : "fila-monto");
            Label hora = new Label(v.esAnulada() ? "Anulada" : cuando);
            hora.getStyleClass().add(v.esAnulada() ? "fila-sub-peligro" : "fila-sub");
            VBox derecha = new VBox(1, monto, hora);
            derecha.setAlignment(Pos.CENTER_RIGHT);
            derecha.setMinWidth(Region.USE_PREF_SIZE);

            listaVentas.getChildren().add(fila(circuloIcono(Iconos.RECIBO, false), textos, derecha,
                    i == ventas.size() - 1));
        }
    }

    // ════════════════════════════════════════════════════════════
    //  RENDIMIENTO DEL PERIODO
    // ════════════════════════════════════════════════════════════

    private void mostrarAnalitica(AnaliticaPeriodo a) {
        RangoFechas rango = a.rango();
        lblRangoPeriodo.setText(a.periodo().getEtiqueta() + " · " + rango.desde().format(RANGO_CORTO)
                + " al " + rango.hasta().format(RANGO_CORTO));

        ResumenVentas r = a.resumen();
        lblVendidoPeriodo.setText(Formato.moneda(r.totalVendido()));
        lblTicketsPeriodo.setText(r.tickets() + (r.tickets() == 1 ? " venta" : " ventas")
                + (r.anuladas() > 0 ? " · " + r.anuladas() + (r.anuladas() == 1 ? " anulada" : " anuladas") : ""));
        lblGananciaPeriodo.setText(Formato.moneda(r.ganancia()));
        lblMargenPeriodo.setText(r.totalVendido() <= 0 ? "Sin ventas en el periodo"
                : String.format(ES, "Margen %.1f %% sobre lo vendido", r.margen()));
        lblComprasPeriodo.setText(Formato.moneda(r.totalCompras()));
        lblNumeroCompras.setText(r.numeroCompras() + (r.numeroCompras() == 1 ? " compra registrada"
                : " compras registradas"));

        dibujarSerie(a);
        mostrarTop(a.topProductos());
    }

    private void dibujarSerie(AnaliticaPeriodo a) {
        List<PuntoSerie> serie = a.serie();
        boolean porMes = a.periodo().getAgrupacion() == PeriodoGrafico.Agrupacion.MES;
        int n = serie.size();
        graficoBarras.setSpacing(porMes ? 18 : n > 20 ? 4 : n > 10 ? 8 : 14);

        List<Graficos.Barra> barras = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            PuntoSerie p = serie.get(i);
            boolean actual = i == n - 1;
            String etiqueta;
            String encabezado;
            if (porMes) {
                etiqueta = capitalizar(p.fecha().getMonth().getDisplayName(TextStyle.SHORT, ES).replace(".", ""));
                encabezado = capitalizar(p.fecha().format(MES_ANIO)) + (actual ? " (hasta hoy)" : "");
            } else {
                encabezado = capitalizar(p.fecha().format(DETALLE_DIA));
                if (a.periodo() == PeriodoGrafico.ULTIMOS_7_DIAS) {
                    etiqueta = actual ? "Hoy" : diaCorto(p.fecha());
                } else {
                    int dia = p.fecha().getDayOfMonth();
                    // Con muchas barras solo se rotulan algunos días para que nada se encime.
                    boolean rotular = n <= 16 || actual || dia == 1 || dia % 5 == 0 && n - 1 - i >= 2;
                    etiqueta = rotular ? String.valueOf(dia) : "";
                }
            }
            String detalle = encabezado + "\n" + Formato.moneda(p.monto()) + " · " + p.ventas()
                    + (p.ventas() == 1 ? " venta" : " ventas");
            barras.add(new Graficos.Barra(etiqueta, p.monto(), detalle, actual));
        }
        Graficos.dibujarBarras(graficoBarras, barras);
    }

    private void mostrarTop(List<ProductoVendido> top) {
        lblTopPeriodo.setText(periodo.getEtiqueta());
        Listas.ranking(listaTop, top, "Sin ventas en este periodo.\nAquí verá los productos que más salen.");
    }

    // ════════════════════════════════════════════════════════════
    //  INVENTARIO
    // ════════════════════════════════════════════════════════════

    private void mostrarInventario(ResumenDashboard r, List<Producto> stockBajo) {
        long agotados = stockBajo.stream().filter(p -> p.getStock() == 0).count();
        long bajos = stockBajo.size() - agotados;
        long disponibles = Math.max(0, r.totalProductos() - stockBajo.size());

        lblDisponibles.setText(String.valueOf(disponibles));
        lblBajos.setText(String.valueOf(bajos));
        lblAgotados.setText(String.valueOf(agotados));
        lblValorInventario.setText(Formato.moneda(r.valorInventario()));

        Label total = new Label(String.valueOf(r.totalProductos()));
        total.getStyleClass().add("dona-total");
        Label sub = new Label("productos");
        sub.getStyleClass().add("dona-total-sub");
        VBox centro = new VBox(0, total, sub);
        centro.setAlignment(Pos.CENTER);

        contenedorDona.getChildren().setAll(Graficos.dona(List.of(
                new Graficos.Segmento(disponibles, "dona-ok"),
                new Graficos.Segmento(bajos, "dona-bajo"),
                new Graficos.Segmento(agotados, "dona-agotado")), 44, 10, centro));
    }

    private void mostrarAlertas(List<Producto> stockBajo) {
        lblConteoAlertas.setText(String.valueOf(stockBajo.size()));
        listaAlertas.getChildren().clear();
        if (stockBajo.isEmpty()) {
            listaAlertas.getChildren().add(Listas.estadoVacio(Iconos.CHEQUE, "icono-ok",
                    "Todo en orden: ningún producto está por debajo del mínimo."));
            return;
        }
        List<Producto> ordenados = stockBajo.stream()
                .sorted(Comparator.comparingInt(Producto::getStock).thenComparing(Producto::getNombre))
                .limit(MAX_ALERTAS)
                .toList();
        for (int i = 0; i < ordenados.size(); i++) {
            Producto p = ordenados.get(i);
            Label nombre = new Label(p.getNombre());
            nombre.getStyleClass().add("fila-titulo");
            Label categoria = new Label(p.getCategoria() == null ? "Sin categoría" : p.getCategoria());
            categoria.getStyleClass().add("fila-sub");
            VBox textos = new VBox(1, nombre, categoria);
            textos.setMinWidth(0);
            HBox.setHgrow(textos, Priority.ALWAYS);

            boolean agotado = p.getStock() == 0;
            Label estado = new Label(agotado ? "Agotado" : p.getStock() + (p.getStock() == 1 ? " unidad" : " unidades"));
            estado.getStyleClass().addAll("badge", agotado ? "badge-red" : "badge-magenta");
            estado.setMinWidth(Region.USE_PREF_SIZE);

            listaAlertas.getChildren().add(fila(circuloIcono(Iconos.INVENTARIO, true), textos, estado,
                    i == ordenados.size() - 1));
        }
        int restantes = stockBajo.size() - ordenados.size();
        if (restantes > 0) {
            Label mas = new Label("y " + restantes + " más en Inventario");
            mas.getStyleClass().add("hint");
            listaAlertas.getChildren().add(mas);
        }
    }

    // ════════════════════════════════════════════════════════════
    //  PIEZAS DE UI
    // ════════════════════════════════════════════════════════════

    private static HBox fila(Node icono, Node centro, Node derecha, boolean ultima) {
        HBox fila = new HBox(icono, centro, derecha);
        fila.getStyleClass().add("fila-lista");
        if (ultima) {
            fila.getStyleClass().add("fila-ultima");
        }
        return fila;
    }

    private static StackPane circuloIcono(String contenido, boolean alerta) {
        StackPane circulo = new StackPane(alerta
                ? Iconos.crear(contenido, "icono-sm", "icono-alerta")
                : Iconos.crear(contenido, "icono-sm"));
        circulo.getStyleClass().add("icono-circulo");
        if (alerta) {
            circulo.getStyleClass().add("icono-circulo-alerta");
        }
        return circulo;
    }

    private static LocalDateTime leerFecha(Venta v) {
        try {
            return v.getFecha() == null ? null : LocalDateTime.parse(v.getFecha(), FECHA_VENTA);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static String diaCorto(LocalDate dia) {
        String nombre = dia.getDayOfWeek().getDisplayName(TextStyle.SHORT, ES).replace(".", "");
        return capitalizar(nombre);
    }

    private static String capitalizar(String texto) {
        return texto.isEmpty() ? texto : texto.substring(0, 1).toUpperCase(ES) + texto.substring(1);
    }
}
