package com.storepro.controller;

import com.storepro.model.Comprobante;
import com.storepro.model.DetalleVenta;
import com.storepro.model.EstadoVenta;
import com.storepro.model.FiltroVentas;
import com.storepro.model.RangoFechas;
import com.storepro.model.Venta;
import com.storepro.service.NegocioException;
import com.storepro.service.VentaService;
import com.storepro.util.AlertaUtil;
import com.storepro.util.CsvUtil;
import com.storepro.util.Formato;
import com.storepro.util.TicketUtil;
import com.storepro.util.ValidadorUI;
import javafx.animation.PauseTransition;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Reportes › Historial de ventas: filtros combinables (rango de fechas, cliente o
 * documento y estado), detalle de la venta seleccionada y anulación con devolución
 * de stock. Todo el filtrado ocurre en MySQL a través de {@link VentaService}.
 * También reimprime la boleta de la venta seleccionada y exporta a CSV las ventas
 * del filtro actual.
 */
public class HistorialVentasController implements Refrescable {

    static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    /** Formato de fecha y hora con el que {@code VentaDAO} entrega las ventas. */
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final int DIAS_POR_DEFECTO = 30;

    @FXML private Label lblConteo;
    @FXML private DatePicker dpDesde;
    @FXML private DatePicker dpHasta;
    @FXML private TextField txtBuscar;
    @FXML private ToggleButton tglTodas;
    @FXML private ToggleButton tglActivas;
    @FXML private ToggleButton tglAnuladas;

    @FXML private TableView<Venta> tablaVentas;
    @FXML private TableColumn<Venta, Integer> colId;
    @FXML private TableColumn<Venta, String> colFecha;
    @FXML private TableColumn<Venta, String> colCliente;
    @FXML private TableColumn<Venta, String> colDocumento;
    @FXML private TableColumn<Venta, String> colCajero;
    @FXML private TableColumn<Venta, Double> colTotal;
    @FXML private TableColumn<Venta, EstadoVenta> colEstado;
    @FXML private Label lblResumen;

    @FXML private VBox panelVacio;
    @FXML private VBox panelDetalle;
    @FXML private Label lblTituloDetalle;
    @FXML private Label lblEstadoDetalle;
    @FXML private Label lblFechaDetalle;
    @FXML private Label lblCajeroDetalle;
    @FXML private Label lblClienteDetalle;
    @FXML private Label lblDocumentoDetalle;
    @FXML private TableView<DetalleVenta> tablaDetalle;
    @FXML private TableColumn<DetalleVenta, String> colProducto;
    @FXML private TableColumn<DetalleVenta, Integer> colCantidad;
    @FXML private TableColumn<DetalleVenta, Double> colPrecio;
    @FXML private TableColumn<DetalleVenta, Double> colSubtotal;
    @FXML private Label lblUnidadesDetalle;
    @FXML private Label lblTotalDetalle;
    @FXML private Label lblAvisoDetalle;
    @FXML private Button btnAnular;

    private final VentaService ventaService = new VentaService();
    private final PauseTransition esperaBusqueda = new PauseTransition(Duration.millis(300));
    private ToggleGroup grupoEstado;
    /** Evita consultas repetidas mientras se ajustan varios filtros a la vez. */
    private boolean ajustando;

    @FXML
    public void initialize() {
        configurarTablas();
        configurarFechas();

        txtBuscar.setTextFormatter(ValidadorUI.longitudMaxima(100));
        esperaBusqueda.setOnFinished(e -> buscar());
        txtBuscar.textProperty().addListener((o, a, b) -> esperaBusqueda.playFromStart());
        txtBuscar.setOnAction(e -> {
            esperaBusqueda.stop();
            buscar();
        });

        tglTodas.setUserData(null);
        tglActivas.setUserData(EstadoVenta.ACTIVA);
        tglAnuladas.setUserData(EstadoVenta.ANULADA);
        grupoEstado = TablaUtil.selector(t -> buscar(), tglTodas, tglActivas, tglAnuladas);

        tablaVentas.getSelectionModel().selectedItemProperty().addListener((o, a, venta) -> mostrarDetalle(venta));
        mostrarDetalle(null);
    }

    private void configurarTablas() {
        colId.setCellValueFactory(new PropertyValueFactory<>("idVenta"));
        colFecha.setCellValueFactory(new PropertyValueFactory<>("fecha"));
        colCliente.setCellValueFactory(new PropertyValueFactory<>("cliente"));
        colDocumento.setCellValueFactory(new PropertyValueFactory<>("documentoCliente"));
        colCajero.setCellValueFactory(new PropertyValueFactory<>("cajero"));
        colTotal.setCellValueFactory(new PropertyValueFactory<>("total"));
        colTotal.setCellFactory(Formato.celdaMoneda());
        colEstado.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getEstado()));
        colEstado.setCellFactory(c -> new TableCell<>() {
            private final Label badge = new Label();

            @Override
            protected void updateItem(EstadoVenta estado, boolean empty) {
                super.updateItem(estado, empty);
                if (empty || estado == null) {
                    setGraphic(null);
                    return;
                }
                badge.setText(estado.getValor());
                badge.getStyleClass().setAll("badge", estado == EstadoVenta.ANULADA ? "badge-red" : "badge-slate");
                setGraphic(badge);
            }
        });
        tablaVentas.setRowFactory(t -> new TableRow<>() {
            @Override
            protected void updateItem(Venta v, boolean empty) {
                super.updateItem(v, empty);
                getStyleClass().remove("fila-anulada");
                if (!empty && v != null && v.esAnulada()) {
                    getStyleClass().add("fila-anulada");
                }
            }
        });

        colProducto.setCellValueFactory(new PropertyValueFactory<>("nombreProducto"));
        // Nombres largos en dos líneas (la fila del detalle es más alta) y completos en el tooltip.
        colProducto.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(String nombre, boolean empty) {
                super.updateItem(nombre, empty);
                setText(empty ? null : nombre);
                setWrapText(true);
                setTooltip(empty || nombre == null ? null : new Tooltip(nombre));
            }
        });
        colCantidad.setCellValueFactory(new PropertyValueFactory<>("cantidad"));
        colCantidad.getStyleClass().add("columna-numero");
        colPrecio.setCellValueFactory(new PropertyValueFactory<>("precioUnitario"));
        colPrecio.setCellFactory(Formato.celdaMoneda());
        colSubtotal.setCellValueFactory(new PropertyValueFactory<>("subtotal"));
        colSubtotal.setCellFactory(Formato.celdaMoneda());
    }

    /** Fechas en formato peruano, sin días futuros, y Desde nunca posterior a Hasta. */
    private void configurarFechas() {
        for (DatePicker dp : List.of(dpDesde, dpHasta)) {
            dp.setConverter(convertidorFecha());
            dp.setDayCellFactory(p -> new DateCell() {
                @Override
                public void updateItem(LocalDate dia, boolean empty) {
                    super.updateItem(dia, empty);
                    setDisable(empty || dia.isAfter(LocalDate.now()));
                }
            });
        }
        restablecerFechas();
        dpDesde.valueProperty().addListener((o, a, desde) -> {
            if (desde != null && dpHasta.getValue() != null && desde.isAfter(dpHasta.getValue())) {
                ajustarSinBuscar(() -> dpHasta.setValue(desde));
            }
            buscar();
        });
        dpHasta.valueProperty().addListener((o, a, hasta) -> {
            if (hasta != null && dpDesde.getValue() != null && hasta.isBefore(dpDesde.getValue())) {
                ajustarSinBuscar(() -> dpDesde.setValue(hasta));
            }
            buscar();
        });
    }

    static StringConverter<LocalDate> convertidorFecha() {
        return new StringConverter<>() {
            @Override
            public String toString(LocalDate fecha) {
                return fecha == null ? "" : fecha.format(FECHA);
            }

            @Override
            public LocalDate fromString(String texto) {
                try {
                    return texto == null || texto.isBlank() ? null : LocalDate.parse(texto.trim(), FECHA);
                } catch (DateTimeParseException e) {
                    return null;
                }
            }
        };
    }

    private void restablecerFechas() {
        LocalDate hoy = LocalDate.now();
        ajustarSinBuscar(() -> {
            dpHasta.setValue(hoy);
            dpDesde.setValue(hoy.minusDays(DIAS_POR_DEFECTO - 1L));
        });
    }

    private void ajustarSinBuscar(Runnable cambios) {
        boolean previo = ajustando;
        ajustando = true;
        try {
            cambios.run();
        } finally {
            ajustando = previo;
        }
    }

    @Override
    public void refrescar() {
        buscar();
    }

    @FXML
    private void limpiarFiltros() {
        ajustarSinBuscar(() -> {
            restablecerFechas();
            txtBuscar.clear();
            grupoEstado.selectToggle(tglTodas);
        });
        esperaBusqueda.stop();
        buscar();
    }

    /** Consulta el historial con todos los filtros actuales y conserva la venta seleccionada. */
    private void buscar() {
        if (ajustando || dpDesde.getValue() == null || dpHasta.getValue() == null) {
            return;
        }
        Venta seleccionada = tablaVentas.getSelectionModel().getSelectedItem();
        int idSeleccionada = seleccionada == null ? -1 : seleccionada.getIdVenta();
        try {
            List<Venta> ventas = ventaService.buscarVentas(filtroActual());
            tablaVentas.setItems(FXCollections.observableArrayList(ventas));
            mostrarResumen(ventas);
            ventas.stream().filter(v -> v.getIdVenta() == idSeleccionada).findFirst()
                    .ifPresentOrElse(v -> tablaVentas.getSelectionModel().select(v),
                            () -> tablaVentas.getSelectionModel().clearSelection());
        } catch (NegocioException | IllegalArgumentException e) {
            AlertaUtil.error("Historial de ventas", e.getMessage());
        }
    }

    private FiltroVentas filtroActual() {
        EstadoVenta estado = grupoEstado.getSelectedToggle() == null ? null
                : (EstadoVenta) grupoEstado.getSelectedToggle().getUserData();
        return new FiltroVentas(new RangoFechas(dpDesde.getValue(), dpHasta.getValue()), txtBuscar.getText(), estado);
    }

    /** Exporta a CSV todas las ventas del filtro actual (no solo las que caben en pantalla). */
    @FXML
    private void exportarCsv() {
        if (dpDesde.getValue() == null || dpHasta.getValue() == null) {
            AlertaUtil.advertencia("Exportar CSV", "Elija el rango de fechas (Desde y Hasta).");
            return;
        }
        try {
            List<Venta> ventas = ventaService.exportarVentas(filtroActual());
            if (ventas.isEmpty()) {
                AlertaUtil.advertencia("Exportar CSV", "No hay ventas con estos filtros para exportar.");
                return;
            }
            List<List<?>> filas = new ArrayList<>();
            filas.add(List.of("N° venta", "Fecha", "Cliente", "Documento", "Cajero", "Unidades",
                    "Total (S/)", "Estado", "Anulada el", "Anulada por"));
            for (Venta v : ventas) {
                filas.add(Arrays.asList(v.getIdVenta(), leerFechaHora(v.getFecha()), v.getCliente(),
                        new CsvUtil.Id(v.getDocumentoCliente()), v.getCajero(), v.getProductos(), v.getTotal(),
                        v.getEstado().getValor(), leerFechaHora(v.getAnuladaEn()), v.getAnuladaPor()));
            }
            String nombre = "historial-ventas-" + dpDesde.getValue() + "_a_" + dpHasta.getValue() + ".csv";
            CsvUtil.avisarGuardado(CsvUtil.guardar(ventana(), "Exportar historial de ventas", nombre, filas),
                    ventas.size() + (ventas.size() == 1 ? " venta exportada." : " ventas exportadas."));
        } catch (NegocioException | IllegalArgumentException e) {
            AlertaUtil.error("Exportar CSV", e.getMessage());
        }
    }

    @FXML
    private void imprimirBoleta() {
        comprobanteSeleccionado().ifPresent(c -> TicketUtil.imprimir(c, ventana()));
    }

    @FXML
    private void guardarBoleta() {
        comprobanteSeleccionado().ifPresent(c -> TicketUtil.guardar(c, ventana()));
    }

    private Optional<Comprobante> comprobanteSeleccionado() {
        Venta sel = tablaVentas.getSelectionModel().getSelectedItem();
        if (sel == null) {
            AlertaUtil.advertencia("Sin selección", "Seleccione una venta del historial.");
            return Optional.empty();
        }
        try {
            return Optional.of(ventaService.comprobante(sel.getIdVenta()));
        } catch (NegocioException e) {
            AlertaUtil.error("Boleta", e.getMessage());
            return Optional.empty();
        }
    }

    private Window ventana() {
        return tablaVentas.getScene() == null ? null : tablaVentas.getScene().getWindow();
    }

    /** "dd/MM/yyyy HH:mm" → fecha y hora para exportarla en ISO; si no se reconoce, el texto tal cual. */
    private static Object leerFechaHora(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(texto.trim(), FECHA_HORA);
        } catch (DateTimeParseException e) {
            return texto;
        }
    }

    private void mostrarResumen(List<Venta> ventas) {
        int n = ventas.size();
        lblConteo.setText(n + (n == 1 ? " venta" : " ventas"));
        long anuladas = ventas.stream().filter(Venta::esAnulada).count();
        double activas = ventas.stream().filter(v -> !v.esAnulada()).mapToDouble(Venta::getTotal).sum();
        String texto = "Total de ventas activas: " + Formato.moneda(activas);
        if (anuladas > 0) {
            texto += " · " + anuladas + (anuladas == 1 ? " anulada (no suma)" : " anuladas (no suman)");
        }
        if (n >= VentaService.LIMITE_HISTORIAL) {
            texto += " · Se muestran las " + VentaService.LIMITE_HISTORIAL
                    + " más recientes: acote las fechas para ver el resto.";
        }
        lblResumen.setText(n == 0 ? "" : texto);
    }

    private void mostrarDetalle(Venta v) {
        boolean hay = v != null;
        panelVacio.setVisible(!hay);
        panelDetalle.setVisible(hay);
        if (!hay) {
            tablaDetalle.getItems().clear();
            return;
        }
        lblTituloDetalle.setText("Venta N° " + v.getIdVenta());
        lblEstadoDetalle.setText(v.getEstado().getValor());
        lblEstadoDetalle.getStyleClass().setAll("badge", v.esAnulada() ? "badge-red" : "badge-slate");
        lblFechaDetalle.setText(v.getFecha());
        lblCajeroDetalle.setText(texto(v.getCajero()));
        lblClienteDetalle.setText(texto(v.getCliente()));
        lblDocumentoDetalle.setText(texto(v.getDocumentoCliente()));
        lblTotalDetalle.setText(Formato.moneda(v.getTotal()));
        lblUnidadesDetalle.setText(v.getProductos() + (v.getProductos() == 1 ? " unidad" : " unidades"));

        lblAvisoDetalle.getStyleClass().setAll("label", v.esAnulada() ? "hint-warn" : "hint");
        if (v.esAnulada()) {
            lblAvisoDetalle.setText("Anulada el " + texto(v.getAnuladaEn()) + " por " + texto(v.getAnuladaPor())
                    + ". Su stock ya fue devuelto y no suma en los reportes.");
        } else {
            lblAvisoDetalle.setText("Al anularla se devuelve el stock de sus productos en la misma operación.");
        }
        btnAnular.setDisable(v.esAnulada());

        try {
            tablaDetalle.setItems(FXCollections.observableArrayList(ventaService.detalleVenta(v.getIdVenta())));
        } catch (NegocioException e) {
            tablaDetalle.getItems().clear();
            AlertaUtil.error("Detalle de la venta", e.getMessage());
        }
    }

    @FXML
    private void anularVenta() {
        Venta sel = tablaVentas.getSelectionModel().getSelectedItem();
        if (sel == null) {
            AlertaUtil.advertencia("Sin selección", "Seleccione una venta del historial.");
            return;
        }
        if (sel.esAnulada()) {
            AlertaUtil.advertencia("Venta anulada", "La venta N° " + sel.getIdVenta() + " ya fue anulada.");
            return;
        }
        if (!AlertaUtil.confirmar("Anular venta", "¿Anular la venta N° " + sel.getIdVenta() + " por "
                + Formato.moneda(sel.getTotal()) + "?\nEl stock de sus productos será devuelto y la venta "
                + "quedará en el historial como anulada. Esta acción no se puede deshacer.")) {
            return;
        }
        try {
            ventaService.anularVenta(sel.getIdVenta());
            AlertaUtil.info("Venta anulada", "La venta N° " + sel.getIdVenta()
                    + " fue anulada y el stock devuelto.");
        } catch (NegocioException e) {
            AlertaUtil.error("No se pudo anular", e.getMessage());
        }
        buscar();
    }

    private static String texto(String valor) {
        return valor == null || valor.isBlank() ? "—" : valor;
    }
}
