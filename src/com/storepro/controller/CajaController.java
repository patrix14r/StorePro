package com.storepro.controller;

import com.storepro.model.Cliente;
import com.storepro.model.DetalleVenta;
import com.storepro.model.Producto;
import com.storepro.service.ClienteService;
import com.storepro.service.NegocioException;
import com.storepro.service.ProductoService;
import com.storepro.service.VentaService;
import com.storepro.util.AlertaUtil;
import com.storepro.util.Formato;
import com.storepro.util.Validacion;
import com.storepro.util.ValidadorUI;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;

import java.util.Optional;

/**
 * Caja registradora. Solo maneja eventos de UI; las reglas (stock, cantidades,
 * totales) viven en {@link VentaService} y {@link ClienteService}.
 * <p>
 * Pensada para teclado y lector de código de barras: el buscador recibe el foco al
 * abrir la vista, Enter agrega 1 unidad del código exacto (o del único resultado),
 * F2 vuelve al buscador y F9 cobra.
 */
public class CajaController implements Refrescable {

    @FXML private HBox raiz;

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

    private final VentaService ventaService = new VentaService();
    private final ProductoService productoService = new ProductoService();
    private final ClienteService clienteService = new ClienteService();

    private final ObservableList<Producto> productos = FXCollections.observableArrayList();
    private final ObservableList<DetalleVenta> carrito = FXCollections.observableArrayList();
    private FilteredList<Producto> filtrada;

    private int idClienteActual = ClienteService.ID_PUBLICO_GENERAL;
    private String ultimoDniConsultado = "";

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
        Platform.runLater(this::enfocarBuscador);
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

    @FXML
    private void cobrar() {
        if (carrito.isEmpty()) {
            AlertaUtil.advertencia("Carrito vacío", "Agregue productos al carrito antes de cobrar.");
            return;
        }
        double total = ventaService.calcularTotal(carrito);
        if (!AlertaUtil.confirmar("Confirmar cobro", "Cliente: " + lblCliente.getText()
                + "\nTotal a cobrar: " + Formato.moneda(total))) {
            return;
        }
        try {
            int idVenta = ventaService.registrarVenta(carrito, idClienteActual);
            AlertaUtil.info("Venta registrada", "Venta N° " + idVenta + " cobrada con éxito.\nTotal: "
                    + Formato.moneda(total));
            carrito.clear();
            txtDniCliente.clear();
            establecerPublicoGeneral();
            actualizarTotales();
            refrescar();
        } catch (NegocioException e) {
            AlertaUtil.error("No se pudo cobrar", e.getMessage());
            refrescar();
        }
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
