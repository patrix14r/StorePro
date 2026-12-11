package com.storepro.controller;

import com.storepro.model.Cliente;
import com.storepro.model.Comprobante;
import com.storepro.model.DetalleVenta;
import com.storepro.model.Producto;
import com.storepro.service.ClienteService;
import com.storepro.service.NegocioException;
import com.storepro.service.ProductoService;
import com.storepro.service.VentaService;
import com.storepro.util.AlertaUtil;
import com.storepro.util.Formato;
import com.storepro.util.TicketUtil;
import com.storepro.util.Validacion;
import com.storepro.util.ValidadorUI;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * Caja registradora. Solo maneja eventos de UI; las reglas (stock, cantidades,
 * totales) viven en {@link VentaService} y {@link ClienteService}.
 * <p>
 * Pensada para teclado y lector de código de barras: el buscador recibe el foco al
 * abrir la vista, Enter agrega 1 unidad del código exacto (o del único resultado),
 * F2 vuelve al buscador y F9 cobra.
 * <p>
 * El cobro no abre ventanas: la confirmación (con efectivo y vuelto) y el resumen de la
 * venta registrada se muestran en una capa encima de la vista, dentro de la misma
 * ventana. Así, en pantalla completa de macOS, nunca se salta a otro escritorio.
 */
public class CajaController implements Refrescable {

    /** Paso de la capa de cobro. */
    private enum Paso { NINGUNO, CONFIRMAR, EXITO }

    /** Venta recién cobrada: su N° y el pago en efectivo (no se guarda en la BD). */
    private record VentaCobrada(int idVenta, double efectivo, double vuelto) {
    }

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    /**
     * Tras cobrar, Enter/Esc no cierran el resumen durante este tiempo: un Enter repetido
     * (tecla mantenida o doble pulsación) no debe ocultar el vuelto antes de leerlo.
     */
    private static final long PAUSA_RESUMEN_MS = 600;

    @FXML private StackPane raiz;
    @FXML private HBox contenido;

    // ─── Catálogo ───────────────────────────────────────────────
    @FXML private TextField txtBuscarProducto;
    @FXML private Label lblAyudaBusqueda;
    @FXML private TableView<Producto> tablaProductos;
    @FXML private TableColumn<Producto, Integer> colProdId;
    @FXML private TableColumn<Producto, String> colProdCodigo;
    @FXML private TableColumn<Producto, String> colProdNombre;
    @FXML private TableColumn<Producto, Double> colProdPrecio;
    @FXML private TableColumn<Producto, Integer> colProdStock;

    // ─── Agregar ────────────────────────────────────────────────
    @FXML private TextField txtIdProducto;
    @FXML private TextField txtCantidad;
    @FXML private Label lblProductoSel;

    // ─── Carrito ────────────────────────────────────────────────
    @FXML private TableView<DetalleVenta> tablaCarrito;
    @FXML private TableColumn<DetalleVenta, String> colCartNombre;
    @FXML private TableColumn<DetalleVenta, Integer> colCartCant;
    @FXML private TableColumn<DetalleVenta, Double> colCartPrecio;
    @FXML private TableColumn<DetalleVenta, Double> colCartSubtotal;

    // ─── Cliente y total ────────────────────────────────────────
    @FXML private TextField txtDniCliente;
    @FXML private Label lblCliente;
    @FXML private Label lblItems;
    @FXML private Label lblTotal;

    // ─── Capa de cobro ──────────────────────────────────────────
    @FXML private StackPane capaCobro;
    @FXML private VBox dialogoConfirmar;
    @FXML private Label lblItemsCobro;
    @FXML private Label lblClienteCobro;
    @FXML private Label lblTotalCobro;
    @FXML private TextField txtEfectivo;
    @FXML private Label lblVuelto;
    @FXML private Button btnConfirmarCobro;
    @FXML private VBox dialogoExito;
    @FXML private Label lblTituloExito;
    @FXML private Label lblDetalleExito;
    @FXML private Label lblTotalExito;
    @FXML private Label lblEfectivoExito;
    @FXML private Label lblVueltoExito;
    @FXML private Button btnNuevaVenta;

    private final VentaService ventaService = new VentaService();
    private final ProductoService productoService = new ProductoService();
    private final ClienteService clienteService = new ClienteService();

    private final ObservableList<Producto> productos = FXCollections.observableArrayList();
    private final ObservableList<DetalleVenta> carrito = FXCollections.observableArrayList();
    private FilteredList<Producto> filtrada;

    private int idClienteActual = ClienteService.ID_PUBLICO_GENERAL;
    private String ultimoDniConsultado = "";

    private Paso paso = Paso.NINGUNO;
    private long resumenDesde;
    private VentaCobrada ultimaVenta;
    /** Boleta de la última venta, cargada al pedir imprimirla o guardarla. */
    private Comprobante ultimoComprobante;

    @FXML
    public void initialize() {
        TablaUtil.columnasProducto(colProdId, colProdCodigo, colProdNombre, null, colProdPrecio, colProdStock);
        TablaUtil.resaltarStockBajo(tablaProductos);
        filtrada = TablaUtil.enlazarFiltrado(tablaProductos, productos);
        txtBuscarProducto.textProperty().addListener((o, a, f) -> filtrada.setPredicate(p -> p.coincide(f)));

        colCartNombre.setCellValueFactory(new PropertyValueFactory<>("nombreProducto"));
        colCartCant.setCellValueFactory(new PropertyValueFactory<>("cantidad"));
        colCartPrecio.setCellValueFactory(new PropertyValueFactory<>("precioUnitario"));
        colCartPrecio.setCellFactory(Formato.celdaMoneda());
        colCartSubtotal.setCellValueFactory(new PropertyValueFactory<>("subtotal"));
        colCartSubtotal.setCellFactory(Formato.celdaMoneda());
        tablaCarrito.setItems(carrito);

        txtIdProducto.setTextFormatter(ValidadorUI.enteroPositivo());
        txtCantidad.setTextFormatter(ValidadorUI.enteroPositivo());
        txtDniCliente.setTextFormatter(ValidadorUI.dni());
        txtEfectivo.setTextFormatter(ValidadorUI.decimalPositivo());
        txtEfectivo.textProperty().addListener((o, a, b) -> actualizarVuelto());

        txtIdProducto.textProperty().addListener((o, a, b) -> mostrarProductoSeleccionado());
        txtDniCliente.textProperty().addListener((o, a, dni) -> {
            if (Validacion.esDni(dni) && !dni.equals(ultimoDniConsultado)) {
                ultimoDniConsultado = dni;
                Platform.runLater(() -> buscarOcrearCliente(dni));
            } else if (!Validacion.esDni(dni)) {
                ultimoDniConsultado = "";
                establecerPublicoGeneral();
            }
        });

        configurarTeclado();
        mostrarAyudaBusqueda();
        establecerPublicoGeneral();
        actualizarTotales();
    }

    /** Atajos de la vista (activos solo mientras Caja tiene el foco). */
    private void configurarTeclado() {
        raiz.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (paso != Paso.NINGUNO) {
                tecladoCapa(e);
                return;
            }
            if (e.getCode() == KeyCode.F2) {
                enfocarBuscador();
                e.consume();
            } else if (e.getCode() == KeyCode.F9) {
                e.consume();
                cobrar();
            }
        });
        txtBuscarProducto.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.DOWN && !filtrada.isEmpty()) {
                tablaProductos.requestFocus();
                tablaProductos.getSelectionModel().selectFirst();
                e.consume();
            } else if (e.getCode() == KeyCode.ESCAPE) {
                txtBuscarProducto.clear();
                e.consume();
            }
        });
        tablaProductos.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            Producto sel = tablaProductos.getSelectionModel().getSelectedItem();
            if (e.getCode() == KeyCode.ENTER && sel != null) {
                e.consume();
                agregarUnidad(sel);
            }
        });
        txtBuscarProducto.textProperty().addListener((o, a, b) -> mostrarAyudaBusqueda());
        // Con el resumen abierto, escanear o escribir un producto empieza la siguiente venta.
        raiz.addEventFilter(KeyEvent.KEY_TYPED, e -> {
            String c = e.getCharacter();
            if (paso == Paso.EXITO && c != null && c.length() == 1 && Character.isLetterOrDigit(c.charAt(0))) {
                e.consume();
                nuevaVenta();
                txtBuscarProducto.setText(c);
                txtBuscarProducto.end();
            }
        });
    }

    /**
     * Teclado de la capa de cobro. Confirmar: Enter o F9 cobran, Esc vuelve.
     * Resumen: Enter o Esc empiezan una nueva venta. Si el foco está en un botón,
     * Enter lo pulsa.
     */
    private void tecladoCapa(KeyEvent e) {
        KeyCode tecla = e.getCode();
        if (paso == Paso.EXITO && (tecla == KeyCode.ENTER || tecla == KeyCode.ESCAPE)
                && System.currentTimeMillis() - resumenDesde < PAUSA_RESUMEN_MS) {
            e.consume();
            return;
        }
        if (tecla == KeyCode.ENTER) {
            e.consume();
            Node foco = raiz.getScene() == null ? null : raiz.getScene().getFocusOwner();
            if (foco instanceof Button b && !b.isDisabled()) {
                b.fire();
            } else if (paso == Paso.CONFIRMAR) {
                confirmarCobro();
            } else {
                nuevaVenta();
            }
        } else if (tecla == KeyCode.ESCAPE) {
            e.consume();
            if (paso == Paso.CONFIRMAR) {
                cancelarCobro();
            } else {
                nuevaVenta();
            }
        } else if (tecla == KeyCode.F9) {
            e.consume();
            if (paso == Paso.CONFIRMAR) {
                confirmarCobro();
            }
        } else if (tecla == KeyCode.F2) {
            e.consume();
            if (paso == Paso.EXITO) {
                nuevaVenta();
            }
        }
    }

    private void enfocarBuscador() {
        txtBuscarProducto.requestFocus();
        txtBuscarProducto.selectAll();
    }

    @Override
    public void refrescar() {
        try {
            productos.setAll(productoService.listarTodos());
        } catch (NegocioException e) {
            AlertaUtil.error("Caja", e.getMessage());
        }
        mostrarProductoSeleccionado();
        Platform.runLater(() -> {
            if (paso == Paso.NINGUNO) {
                enfocarBuscador();
            }
        });
    }

    // ════════════════════════════════════════════════════════════
    //  EVENTOS
    // ════════════════════════════════════════════════════════════

    @FXML
    private void seleccionarProducto(MouseEvent event) {
        Producto sel = tablaProductos.getSelectionModel().getSelectedItem();
        if (sel == null) {
            return;
        }
        txtIdProducto.setText(String.valueOf(sel.getIdProducto()));
        if (event.getClickCount() >= 2) {
            agregarUnidad(sel);
        } else {
            txtCantidad.requestFocus();
        }
    }

    /**
     * Enter en el buscador: agrega el producto cuyo código de barras o ID coincide
     * exactamente con lo escrito (flujo del escáner) o, si no, el único resultado
     * del filtro. Con varios resultados, pasa el foco a la lista para elegir.
     */
    @FXML
    private void agregarDesdeBusqueda() {
        String texto = txtBuscarProducto.getText() == null ? "" : txtBuscarProducto.getText().trim();
        if (texto.isEmpty()) {
            return;
        }
        Optional<Producto> exacto = productos.stream()
                .filter(p -> texto.equals(p.getCodigoBarras()) || texto.equals(String.valueOf(p.getIdProducto())))
                .findFirst();
        Producto elegido = exacto.orElse(filtrada.size() == 1 ? filtrada.get(0) : null);
        if (elegido != null) {
            if (agregarUnidad(elegido)) {
                txtBuscarProducto.clear();
            }
            return;
        }
        if (!filtrada.isEmpty()) {
            tablaProductos.requestFocus();
            tablaProductos.getSelectionModel().selectFirst();
        }
    }

    /** Agrega el producto con la cantidad escrita (1 si está vacía). */
    private boolean agregarUnidad(Producto p) {
        txtIdProducto.setText(String.valueOf(p.getIdProducto()));
        if (txtCantidad.getText().isBlank()) {
            txtCantidad.setText("1");
        }
        return agregar();
    }

    @FXML
    private void agregarCarrito() {
        agregar();
    }

    private boolean agregar() {
        try {
            int id = ValidadorUI.leerEnteroPositivo(txtIdProducto, "el ID del producto");
            int cant = ValidadorUI.leerEnteroPositivo(txtCantidad, "la cantidad");
            Producto p = ventaService.validarAgregar(id, cant, carrito);

            Optional<DetalleVenta> existente = carrito.stream()
                    .filter(d -> d.getIdProducto() == id).findFirst();
            if (existente.isPresent()) {
                existente.get().setCantidad(existente.get().getCantidad() + cant);
                tablaCarrito.refresh();
            } else {
                carrito.add(new DetalleVenta(p.getIdProducto(), p.getNombre(), cant, p.getPrecioVenta()));
            }
            actualizarTotales();
            txtIdProducto.clear();
            txtCantidad.clear();
            enfocarBuscador();
            return true;
        } catch (NegocioException e) {
            AlertaUtil.advertencia("No se puede agregar", e.getMessage());
            return false;
        }
    }

    @FXML
    private void quitarDelCarrito() {
        DetalleVenta sel = tablaCarrito.getSelectionModel().getSelectedItem();
        if (sel == null) {
            AlertaUtil.advertencia("Sin selección", "Seleccione un producto del carrito.");
            return;
        }
        carrito.remove(sel);
        actualizarTotales();
    }

    @FXML
    private void vaciarCarrito() {
        if (!carrito.isEmpty() && AlertaUtil.confirmar("Vaciar carrito", "¿Quitar todos los productos del carrito?")) {
            carrito.clear();
            actualizarTotales();
        }
    }

    /** F9 o botón Cobrar: abre la confirmación con el total, el efectivo y el vuelto. */
    @FXML
    private void cobrar() {
        if (paso == Paso.CONFIRMAR) {
            confirmarCobro();
            return;
        }
        if (paso == Paso.EXITO) {
            return;
        }
        if (carrito.isEmpty()) {
            AlertaUtil.advertencia("Carrito vacío", "Agregue productos al carrito antes de cobrar.");
            return;
        }
        lblItemsCobro.setText(lblItems.getText());
        lblClienteCobro.setText(lblCliente.getText());
        lblTotalCobro.setText(Formato.moneda(ventaService.calcularTotal(carrito)));
        txtEfectivo.clear();
        actualizarVuelto();
        mostrarPaso(Paso.CONFIRMAR);
        Platform.runLater(txtEfectivo::requestFocus);
    }

    @FXML
    private void cancelarCobro() {
        mostrarPaso(Paso.NINGUNO);
        enfocarBuscador();
    }

    /** Registra la venta y muestra el resumen con el N° de venta, el total y el vuelto. */
    @FXML
    private void confirmarCobro() {
        if (paso != Paso.CONFIRMAR) {
            return;
        }
        double total = ventaService.calcularTotal(carrito);
        Double recibido;
        double vuelto;
        try {
            recibido = leerEfectivo();
            vuelto = VentaService.calcularVuelto(total, recibido);
        } catch (NegocioException e) {
            mostrarVuelto(e.getMessage(), "hint-error");
            txtEfectivo.requestFocus();
            return;
        }
        String cliente = lblCliente.getText();
        try {
            int idVenta = ventaService.registrarVenta(carrito, idClienteActual);
            ultimaVenta = new VentaCobrada(idVenta, recibido == null ? total : recibido, vuelto);
            ultimoComprobante = null;

            lblTituloExito.setText("Venta N° " + idVenta + " registrada");
            lblDetalleExito.setText(cliente + " · " + LocalTime.now().format(HORA));
            lblTotalExito.setText(Formato.moneda(total));
            lblEfectivoExito.setText(recibido == null ? "Pago exacto" : Formato.moneda(recibido));
            lblVueltoExito.setText(Formato.moneda(vuelto));

            carrito.clear();
            txtDniCliente.clear();
            establecerPublicoGeneral();
            actualizarTotales();
            mostrarPaso(Paso.EXITO);
            refrescar();
            Platform.runLater(btnNuevaVenta::requestFocus);
        } catch (VentaService.PrecioCambiadoException e) {
            // El administrador cambió un precio con la venta abierta: se actualiza el carrito
            // con el precio vigente y se vuelve a la confirmación con el total nuevo.
            refrescar();
            sincronizarPrecios();
            AlertaUtil.advertencia("Precio actualizado", e.getMessage());
            mostrarPaso(Paso.NINGUNO);
            cobrar();
        } catch (NegocioException e) {
            mostrarPaso(Paso.NINGUNO);
            AlertaUtil.error("No se pudo cobrar", e.getMessage());
            refrescar();
        }
    }

    /** Pone en el carrito el precio vigente del catálogo (recién recargado). */
    private void sincronizarPrecios() {
        for (DetalleVenta d : carrito) {
            productos.stream().filter(p -> p.getIdProducto() == d.getIdProducto()).findFirst()
                    .ifPresent(p -> d.setPrecioUnitario(p.getPrecioVenta()));
        }
        tablaCarrito.refresh();
        actualizarTotales();
    }

    @FXML
    private void nuevaVenta() {
        mostrarPaso(Paso.NINGUNO);
        enfocarBuscador();
    }

    @FXML
    private void imprimirBoleta() {
        comprobante().ifPresent(c -> TicketUtil.imprimir(c, ventana()));
        btnNuevaVenta.requestFocus();
    }

    @FXML
    private void guardarComprobante() {
        comprobante().ifPresent(c -> TicketUtil.guardar(c, ventana()));
        btnNuevaVenta.requestFocus();
    }

    /** Boleta de la venta recién cobrada, con el efectivo y el vuelto del momento. */
    private Optional<Comprobante> comprobante() {
        if (ultimaVenta == null) {
            return Optional.empty();
        }
        if (ultimoComprobante == null) {
            try {
                ultimoComprobante = ventaService.comprobante(ultimaVenta.idVenta())
                        .conPago(ultimaVenta.efectivo(), ultimaVenta.vuelto());
            } catch (NegocioException e) {
                AlertaUtil.error("Boleta", "La venta N° " + ultimaVenta.idVenta()
                        + " quedó registrada, pero no se pudo preparar su boleta.\n" + e.getMessage());
                return Optional.empty();
            }
        }
        return Optional.of(ultimoComprobante);
    }

    private Window ventana() {
        return raiz.getScene() == null ? null : raiz.getScene().getWindow();
    }

    private void mostrarPaso(Paso nuevo) {
        if (nuevo == Paso.EXITO && paso != Paso.EXITO) {
            resumenDesde = System.currentTimeMillis();
        }
        paso = nuevo;
        boolean capa = nuevo != Paso.NINGUNO;
        capaCobro.setVisible(capa);
        dialogoConfirmar.setVisible(nuevo == Paso.CONFIRMAR);
        dialogoExito.setVisible(nuevo == Paso.EXITO);
        // La venta queda debajo, inactiva: ni el mouse ni el Tab llegan a ella.
        contenido.setDisable(capa);
    }

    /** Efectivo escrito, o {@code null} si se dejó vacío (pago exacto). */
    private Double leerEfectivo() {
        String txt = txtEfectivo.getText() == null ? "" : txtEfectivo.getText().trim();
        if (txt.isEmpty()) {
            return null;
        }
        try {
            return Double.parseDouble(txt);
        } catch (NumberFormatException e) {
            throw new NegocioException("Escriba el efectivo recibido como un monto, por ejemplo 50 o 20.50.");
        }
    }

    /** Vuelto en vivo mientras se escribe el efectivo recibido. */
    private void actualizarVuelto() {
        if (carrito.isEmpty()) {
            return;
        }
        double total = ventaService.calcularTotal(carrito);
        try {
            Double recibido = leerEfectivo();
            double vuelto = VentaService.calcularVuelto(total, recibido);
            if (recibido == null) {
                mostrarVuelto("Sin monto: se registra como pago exacto.", "hint");
            } else {
                mostrarVuelto("Vuelto: " + Formato.moneda(vuelto), "hint-ok");
            }
            btnConfirmarCobro.setDisable(false);
        } catch (NegocioException e) {
            mostrarVuelto(e.getMessage(), "hint-error");
            btnConfirmarCobro.setDisable(true);
        }
        btnConfirmarCobro.setText("Cobrar " + Formato.moneda(total));
    }

    private void mostrarVuelto(String texto, String estilo) {
        lblVuelto.setText(texto);
        lblVuelto.getStyleClass().setAll("label", estilo);
    }

    // ════════════════════════════════════════════════════════════
    //  LÓGICA DE UI
    // ════════════════════════════════════════════════════════════

    private void buscarOcrearCliente(String dni) {
        try {
            Optional<Cliente> c = clienteService.buscarPorDni(dni);
            if (c.isPresent()) {
                establecerCliente(c.get());
                return;
            }
            if (!AlertaUtil.confirmar("Nuevo cliente", "No existe un cliente con DNI " + dni
                    + ".\n¿Desea registrarlo?")) {
                txtDniCliente.clear();
                return;
            }
            Optional<String> nombre = AlertaUtil.pedirTexto("Nuevo cliente", "Nombre completo:", null);
            if (nombre.isEmpty() || nombre.get().isEmpty()) {
                txtDniCliente.clear();
                return;
            }
            Optional<String> telefono = AlertaUtil.pedirTexto("Nuevo cliente",
                    "Teléfono (9 dígitos, opcional):", ValidadorUI.telefono());
            Cliente nuevo = clienteService.registrar(dni, nombre.get(), telefono.orElse(""));
            establecerCliente(nuevo);
            AlertaUtil.info("Cliente registrado", "Cliente «" + nuevo.getNombre() + "» registrado correctamente.");
        } catch (NegocioException e) {
            AlertaUtil.error("Cliente", e.getMessage());
            txtDniCliente.clear();
        }
    }

    private void establecerCliente(Cliente c) {
        idClienteActual = c.getId();
        String tel = c.getTelefono() == null || c.getTelefono().isBlank() ? "" : " · " + c.getTelefono();
        lblCliente.setText(c.getNombre() + tel);
    }

    private void establecerPublicoGeneral() {
        idClienteActual = ClienteService.ID_PUBLICO_GENERAL;
        lblCliente.setText(ClienteService.NOMBRE_PUBLICO_GENERAL);
    }

    private void mostrarProductoSeleccionado() {
        String txt = txtIdProducto.getText();
        if (txt == null || txt.isBlank()) {
            lblProductoSel.setText("Seleccione un producto del catálogo o ingrese su ID");
            lblProductoSel.getStyleClass().setAll("label", "hint");
            return;
        }
        int id = Integer.parseInt(txt);
        Optional<Producto> p = productos.stream().filter(x -> x.getIdProducto() == id).findFirst();
        if (p.isPresent()) {
            lblProductoSel.setText(p.get().getNombre() + " · " + Formato.moneda(p.get().getPrecioVenta())
                    + " · Stock: " + p.get().getStock());
            lblProductoSel.getStyleClass().setAll("label", "hint-ok");
        } else {
            lblProductoSel.setText("No existe un producto con ID " + id);
            lblProductoSel.getStyleClass().setAll("label", "hint-error");
        }
    }

    private void mostrarAyudaBusqueda() {
        String texto = txtBuscarProducto.getText();
        if (texto == null || texto.isBlank()) {
            lblAyudaBusqueda.setText("Enter agrega 1 unidad · Flecha abajo para elegir de la lista · F9 cobra");
        } else if (filtrada.isEmpty()) {
            lblAyudaBusqueda.setText("No hay productos que coincidan con «" + texto.trim() + "».");
        } else if (filtrada.size() == 1) {
            lblAyudaBusqueda.setText("Enter agrega 1 unidad de " + filtrada.get(0).getNombre() + ".");
        } else {
            lblAyudaBusqueda.setText(filtrada.size() + " coincidencias. Flecha abajo para elegir y Enter para agregar.");
        }
    }

    private void actualizarTotales() {
        int unidades = carrito.stream().mapToInt(DetalleVenta::getCantidad).sum();
        lblItems.setText(carrito.isEmpty() ? "Sin productos"
                : carrito.size() + (carrito.size() == 1 ? " producto · " : " productos · ")
                + unidades + (unidades == 1 ? " unidad" : " unidades"));
        lblTotal.setText(Formato.moneda(ventaService.calcularTotal(carrito)));
    }
}
