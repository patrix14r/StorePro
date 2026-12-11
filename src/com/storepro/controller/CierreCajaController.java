package com.storepro.controller;

import com.storepro.model.CierreCaja;
import com.storepro.model.ProductoVendido;
import com.storepro.model.ResumenVentas;
import com.storepro.model.VentasCajero;
import com.storepro.service.NegocioException;
import com.storepro.service.ReporteService;
import com.storepro.util.AlertaUtil;
import com.storepro.util.CsvUtil;
import com.storepro.util.Formato;
import com.storepro.util.SesionUsuario;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/**
 * Reportes › Cierre de caja (solo Administrador): resumen financiero de un día o de un
 * mes, con el desglose por cajero y los productos más vendidos. Las cifras se calculan
 * en {@link ReporteService}; aquí solo se elige el periodo, se muestran y se exportan a CSV.
 */
public class CierreCajaController implements Refrescable {

    private static final Locale ES = Locale.forLanguageTag("es-PE");
    private static final DateTimeFormatter TITULO_DIA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", ES);
    private static final DateTimeFormatter TITULO_MES = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", ES);
    private static final DateTimeFormatter GENERADO = DateTimeFormatter.ofPattern("dd/MM/yyyy 'a las' HH:mm");
    private static final int ANIOS_ATRAS = 5;

    @FXML private ToggleButton tglDiario;
    @FXML private ToggleButton tglMensual;
    @FXML private HBox selectorDia;
    @FXML private HBox selectorMes;
    @FXML private DatePicker dpDia;
    @FXML private ComboBox<Month> cbMes;
    @FXML private ComboBox<Integer> cbAnio;

    @FXML private Label lblTituloCierre;
    @FXML private Label lblGenerado;
    @FXML private Label lblTotalVendido;
    @FXML private Label lblTickets;
    @FXML private Label lblTicketPromedio;
    @FXML private Label lblAnuladas;
    @FXML private Label lblMontoAnulado;
    @FXML private Label lblCompras;
    @FXML private Label lblNumeroCompras;
    @FXML private Label lblGanancia;
    @FXML private Label lblMargen;
    @FXML private Label lblFlujo;

    @FXML private TableView<VentasCajero> tablaCajeros;
    @FXML private TableColumn<VentasCajero, String> colCajero;
    @FXML private TableColumn<VentasCajero, String> colRol;
    @FXML private TableColumn<VentasCajero, Integer> colTickets;
    @FXML private TableColumn<VentasCajero, Integer> colAnuladas;
    @FXML private TableColumn<VentasCajero, Double> colTotal;
    @FXML private TableColumn<VentasCajero, Double> colParticipacion;
    @FXML private VBox listaTop;

    private final ReporteService reporteService = new ReporteService();
    /** Total vendido del cierre mostrado, para la columna "Participación". */
    private double totalCierre;
    /** Cierre en pantalla y cuándo se generó, para exportarlo tal cual se ve. */
    private CierreCaja cierreActual;
    private LocalDateTime generadoEn;
    private boolean ajustando;

    @FXML
    public void initialize() {
        configurarTabla();
        configurarSelectores();
        TablaUtil.selector(t -> {
            mostrarSelector();
            generar();
        }, tglDiario, tglMensual);
        mostrarSelector();
    }

    private void configurarTabla() {
        // VentasCajero es un record: sus accesores no siguen la convención getX de PropertyValueFactory.
        colCajero.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().nombre()));
        colRol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().rol()));
        colTickets.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().tickets()));
        colAnuladas.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().anuladas()));
        colTotal.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().total()));
        colTotal.setCellFactory(Formato.celdaMoneda());
        colTickets.getStyleClass().add("columna-numero");
        colAnuladas.getStyleClass().add("columna-numero");
        colParticipacion.getStyleClass().add("columna-numero");
        colParticipacion.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(
                totalCierre <= 0 ? 0 : c.getValue().total() * 100.0 / totalCierre));
        colParticipacion.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(Double valor, boolean empty) {
                super.updateItem(valor, empty);
                setText(empty || valor == null ? null : String.format(ES, "%.1f %%", valor));
            }
        });
    }

    private void configurarSelectores() {
        LocalDate hoy = LocalDate.now();
        dpDia.setConverter(HistorialVentasController.convertidorFecha());
        dpDia.setDayCellFactory(p -> new DateCell() {
            @Override
            public void updateItem(LocalDate dia, boolean empty) {
                super.updateItem(dia, empty);
                setDisable(empty || dia.isAfter(LocalDate.now()));
            }
        });
        dpDia.setValue(hoy);
        dpDia.valueProperty().addListener((o, a, b) -> generar());

        cbMes.setItems(FXCollections.observableArrayList(Month.values()));
        cbMes.setConverter(new StringConverter<>() {
            @Override
            public String toString(Month mes) {
                return mes == null ? "" : nombreMes(mes);
            }

            @Override
            public Month fromString(String texto) {
                return null;
            }
        });
        // Los meses futuros del año en curso se ven, pero no se pueden elegir.
        cbMes.setCellFactory(l -> new ListCell<>() {
            @Override
            protected void updateItem(Month mes, boolean empty) {
                super.updateItem(mes, empty);
                setText(empty || mes == null ? null : nombreMes(mes));
                setDisable(!empty && mes != null && esFuturo(mes, cbAnio.getValue()));
            }
        });
        List<Integer> anios = IntStream.rangeClosed(hoy.getYear() - ANIOS_ATRAS, hoy.getYear())
                .boxed().sorted((x, y) -> y - x).toList();
        cbAnio.setItems(FXCollections.observableArrayList(anios));
        cbMes.setValue(hoy.getMonth());
        cbAnio.setValue(hoy.getYear());

        cbMes.valueProperty().addListener((o, a, b) -> generar());
        cbAnio.valueProperty().addListener((o, a, anio) -> {
            if (anio != null && cbMes.getValue() != null && esFuturo(cbMes.getValue(), anio)) {
                ajustando = true;
                cbMes.setValue(LocalDate.now().getMonth());
                ajustando = false;
            }
            generar();
        });
    }

    private void mostrarSelector() {
        boolean diario = tglDiario.isSelected();
        selectorDia.setVisible(diario);
        selectorDia.setManaged(diario);
        selectorMes.setVisible(!diario);
        selectorMes.setManaged(!diario);
    }

    @Override
    public void refrescar() {
        generar();
    }

    @FXML
    private void actualizar() {
        generar();
    }

    private void generar() {
        if (ajustando) {
            return;
        }
        try {
            CierreCaja cierre;
            if (tglDiario.isSelected()) {
                cierre = reporteService.cierreDiario(dpDia.getValue());
                lblTituloCierre.setText("Cierre del " + dpDia.getValue().format(TITULO_DIA));
            } else {
                Month mes = cbMes.getValue();
                Integer anio = cbAnio.getValue();
                cierre = reporteService.cierreMensual(mes == null || anio == null ? null : YearMonth.of(anio, mes));
                boolean enCurso = YearMonth.of(anio, mes).equals(YearMonth.now());
                lblTituloCierre.setText("Cierre de " + YearMonth.of(anio, mes).format(TITULO_MES)
                        + (enCurso ? " (hasta hoy)" : ""));
            }
            mostrar(cierre);
        } catch (NegocioException e) {
            AlertaUtil.error("Cierre de caja", e.getMessage());
        }
    }

    private void mostrar(CierreCaja cierre) {
        ResumenVentas r = cierre.resumen();
        cierreActual = cierre;
        generadoEn = LocalDateTime.now();
        lblGenerado.setText("Generado el " + generadoEn.format(GENERADO) + usuarioGenerador()
                + " · del " + cierre.rango().desde().format(HistorialVentasController.FECHA)
                + " al " + cierre.rango().hasta().format(HistorialVentasController.FECHA));

        lblTotalVendido.setText(Formato.moneda(r.totalVendido()));
        lblTickets.setText(String.valueOf(r.tickets()));
        lblTicketPromedio.setText("Ticket promedio " + Formato.moneda(r.ticketPromedio()));
        lblAnuladas.setText(String.valueOf(r.anuladas()));
        lblMontoAnulado.setText(r.anuladas() == 0 ? "Ninguna en el periodo"
                : Formato.moneda(r.montoAnulado()) + " no cobrados (stock devuelto)");
        lblCompras.setText(Formato.moneda(r.totalCompras()));
        lblNumeroCompras.setText(r.numeroCompras() + (r.numeroCompras() == 1 ? " compra registrada"
                : " compras registradas"));
        lblGanancia.setText(Formato.moneda(r.ganancia()));
        lblMargen.setText(r.totalVendido() <= 0 ? "Sin ventas en el periodo"
                : String.format(ES, "Margen %.1f %% · ventas menos costo", r.margen()));
        lblFlujo.setText(Formato.moneda(r.totalVendido() - r.totalCompras()));

        totalCierre = r.totalVendido();
        tablaCajeros.setItems(FXCollections.observableArrayList(cierre.porCajero()));
        Listas.ranking(listaTop, cierre.topProductos(), "Sin ventas en este periodo.");
    }

    private static String usuarioGenerador() {
        return SesionUsuario.get() == null ? "" : " por " + SesionUsuario.get().getNombre();
    }

    /**
     * Exporta el cierre en pantalla: datos del periodo, resumen financiero, ventas por
     * cajero y más vendidos, en bloques separados por una fila vacía.
     */
    @FXML
    private void exportarCsv() {
        if (cierreActual == null) {
            AlertaUtil.advertencia("Exportar CSV", "Genere primero el cierre de caja.");
            return;
        }
        CierreCaja c = cierreActual;
        ResumenVentas r = c.resumen();
        boolean diario = c.tipo() == CierreCaja.Tipo.DIARIO;
        List<List<?>> filas = new ArrayList<>();
        filas.add(List.of("Cierre de caja", diario ? "Diario" : "Mensual"));
        filas.add(List.of("Periodo", lblTituloCierre.getText()));
        filas.add(List.of("Desde", c.rango().desde()));
        filas.add(List.of("Hasta", c.rango().hasta()));
        filas.add(List.of("Generado", generadoEn.format(GENERADO) + usuarioGenerador()));
        filas.add(List.of());
        filas.add(List.of("Concepto", "Valor"));
        filas.add(List.of("Total vendido (S/)", r.totalVendido()));
        filas.add(List.of("Tickets (ventas activas)", r.tickets()));
        filas.add(List.of("Ticket promedio (S/)", r.ticketPromedio()));
        filas.add(List.of("Ventas anuladas", r.anuladas()));
        filas.add(List.of("Monto anulado (S/)", r.montoAnulado()));
        filas.add(List.of("Compras a proveedores (S/)", r.totalCompras()));
        filas.add(List.of("Compras registradas", r.numeroCompras()));
        filas.add(List.of("Ganancia bruta estimada (S/)", r.ganancia()));
        filas.add(List.of("Margen (%)", Math.round(r.margen() * 10.0) / 10.0));
        filas.add(List.of("Ventas menos compras (S/)", Math.round((r.totalVendido() - r.totalCompras()) * 100.0) / 100.0));
        filas.add(List.of());
        filas.add(List.of("Ventas por cajero"));
        filas.add(List.of("Usuario", "Rol", "Tickets", "Anuladas", "Total vendido (S/)", "Participación (%)"));
        for (VentasCajero v : c.porCajero()) {
            double participacion = r.totalVendido() <= 0 ? 0 : v.total() * 100.0 / r.totalVendido();
            filas.add(List.of(v.nombre(), v.rol(), v.tickets(), v.anuladas(), v.total(),
                    Math.round(participacion * 10.0) / 10.0));
        }
        filas.add(List.of());
        filas.add(List.of("Más vendidos"));
        filas.add(List.of("Puesto", "Producto", "Unidades", "Monto (S/)"));
        int puesto = 1;
        for (ProductoVendido p : c.topProductos()) {
            filas.add(List.of(puesto++, p.nombre(), p.unidades(), p.monto()));
        }
        String nombre = diario ? "cierre-diario-" + c.rango().desde()
                : "cierre-mensual-" + YearMonth.from(c.rango().desde());
        CsvUtil.avisarGuardado(CsvUtil.guardar(tablaCajeros.getScene().getWindow(), "Exportar cierre de caja",
                nombre + ".csv", filas), "Cierre de caja exportado.");
    }

    private static boolean esFuturo(Month mes, Integer anio) {
        return anio != null && YearMonth.of(anio, mes).isAfter(YearMonth.now());
    }

    private static String nombreMes(Month mes) {
        String nombre = mes.getDisplayName(TextStyle.FULL_STANDALONE, ES);
        return nombre.substring(0, 1).toUpperCase(ES) + nombre.substring(1);
    }
}
