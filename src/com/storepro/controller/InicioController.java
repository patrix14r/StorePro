package com.storepro.controller;

import com.storepro.model.Producto;
import com.storepro.model.ResumenDashboard;
import com.storepro.model.Venta;
import com.storepro.service.DashboardService;
import com.storepro.service.NegocioException;
import com.storepro.service.ProductoService;
import com.storepro.service.VentaService;
import com.storepro.util.AlertaUtil;
import com.storepro.util.Formato;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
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
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Panel principal: ventas del día, barras de los últimos 7 días, dona con el estado
 * del inventario, alertas de stock bajo con acceso a Compras y últimas ventas.
 * <p>
 * Solo usa servicios existentes; las agregaciones de este controlador son de
 * presentación (agrupar por día para el gráfico), no reglas de negocio.
 */
public class InicioController implements Refrescable {

    private static final Locale ES = Locale.forLanguageTag("es-PE");
    private static final DateTimeFormatter FECHA_VENTA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("d MMM", ES);
    private static final DateTimeFormatter DETALLE_DIA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES);
    private static final int DIAS_GRAFICO = 7;
    private static final int MAX_ALERTAS = 8;
    private static final int MAX_VENTAS = 8;
    /** Tope de la lista de alertas (unas 5 filas); a partir de ahí se desplaza. */
    private static final double ALTURA_MAX_ALERTAS = 264;

    @FXML private Label lblMontoHoy;
    @FXML private Label lblComparativa;
    @FXML private Label lblVentasHoy;
    @FXML private Label lblTicketPromedio;
    @FXML private Label lblMontoAyer;
    @FXML private Label lblResumenSemana;
    @FXML private HBox graficoBarras;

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
            List<Venta> ventas = ventaService.listarVentas();

            mostrarVentasDelDia(r, ventas);
            mostrarInventario(r, stockBajo);
            mostrarAlertas(stockBajo);
            mostrarUltimasVentas(ventas);
        } catch (NegocioException e) {
            AlertaUtil.error("Panel principal", e.getMessage());
        }
    }

    // ════════════════════════════════════════════════════════════
    //  VENTAS
    // ════════════════════════════════════════════════════════════

    private void mostrarVentasDelDia(ResumenDashboard r, List<Venta> ventas) {
        LocalDate hoy = LocalDate.now();
        double[] montoPorDia = new double[DIAS_GRAFICO];
        int[] ventasPorDia = new int[DIAS_GRAFICO];
        for (Venta v : ventas) {
            LocalDateTime fecha = leerFecha(v);
            if (fecha == null) {
                continue;
            }
            long atras = ChronoUnit.DAYS.between(fecha.toLocalDate(), hoy);
            if (atras >= 0 && atras < DIAS_GRAFICO) {
                int i = DIAS_GRAFICO - 1 - (int) atras;
                montoPorDia[i] += v.getTotal();
                ventasPorDia[i]++;
            }
        }

        double montoHoy = r.montoVentasHoy();
        double montoAyer = montoPorDia[DIAS_GRAFICO - 2];
        lblMontoHoy.setText(Formato.moneda(montoHoy));
        lblVentasHoy.setText(String.valueOf(r.ventasHoy()));
        lblTicketPromedio.setText(Formato.moneda(r.ventasHoy() == 0 ? 0 : montoHoy / r.ventasHoy()));
        lblMontoAyer.setText(Formato.moneda(montoAyer));
        mostrarComparativa(montoHoy, montoAyer);

        List<Graficos.Barra> barras = new ArrayList<>();
        double totalSemana = 0;
        for (int i = 0; i < DIAS_GRAFICO; i++) {
            LocalDate dia = hoy.minusDays(DIAS_GRAFICO - 1L - i);
            boolean esHoy = i == DIAS_GRAFICO - 1;
            String etiqueta = esHoy ? "Hoy" : diaCorto(dia);
            String detalle = capitalizar(dia.format(DETALLE_DIA)) + "\n" + Formato.moneda(montoPorDia[i])
                    + " · " + ventasPorDia[i] + (ventasPorDia[i] == 1 ? " venta" : " ventas");
            barras.add(new Graficos.Barra(etiqueta, montoPorDia[i], detalle, esHoy));
            totalSemana += montoPorDia[i];
        }
        Graficos.dibujarBarras(graficoBarras, barras);
        lblResumenSemana.setText("Total: " + Formato.moneda(totalSemana));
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
            listaVentas.getChildren().add(estadoVacio(Iconos.RECIBO, "icono-acento",
                    "Aún no hay ventas registradas.\nAparecerán aquí al cobrar en Caja."));
            return;
        }
        LocalDate hoy = LocalDate.now();
        int n = Math.min(MAX_VENTAS, ventas.size());
        for (int i = 0; i < n; i++) {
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
            monto.getStyleClass().add("fila-monto");
            Label hora = new Label(cuando);
            hora.getStyleClass().add("fila-sub");
            VBox derecha = new VBox(1, monto, hora);
            derecha.setAlignment(Pos.CENTER_RIGHT);
            derecha.setMinWidth(Region.USE_PREF_SIZE);

            listaVentas.getChildren().add(fila(circuloIcono(Iconos.RECIBO, false), textos, derecha, i == n - 1));
        }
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
                new Graficos.Segmento(agotados, "dona-agotado")), 52, 12, centro));
    }

    private void mostrarAlertas(List<Producto> stockBajo) {
        lblConteoAlertas.setText(String.valueOf(stockBajo.size()));
        listaAlertas.getChildren().clear();
        if (stockBajo.isEmpty()) {
            listaAlertas.getChildren().add(estadoVacio(Iconos.CHEQUE, "icono-ok",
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
            estado.getStyleClass().addAll("badge", agotado ? "badge-red" : "badge-amber");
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

    private static VBox estadoVacio(String icono, String claseIcono, String mensaje) {
        Label texto = new Label(mensaje);
        texto.getStyleClass().add("hint");
        texto.setWrapText(true);
        VBox caja = new VBox(Iconos.crear(icono, claseIcono), texto);
        caja.getStyleClass().add("estado-vacio");
        return caja;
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
