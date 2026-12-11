package com.storepro.controller;

import com.storepro.model.DetalleVenta;
import com.storepro.model.Producto;
import com.storepro.model.Proveedor;
import com.storepro.model.ProveedorProducto;
import com.storepro.service.CompraService;
import com.storepro.service.NegocioException;
import com.storepro.service.ProductoService;
import com.storepro.service.ProveedorService;
import com.storepro.util.AlertaUtil;
import com.storepro.util.Formato;
import com.storepro.util.ValidadorUI;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Compras a proveedores. Integra la relación proveedor_producto para mostrar
 * qué proveedores venden cada producto y sugerir su precio referencial.
 */
public class ComprasController implements Refrescable {

    // ─── Catálogo ───────────────────────────────────────────────
    @FXML private TextField txtBuscarProducto;
    @FXML private CheckBox chkSoloProveedor;
    @FXML private TableView<Producto> tablaProductos;
    @FXML private TableColumn<Producto, Integer> colProdId;
    @FXML private TableColumn<Producto, String> colProdCodigo;
    @FXML private TableColumn<Producto, String> colProdNombre;
    @FXML private TableColumn<Producto, Double> colProdPrecio;
    @FXML private TableColumn<Producto, Integer> colProdStock;

    // ─── Formulario ─────────────────────────────────────────────
    @FXML private ComboBox<Proveedor> cbxProveedores;
    @FXML private TextField txtIdProducto;
    @FXML private TextField txtCantidad;
    @FXML private TextField txtPrecioCompra;
    @FXML private Label lblProductoSel;

    // ─── Proveedores del producto (proveedor_producto) ──────────
    @FXML private TableView<ProveedorProducto> tablaProveedoresProducto;
    @FXML private TableColumn<ProveedorProducto, String> colPpProveedor;
    @FXML private TableColumn<ProveedorProducto, Double> colPpPrecio;

    // ─── Carrito ────────────────────────────────────────────────
    @FXML private TableView<DetalleVenta> tablaCarritoCompra;
    @FXML private TableColumn<DetalleVenta, String> colCartNombre;
    @FXML private TableColumn<DetalleVenta, Integer> colCartCant;
    @FXML private TableColumn<DetalleVenta, Double> colCartCosto;
    @FXML private TableColumn<DetalleVenta, Double> colCartSubtotal;
    @FXML private Label lblTotalCompra;

    private final CompraService compraService = new CompraService();
    private final ProductoService productoService = new ProductoService();
    private final ProveedorService proveedorService = new ProveedorService();

    private final ObservableList<Producto> productos = FXCollections.observableArrayList();
    private final ObservableList<DetalleVenta> carrito = FXCollections.observableArrayList();
    private final Set<Integer> idsDelProveedor = new HashSet<>();
    private FilteredList<Producto> filtrada;

    /** Evita registrar dos veces la misma compra con un doble clic. */
    private boolean procesando;

    @FXML
    public void initialize() {
        TablaUtil.columnasProducto(colProdId, colProdCodigo, colProdNombre, null, null, colProdStock);
        colProdPrecio.setCellValueFactory(new PropertyValueFactory<>("precioCompra"));
        colProdPrecio.setCellFactory(Formato.celdaMoneda());
        TablaUtil.resaltarStockBajo(tablaProductos);
        filtrada = TablaUtil.enlazarFiltrado(tablaProductos, productos);
        txtBuscarProducto.textProperty().addListener((o, a, b) -> aplicarFiltro());
        chkSoloProveedor.selectedProperty().addListener((o, a, b) -> aplicarFiltro());

        colPpProveedor.setCellValueFactory(new PropertyValueFactory<>("razonSocial"));
        colPpPrecio.setCellValueFactory(new PropertyValueFactory<>("precioReferencial"));
        colPpPrecio.setCellFactory(Formato.celdaMoneda());
        tablaProveedoresProducto.setPlaceholder(new Label("Seleccione un producto para ver qué proveedores lo venden"));
        tablaProveedoresProducto.getSelectionModel().selectedItemProperty().addListener((o, a, pp) -> {
            if (pp != null) {
                seleccionarProveedor(pp.getIdProveedor());
                txtPrecioCompra.setText(formatoPrecio(pp.getPrecioReferencial()));
            }
        });

        colCartNombre.setCellValueFactory(new PropertyValueFactory<>("nombreProducto"));
        colCartCant.setCellValueFactory(new PropertyValueFactory<>("cantidad"));
        colCartCosto.setCellValueFactory(new PropertyValueFactory<>("precioUnitario"));
        colCartCosto.setCellFactory(Formato.celdaMoneda());
        colCartSubtotal.setCellValueFactory(new PropertyValueFactory<>("subtotal"));
        colCartSubtotal.setCellFactory(Formato.celdaMoneda());
        tablaCarritoCompra.setItems(carrito);

        txtIdProducto.setTextFormatter(ValidadorUI.enteroPositivo());
        txtCantidad.setTextFormatter(ValidadorUI.enteroPositivo());
        txtPrecioCompra.setTextFormatter(ValidadorUI.decimalPositivo());

        txtIdProducto.textProperty().addListener((o, a, b) -> actualizarProductoSeleccionado());
        cbxProveedores.valueProperty().addListener((o, a, prov) -> cambiarProveedor(prov));

        actualizarTotal();
    }

    @Override
    public void refrescar() {
        try {
            productos.setAll(productoService.listarTodos());
            Proveedor actual = cbxProveedores.getValue();
            cbxProveedores.getItems().setAll(proveedorService.listar());
            if (actual != null) {
                seleccionarProveedor(actual.getIdProveedor());
            }
        } catch (NegocioException e) {
            AlertaUtil.error("Compras", e.getMessage());
        }
        actualizarProductoSeleccionado();
    }

    // ════════════════════════════════════════════════════════════
    //  EVENTOS
    // ════════════════════════════════════════════════════════════

    @FXML
    private void seleccionarProducto() {
        Producto sel = tablaProductos.getSelectionModel().getSelectedItem();
        if (sel != null) {
            txtIdProducto.setText(String.valueOf(sel.getIdProducto()));
            txtCantidad.requestFocus();
        }
    }

    @FXML
    private void nuevoProveedor() {
        Optional<String> ruc = AlertaUtil.pedirTexto("Nuevo proveedor", "RUC (11 dígitos):", ValidadorUI.ruc());
        if (ruc.isEmpty()) {
            return;
        }
        Optional<String> razon = AlertaUtil.pedirTexto("Nuevo proveedor", "Razón social:", null);
        if (razon.isEmpty()) {
            return;
        }
        Optional<String> tel = AlertaUtil.pedirTexto("Nuevo proveedor", "Teléfono (9 dígitos, opcional):",
                ValidadorUI.telefono());
        try {
            Proveedor p = proveedorService.registrar(ruc.get(), razon.get(), tel.orElse(""));
            refrescar();
            cbxProveedores.getItems().stream()
                    .filter(x -> x.getRuc().equals(p.getRuc()))
                    .findFirst().ifPresent(cbxProveedores::setValue);
            AlertaUtil.info("Proveedor registrado", "«" + p.getRazonSocial() + "» registrado correctamente.");
        } catch (NegocioException e) {
            AlertaUtil.error("Nuevo proveedor", e.getMessage());
        }
    }

    @FXML
    private void agregarAlCarrito() {
        try {
            int id = ValidadorUI.leerEnteroPositivo(txtIdProducto, "el ID del producto");
            int cant = ValidadorUI.leerEnteroPositivo(txtCantidad, "la cantidad");
            double costo = ValidadorUI.leerDecimalPositivo(txtPrecioCompra, "el precio de costo");
            // Valida contra la BD que el producto exista antes de agregarlo.
            Producto p = compraService.validarItem(id, cant, costo);

            Optional<DetalleVenta> existente = carrito.stream()
                    .filter(d -> d.getIdProducto() == id && d.getPrecioUnitario() == costo).findFirst();
            if (existente.isPresent()) {
                existente.get().setCantidad(existente.get().getCantidad() + cant);
                tablaCarritoCompra.refresh();
            } else {
                carrito.add(new DetalleVenta(p.getIdProducto(), p.getNombre(), cant, costo));
            }
            actualizarTotal();
            txtIdProducto.clear();
            txtCantidad.clear();
            txtPrecioCompra.clear();
        } catch (NegocioException e) {
            AlertaUtil.advertencia("No se puede agregar", e.getMessage());
        }
    }

    @FXML
    private void quitarDelCarrito() {
        DetalleVenta sel = tablaCarritoCompra.getSelectionModel().getSelectedItem();
        if (sel == null) {
            AlertaUtil.advertencia("Sin selección", "Seleccione un producto del carrito.");
            return;
        }
        carrito.remove(sel);
        actualizarTotal();
    }

    @FXML
    private void procesarCompra() {
        if (procesando) {
            return; // doble clic: la primera compra aún se está registrando
        }
        Proveedor prov = cbxProveedores.getValue();
        if (prov == null) {
            AlertaUtil.advertencia("Sin proveedor", "Seleccione el proveedor de la compra.");
            return;
        }
        if (carrito.isEmpty()) {
            AlertaUtil.advertencia("Carrito vacío", "Agregue productos a la compra.");
            return;
        }
        double total = compraService.calcularTotal(carrito);
        procesando = true;
        try {
            if (!AlertaUtil.confirmar("Confirmar compra", "Proveedor: " + prov.getRazonSocial()
                    + "\nTotal: " + Formato.moneda(total))) {
                return;
            }
            int idCompra = compraService.registrarCompra(prov.getIdProveedor(), carrito);
            // El carrito se vacía ANTES de mostrar el aviso: mientras el aviso está abierto,
            // un segundo clic ya no puede volver a registrar la misma compra.
            carrito.clear();
            actualizarTotal();
            cambiarProveedor(prov);
            refrescar();
            AlertaUtil.info("Compra registrada", "Compra N° " + idCompra
                    + " registrada. El stock fue actualizado.");
        } catch (NegocioException e) {
            AlertaUtil.error("No se pudo registrar la compra", e.getMessage());
        } finally {
            procesando = false;
        }
    }

    // ════════════════════════════════════════════════════════════
    //  LÓGICA DE UI
    // ════════════════════════════════════════════════════════════

    private void cambiarProveedor(Proveedor prov) {
        idsDelProveedor.clear();
        if (prov != null) {
            try {
                compraService.productosDeProveedor(prov.getIdProveedor())
                        .forEach(pp -> idsDelProveedor.add(pp.getIdProducto()));
            } catch (NegocioException e) {
                AlertaUtil.error("Compras", e.getMessage());
            }
        }
        aplicarFiltro();
        sugerirPrecio();
    }

    private void aplicarFiltro() {
        String filtro = txtBuscarProducto.getText();
        boolean soloProv = chkSoloProveedor.isSelected() && cbxProveedores.getValue() != null;
        filtrada.setPredicate(p -> p.coincide(filtro) && (!soloProv || idsDelProveedor.contains(p.getIdProducto())));
    }

    private void actualizarProductoSeleccionado() {
        String txt = txtIdProducto.getText();
        if (txt == null || txt.isBlank()) {
            lblProductoSel.setText("Seleccione un producto o ingrese su ID");
            lblProductoSel.getStyleClass().setAll("label", "hint");
            tablaProveedoresProducto.getItems().clear();
            return;
        }
        int id = Integer.parseInt(txt);
        Optional<Producto> p = productos.stream().filter(x -> x.getIdProducto() == id).findFirst();
        if (p.isEmpty()) {
            lblProductoSel.setText("No existe un producto con ID " + id);
            lblProductoSel.getStyleClass().setAll("label", "hint-error");
            tablaProveedoresProducto.getItems().clear();
            return;
        }
        lblProductoSel.setText(p.get().getNombre() + " · Stock actual: " + p.get().getStock());
        lblProductoSel.getStyleClass().setAll("label", "hint-ok");
        try {
            tablaProveedoresProducto.getItems().setAll(compraService.proveedoresDeProducto(id));
        } catch (NegocioException e) {
            tablaProveedoresProducto.getItems().clear();
        }
        sugerirPrecio();
    }

    /** Sugiere el precio referencial del proveedor elegido o, si no lo hay, el último costo del producto. */
    private void sugerirPrecio() {
        String txt = txtIdProducto.getText();
        if (txt == null || txt.isBlank()) {
            return;
        }
        int id = Integer.parseInt(txt);
        Proveedor prov = cbxProveedores.getValue();
        List<ProveedorProducto> ofertas = tablaProveedoresProducto.getItems();
        Optional<ProveedorProducto> oferta = prov == null ? Optional.empty()
                : ofertas.stream().filter(pp -> pp.getIdProveedor() == prov.getIdProveedor()).findFirst();
        if (oferta.isPresent()) {
            txtPrecioCompra.setText(formatoPrecio(oferta.get().getPrecioReferencial()));
        } else {
            productos.stream().filter(x -> x.getIdProducto() == id).findFirst()
                    .ifPresent(x -> txtPrecioCompra.setText(formatoPrecio(x.getPrecioCompra())));
        }
    }

    private void seleccionarProveedor(int idProveedor) {
        cbxProveedores.getItems().stream()
                .filter(p -> p.getIdProveedor() == idProveedor)
                .findFirst().ifPresent(cbxProveedores::setValue);
    }

    private static String formatoPrecio(double valor) {
        return String.format(Locale.US, "%.2f", valor);
    }

    private void actualizarTotal() {
        lblTotalCompra.setText(Formato.moneda(compraService.calcularTotal(carrito)));
    }
}
