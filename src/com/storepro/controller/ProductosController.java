package com.storepro.controller;

import com.storepro.model.Categoria;
import com.storepro.model.Producto;
import com.storepro.service.CategoriaService;
import com.storepro.service.NegocioException;
import com.storepro.service.ProductoService;
import com.storepro.util.AlertaUtil;
import com.storepro.util.Formato;
import com.storepro.util.ValidadorUI;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;

import java.util.Locale;

/**
 * Mantenimiento › Productos: alta, edición y eliminación de productos.
 * Las reglas (código único, precios &gt; 0, stock &gt;= 0, categoría existente, no borrar
 * productos con historial) viven en {@link ProductoService}; aquí solo se aplican los
 * TextFormatter de primer nivel y se confirma la venta por debajo del costo.
 */
public class ProductosController implements Refrescable {

    @FXML private Label lblConteo;
    @FXML private TextField txtBuscar;
    @FXML private TableView<Producto> tablaProductos;
    @FXML private TableColumn<Producto, Integer> colId;
    @FXML private TableColumn<Producto, String> colCodigo;
    @FXML private TableColumn<Producto, String> colNombre;
    @FXML private TableColumn<Producto, String> colCategoria;
    @FXML private TableColumn<Producto, Double> colCosto;
    @FXML private TableColumn<Producto, Double> colPrecio;
    @FXML private TableColumn<Producto, Integer> colStock;

    @FXML private Label lblModo;
    @FXML private Label lblId;
    @FXML private TextField txtCodigo;
    @FXML private TextField txtNombre;
    @FXML private ComboBox<Categoria> cbxCategoria;
    @FXML private TextField txtStock;
    @FXML private TextField txtCosto;
    @FXML private TextField txtPrecio;
    @FXML private Label lblMargen;
    @FXML private Button btnEliminar;
    @FXML private Button btnGuardar;

    private final ProductoService productoService = new ProductoService();
    private final CategoriaService categoriaService = new CategoriaService();
    private final ObservableList<Producto> productos = FXCollections.observableArrayList();
    private final ObservableList<Categoria> categorias = FXCollections.observableArrayList();
    private FilteredList<Producto> filtrada;
    /** Producto en edición; {@code null} en modo "Nuevo producto". */
    private Producto seleccionado;
    private Runnable alCambiar = () -> { };

    @FXML
    public void initialize() {
        TablaUtil.columnasProducto(colId, colCodigo, colNombre, colCategoria, colPrecio, colStock);
        colCosto.setCellValueFactory(new PropertyValueFactory<>("precioCompra"));
        colCosto.setCellFactory(Formato.celdaMoneda());
        TablaUtil.resaltarStockBajo(tablaProductos);
        filtrada = TablaUtil.enlazarFiltrado(tablaProductos, productos);
        txtBuscar.textProperty().addListener((o, a, f) -> {
            filtrada.setPredicate(p -> p.coincide(f));
            actualizarConteo();
        });
        tablaProductos.getSelectionModel().selectedItemProperty().addListener((o, a, p) -> {
            if (p != null) {
                cargar(p);
            }
        });

        cbxCategoria.setItems(categorias);
        txtCodigo.setTextFormatter(ValidadorUI.codigoProducto());
        txtNombre.setTextFormatter(ValidadorUI.longitudMaxima(ProductoService.MAX_NOMBRE));
        txtStock.setTextFormatter(ValidadorUI.enteroNoNegativo());
        txtCosto.setTextFormatter(ValidadorUI.decimalPositivo());
        txtPrecio.setTextFormatter(ValidadorUI.decimalPositivo());
        txtCosto.textProperty().addListener((o, a, b) -> actualizarMargen());
        txtPrecio.textProperty().addListener((o, a, b) -> actualizarMargen());
        lblId.visibleProperty().bind(lblId.textProperty().isNotEmpty());

        nuevo();
    }

    /** Se ejecuta tras crear, editar o eliminar un producto (p. ej. para recalcular categorías). */
    void setAlCambiar(Runnable accion) {
        alCambiar = accion == null ? () -> { } : accion;
    }

    @Override
    public void refrescar() {
        recargar(seleccionado == null ? 0 : seleccionado.getIdProducto());
    }

    /** Recarga productos y categorías y vuelve a seleccionar {@code idProducto} si aún existe. */
    private void recargar(int idProducto) {
        try {
            Categoria categoriaElegida = cbxCategoria.getValue();
            categorias.setAll(categoriaService.listar());
            productos.setAll(productoService.listarTodos());
            actualizarConteo();
            Producto p = productos.stream().filter(x -> x.getIdProducto() == idProducto).findFirst().orElse(null);
            if (p != null) {
                tablaProductos.getSelectionModel().select(p);
                tablaProductos.scrollTo(p);
                cargar(p);
            } else if (seleccionado != null) {
                nuevo();
            } else if (categoriaElegida != null) {
                // En modo "Nuevo" conserva la categoría elegida (con su nombre actualizado).
                cbxCategoria.setValue(categoria(categoriaElegida.getIdCategoria()));
            }
        } catch (NegocioException e) {
            AlertaUtil.error("Productos", e.getMessage());
        }
    }

    @FXML
    private void nuevo() {
        seleccionado = null;
        tablaProductos.getSelectionModel().clearSelection();
        txtCodigo.clear();
        txtNombre.clear();
        cbxCategoria.setValue(null);
        txtStock.setText("0");
        txtCosto.clear();
        txtPrecio.clear();
        lblModo.setText("Nuevo producto");
        lblId.setText("");
        btnGuardar.setText("Registrar producto");
        btnEliminar.setVisible(false);
        btnEliminar.setManaged(false);
        actualizarMargen();
        txtCodigo.requestFocus();
    }

    @FXML
    private void guardar() {
        try {
            Categoria cat = cbxCategoria.getValue();
            if (cat == null) {
                throw new NegocioException("Seleccione la categoría del producto.");
            }
            double costo = ValidadorUI.leerDecimalPositivo(txtCosto, "el costo");
            double precio = ValidadorUI.leerDecimalPositivo(txtPrecio, "el precio de venta");
            int stock = ValidadorUI.leerEnteroNoNegativo(txtStock, "el stock");
            if (precio < costo && !AlertaUtil.confirmar("Precio bajo el costo",
                    "El precio de venta (" + Formato.moneda(precio) + ") es menor al costo ("
                            + Formato.moneda(costo) + ").\nSe perdería dinero en cada venta. ¿Desea continuar?")) {
                return;
            }
            int id;
            if (seleccionado == null) {
                id = productoService.registrar(txtCodigo.getText(), txtNombre.getText(), costo, precio, stock,
                        cat.getIdCategoria()).getIdProducto();
                AlertaUtil.info("Producto registrado", "«" + txtNombre.getText().trim()
                        + "» se registró con el ID " + id + ".");
            } else {
                id = seleccionado.getIdProducto();
                productoService.actualizar(id, txtCodigo.getText(), txtNombre.getText(), costo, precio, stock,
                        cat.getIdCategoria());
                AlertaUtil.info("Producto actualizado", "«" + txtNombre.getText().trim()
                        + "» se actualizó correctamente.");
            }
            recargar(id);
            alCambiar.run();
        } catch (NegocioException e) {
            AlertaUtil.advertencia("No se puede guardar", e.getMessage());
        }
    }

    @FXML
    private void eliminar() {
        Producto p = seleccionado;
        if (p == null) {
            return;
        }
        if (!AlertaUtil.confirmar("Eliminar producto", "¿Eliminar «" + p.getNombre() + "» (código "
                + p.getCodigoBarras() + ")?\nTambién se quitará del catálogo de sus proveedores. "
                + "Esta acción no se puede deshacer.")) {
            return;
        }
        try {
            productoService.eliminar(p.getIdProducto());
            AlertaUtil.info("Producto eliminado", "«" + p.getNombre() + "» fue eliminado.");
            nuevo();
            recargar(0);
            alCambiar.run();
        } catch (NegocioException e) {
            AlertaUtil.error("No se puede eliminar", e.getMessage());
        }
    }

    private void cargar(Producto p) {
        seleccionado = p;
        txtCodigo.setText(p.getCodigoBarras());
        txtNombre.setText(p.getNombre());
        cbxCategoria.setValue(categoria(p.getIdCategoria()));
        txtStock.setText(String.valueOf(p.getStock()));
        txtCosto.setText(decimal(p.getPrecioCompra()));
        txtPrecio.setText(decimal(p.getPrecioVenta()));
        lblModo.setText("Editar producto");
        lblId.setText("ID " + p.getIdProducto());
        btnGuardar.setText("Guardar cambios");
        btnEliminar.setVisible(true);
        btnEliminar.setManaged(true);
        actualizarMargen();
    }

    private Categoria categoria(int idCategoria) {
        return categorias.stream().filter(c -> c.getIdCategoria() == idCategoria).findFirst().orElse(null);
    }

    /** Pista en vivo: ganancia por unidad, o aviso si el precio queda por debajo del costo. */
    private void actualizarMargen() {
        double costo = numero(txtCosto.getText());
        double precio = numero(txtPrecio.getText());
        if (costo <= 0 || precio <= 0) {
            lblMargen.setText("El precio de venta y el costo deben ser mayores que S/ 0.00.");
            lblMargen.getStyleClass().setAll("label", "hint");
        } else if (precio < costo) {
            lblMargen.setText("El precio de venta es menor al costo: se pierde "
                    + Formato.moneda(costo - precio) + " por unidad.");
            lblMargen.getStyleClass().setAll("label", "hint-error");
        } else {
            double ganancia = precio - costo;
            lblMargen.setText("Ganancia por unidad: " + Formato.moneda(ganancia)
                    + String.format(Locale.US, " (%.0f %% sobre el costo)", ganancia * 100 / costo));
            lblMargen.getStyleClass().setAll("label", "hint-ok");
        }
    }

    private void actualizarConteo() {
        lblConteo.setText(filtrada.size() == productos.size()
                ? productos.size() + " en total"
                : filtrada.size() + " de " + productos.size());
    }

    private static double numero(String texto) {
        try {
            return texto == null || texto.isBlank() ? 0 : Double.parseDouble(texto);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String decimal(double valor) {
        return String.format(Locale.US, "%.2f", valor);
    }
}
