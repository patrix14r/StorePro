package com.storepro.controller;

import com.storepro.model.Producto;
import com.storepro.model.Venta;
import com.storepro.service.NegocioException;
import com.storepro.service.ProductoService;
import com.storepro.service.VentaService;
import com.storepro.util.AlertaUtil;
import com.storepro.util.Formato;
import com.storepro.util.ValidadorUI;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;

import java.util.Locale;
import java.util.Optional;

/**
 * Mantenimiento de productos (con autocompletado por ID o selección) e historial
 * de ventas con anulación (restituye stock).
 */
public class MantenimientoController implements Refrescable {

    // ─── Productos ──────────────────────────────────────────────
    @FXML private TextField txtBuscarProducto;
    @FXML private TableView<Producto> tablaProductos;
    @FXML private TableColumn<Producto, Integer> colProdId;
    @FXML private TableColumn<Producto, String> colProdNombre;
    @FXML private TableColumn<Producto, Double> colProdPrecio;
    @FXML private TableColumn<Producto, Integer> colProdStock;

    // ─── Formulario de edición ──────────────────────────────────
    @FXML private TextField txtIdEdit;
    @FXML private TextField txtNomEdit;
    @FXML private TextField txtPreEdit;
    @FXML private TextField txtStockEdit;
    @FXML private Label lblEstadoProducto;
    @FXML private Label lblCosto;
    @FXML private Button btnActualizar;

    // ─── Historial ──────────────────────────────────────────────
    @FXML private TableView<Venta> tablaHistorial;
    @FXML private TableColumn<Venta, Integer> colIdVenta;
    @FXML private TableColumn<Venta, String> colFecha;
    @FXML private TableColumn<Venta, String> colCajero;
    @FXML private TableColumn<Venta, String> colCliente;
    @FXML private TableColumn<Venta, Double> colTotal;

    private final ProductoService productoService = new ProductoService();
    private final VentaService ventaService = new VentaService();
    private final ObservableList<Producto> productos = FXCollections.observableArrayList();
    private FilteredList<Producto> filtrada;
    private Producto productoCargado;

    @FXML
    public void initialize() {
        TablaUtil.columnasProducto(colProdId, null, colProdNombre, null, colProdPrecio, colProdStock);
        TablaUtil.resaltarStockBajo(tablaProductos);
        filtrada = TablaUtil.enlazarFiltrado(tablaProductos, productos);
        txtBuscarProducto.textProperty().addListener((o, a, f) -> filtrada.setPredicate(p -> p.coincide(f)));
        tablaProductos.getSelectionModel().selectedItemProperty().addListener((o, a, p) -> {
            if (p != null) {
                txtIdEdit.setText(String.valueOf(p.getIdProducto()));
            }
        });

        colIdVenta.setCellValueFactory(new PropertyValueFactory<>("idVenta"));
        colFecha.setCellValueFactory(new PropertyValueFactory<>("fecha"));
        colCajero.setCellValueFactory(new PropertyValueFactory<>("cajero"));
        colCliente.setCellValueFactory(new PropertyValueFactory<>("cliente"));
        colTotal.setCellValueFactory(new PropertyValueFactory<>("total"));
        colTotal.setCellFactory(Formato.celdaMoneda());

        txtIdEdit.setTextFormatter(ValidadorUI.enteroPositivo());
        txtPreEdit.setTextFormatter(ValidadorUI.decimalPositivo());
        txtStockEdit.setTextFormatter(ValidadorUI.enteroNoNegativo());

        // Autocompletado: al escribir o seleccionar un ID se cargan sus datos.
        txtIdEdit.textProperty().addListener((o, a, b) -> cargarProductoPorId());
        lblCosto.visibleProperty().bind(lblCosto.textProperty().isNotEmpty());
        cargarProductoPorId();
    }

    @Override
    public void refrescar() {
        try {
            productos.setAll(productoService.listarTodos());
            tablaHistorial.setItems(FXCollections.observableArrayList(ventaService.listarVentas()));
        } catch (NegocioException e) {
            AlertaUtil.error("Mantenimiento", e.getMessage());
        }
        cargarProductoPorId();
    }

    @FXML
    private void editarProducto() {
        if (productoCargado == null) {
            AlertaUtil.advertencia("Sin producto", "Ingrese o seleccione un ID de producto válido.");
            return;
        }
        try {
            String nombre = txtNomEdit.getText();
            double precio = ValidadorUI.leerDecimalPositivo(txtPreEdit, "el precio de venta");
            int stock = ValidadorUI.leerEnteroNoNegativo(txtStockEdit, "el stock");
            if (precio < productoCargado.getPrecioCompra() && !AlertaUtil.confirmar("Precio bajo el costo",
                    "El precio de venta (" + Formato.moneda(precio) + ") es menor al costo ("
                            + Formato.moneda(productoCargado.getPrecioCompra()) + ").\n¿Desea continuar?")) {
                return;
            }
            productoService.actualizar(productoCargado.getIdProducto(), nombre, precio, stock);
            AlertaUtil.info("Producto actualizado", "«" + nombre.trim() + "» se actualizó correctamente.");
            txtIdEdit.clear();
            refrescar();
        } catch (NegocioException e) {
            AlertaUtil.advertencia("No se puede actualizar", e.getMessage());
        }
    }

    @FXML
    private void limpiarFormulario() {
        txtIdEdit.clear();
        tablaProductos.getSelectionModel().clearSelection();
        txtIdEdit.requestFocus();
    }

    @FXML
    private void anularVenta() {
        Venta sel = tablaHistorial.getSelectionModel().getSelectedItem();
        if (sel == null) {
            AlertaUtil.advertencia("Sin selección", "Seleccione una venta del historial.");
            return;
        }
        if (!AlertaUtil.confirmar("Anular venta", "¿Anular la venta N° " + sel.getIdVenta() + " por "
                + Formato.moneda(sel.getTotal()) + "?\nEl stock de sus productos será restituido. "
                + "Esta acción no se puede deshacer.")) {
            return;
        }
        try {
            ventaService.anularVenta(sel.getIdVenta());
            AlertaUtil.info("Venta anulada", "La venta N° " + sel.getIdVenta()
                    + " fue anulada y el stock restituido.");
            refrescar();
        } catch (NegocioException e) {
            AlertaUtil.error("No se pudo anular", e.getMessage());
        }
    }

    private void cargarProductoPorId() {
        String txt = txtIdEdit.getText();
        Optional<Producto> p = Optional.empty();
        if (txt != null && !txt.isBlank()) {
            int id = Integer.parseInt(txt);
            p = productos.stream().filter(x -> x.getIdProducto() == id).findFirst();
        }
        productoCargado = p.orElse(null);
        boolean hay = productoCargado != null;
        txtNomEdit.setDisable(!hay);
        txtPreEdit.setDisable(!hay);
        txtStockEdit.setDisable(!hay);
        btnActualizar.setDisable(!hay);
        if (hay) {
            txtNomEdit.setText(productoCargado.getNombre());
            txtPreEdit.setText(String.format(Locale.US, "%.2f", productoCargado.getPrecioVenta()));
            txtStockEdit.setText(String.valueOf(productoCargado.getStock()));
            lblCosto.setText("Costo: " + Formato.moneda(productoCargado.getPrecioCompra()));
            lblEstadoProducto.setText("Editando: " + productoCargado.getCodigoBarras());
            lblEstadoProducto.getStyleClass().setAll("label", "hint-ok");
        } else {
            txtNomEdit.clear();
            txtPreEdit.clear();
            txtStockEdit.clear();
            lblCosto.setText("");
            boolean vacio = txt == null || txt.isBlank();
            lblEstadoProducto.setText(vacio ? "Ingrese un ID o seleccione un producto de la lista"
                    : "No existe un producto con ID " + txt);
            lblEstadoProducto.getStyleClass().setAll("label", vacio ? "hint" : "hint-error");
        }
    }
}
