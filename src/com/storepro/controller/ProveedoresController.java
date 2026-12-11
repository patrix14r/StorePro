package com.storepro.controller;

import com.storepro.model.Producto;
import com.storepro.model.Proveedor;
import com.storepro.model.ProveedorProducto;
import com.storepro.service.NegocioException;
import com.storepro.service.ProductoService;
import com.storepro.service.ProveedorService;
import com.storepro.util.AlertaUtil;
import com.storepro.util.Formato;
import com.storepro.util.ValidadorUI;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Proveedores (solo Administrador): alta, edición y eliminación de proveedores, su
 * catálogo de productos con precio referencial (tabla N:M {@code proveedor_producto})
 * y la consulta inversa "¿qué proveedores venden este producto?".
 */
public class ProveedoresController implements Refrescable {

    @FXML private ToggleButton tglProveedores;
    @FXML private ToggleButton tglPorProducto;
    @FXML private HBox seccionProveedores;
    @FXML private HBox seccionPorProducto;

    // ─── Lista de proveedores ───────────────────────────────────
    @FXML private Label lblConteo;
    @FXML private TextField txtBuscar;
    @FXML private TableView<Proveedor> tablaProveedores;
    @FXML private TableColumn<Proveedor, String> colRazon;
    @FXML private TableColumn<Proveedor, String> colRuc;
    @FXML private TableColumn<Proveedor, Integer> colProductos;

    // ─── Formulario ─────────────────────────────────────────────
    @FXML private Label lblModo;
    @FXML private TextField txtRuc;
    @FXML private TextField txtTelefono;
    @FXML private TextField txtRazon;
    @FXML private Label lblEstado;
    @FXML private Button btnEliminar;
    @FXML private Button btnGuardar;

    // ─── Catálogo del proveedor ─────────────────────────────────
    @FXML private Label lblCatalogoTitulo;
    @FXML private Label lblCatalogoConteo;
    @FXML private TableView<ProveedorProducto> tablaCatalogo;
    @FXML private TableColumn<ProveedorProducto, String> colCatProducto;
    @FXML private TableColumn<ProveedorProducto, Double> colCatPrecio;
    @FXML private ComboBox<Producto> cbxProducto;
    @FXML private TextField txtPrecioRef;
    @FXML private Button btnQuitar;
    @FXML private Button btnAsignar;

    // ─── Consulta por producto ──────────────────────────────────
    @FXML private TextField txtBuscarProducto;
    @FXML private TableView<Producto> tablaProductos;
    @FXML private TableColumn<Producto, String> colProdCodigo;
    @FXML private TableColumn<Producto, String> colProdNombre;
    @FXML private TableColumn<Producto, Double> colProdCosto;
    @FXML private TableColumn<Producto, Integer> colProdStock;
    @FXML private Label lblProductoConsulta;
    @FXML private TableView<ProveedorProducto> tablaOfertas;
    @FXML private TableColumn<ProveedorProducto, String> colOfProveedor;
    @FXML private TableColumn<ProveedorProducto, Double> colOfPrecio;
    @FXML private Label lblMejorPrecio;
    @FXML private Button btnVerProveedor;

    private final ProveedorService proveedorService = new ProveedorService();
    private final ProductoService productoService = new ProductoService();
    private final ObservableList<Proveedor> proveedores = FXCollections.observableArrayList();
    private final ObservableList<Producto> productos = FXCollections.observableArrayList();
    private final ObservableList<ProveedorProducto> catalogo = FXCollections.observableArrayList();
    private FilteredList<Proveedor> proveedoresFiltrados;
    private FilteredList<Producto> productosFiltrados;
    /** Proveedor en edición; {@code null} en modo "Nuevo proveedor". */
    private Proveedor seleccionado;

    @FXML
    public void initialize() {
        tglProveedores.setUserData(seccionProveedores);
        tglPorProducto.setUserData(seccionPorProducto);
        TablaUtil.secciones(tglProveedores, tglPorProducto);

        configurarProveedores();
        configurarCatalogo();
        configurarConsulta();
        nuevo();
    }

    private void configurarProveedores() {
        colRazon.setCellValueFactory(new PropertyValueFactory<>("razonSocial"));
        colRuc.setCellValueFactory(new PropertyValueFactory<>("ruc"));
        colProductos.setCellValueFactory(new PropertyValueFactory<>("cantidadProductos"));
        proveedoresFiltrados = new FilteredList<>(proveedores, p -> true);
        SortedList<Proveedor> ordenados = new SortedList<>(proveedoresFiltrados);
        ordenados.comparatorProperty().bind(tablaProveedores.comparatorProperty());
        tablaProveedores.setItems(ordenados);
        txtBuscar.textProperty().addListener((o, a, f) -> {
            proveedoresFiltrados.setPredicate(p -> p.coincide(f));
            actualizarConteo();
        });
        tablaProveedores.getSelectionModel().selectedItemProperty().addListener((o, a, p) -> {
            if (p != null) {
                cargar(p);
            }
        });

        txtRuc.setTextFormatter(ValidadorUI.ruc());
        txtTelefono.setTextFormatter(ValidadorUI.telefono());
        txtRazon.setTextFormatter(ValidadorUI.longitudMaxima(ProveedorService.MAX_RAZON_SOCIAL));
        txtRuc.textProperty().addListener((o, a, b) -> actualizarEstado());
        txtTelefono.textProperty().addListener((o, a, b) -> actualizarEstado());
    }

    private void configurarCatalogo() {
        colCatProducto.setCellValueFactory(new PropertyValueFactory<>("nombreProducto"));
        colCatPrecio.setCellValueFactory(new PropertyValueFactory<>("precioReferencial"));
        colCatPrecio.setCellFactory(Formato.celdaMoneda());
        tablaCatalogo.setItems(catalogo);
        tablaCatalogo.getSelectionModel().selectedItemProperty().addListener((o, a, pp) -> {
            if (pp != null) {
                cbxProducto.setValue(producto(pp.getIdProducto()));
            }
            btnQuitar.setDisable(pp == null);
        });

        TablaUtil.comboProductos(cbxProducto);
        cbxProducto.setItems(productos);
        cbxProducto.valueProperty().addListener((o, a, p) -> productoElegido(p));
        txtPrecioRef.setTextFormatter(ValidadorUI.decimalPositivo());
    }

    private void configurarConsulta() {
        TablaUtil.columnasProducto(null, colProdCodigo, colProdNombre, null, null, colProdStock);
        colProdCosto.setCellValueFactory(new PropertyValueFactory<>("precioCompra"));
        colProdCosto.setCellFactory(Formato.celdaMoneda());
        TablaUtil.resaltarStockBajo(tablaProductos);
        productosFiltrados = TablaUtil.enlazarFiltrado(tablaProductos, productos);
        txtBuscarProducto.textProperty().addListener((o, a, f) -> productosFiltrados.setPredicate(p -> p.coincide(f)));
        tablaProductos.getSelectionModel().selectedItemProperty().addListener((o, a, p) -> consultarOfertas(p));

        colOfProveedor.setCellValueFactory(new PropertyValueFactory<>("razonSocial"));
        colOfPrecio.setCellValueFactory(new PropertyValueFactory<>("precioReferencial"));
        colOfPrecio.setCellFactory(Formato.celdaMoneda());
        tablaOfertas.getSelectionModel().selectedItemProperty().addListener((o, a, pp) ->
                btnVerProveedor.setDisable(pp == null && tablaOfertas.getItems().isEmpty()));
        consultarOfertas(null);
    }

    @Override
    public void refrescar() {
        Producto consultado = tablaProductos.getSelectionModel().getSelectedItem();
        recargar(seleccionado == null ? 0 : seleccionado.getIdProveedor());
        Producto actual = consultado == null ? null : producto(consultado.getIdProducto());
        if (actual != null) {
            tablaProductos.getSelectionModel().select(actual);
        }
        consultarOfertas(actual);
    }

    private void recargar(int idProveedor) {
        try {
            Producto productoElegido = cbxProducto.getValue();
            productos.setAll(productoService.listarTodos());
            proveedores.setAll(proveedorService.listar());
            actualizarConteo();
            Proveedor p = proveedores.stream().filter(x -> x.getIdProveedor() == idProveedor).findFirst().orElse(null);
            if (p != null) {
                tablaProveedores.getSelectionModel().select(p);
                cargar(p);
            } else if (seleccionado != null) {
                nuevo();
            }
            if (productoElegido != null) {
                cbxProducto.setValue(producto(productoElegido.getIdProducto()));
            }
        } catch (NegocioException e) {
            AlertaUtil.error("Proveedores", e.getMessage());
        }
    }

    // ════════════════════════════════════════════════════════════
    //  PROVEEDOR
    // ════════════════════════════════════════════════════════════

    @FXML
    private void nuevo() {
        seleccionado = null;
        tablaProveedores.getSelectionModel().clearSelection();
        txtRuc.clear();
        txtTelefono.clear();
        txtRazon.clear();
        lblModo.setText("Nuevo proveedor");
        btnGuardar.setText("Registrar proveedor");
        btnEliminar.setVisible(false);
        btnEliminar.setManaged(false);
        cargarCatalogo();
        actualizarEstado();
        txtRuc.requestFocus();
    }

    @FXML
    private void guardar() {
        try {
            Proveedor p = seleccionado == null
                    ? proveedorService.registrar(txtRuc.getText(), txtRazon.getText(), txtTelefono.getText())
                    : proveedorService.actualizar(seleccionado.getIdProveedor(), txtRuc.getText(),
                    txtRazon.getText(), txtTelefono.getText());
            AlertaUtil.info(seleccionado == null ? "Proveedor registrado" : "Proveedor actualizado",
                    "«" + p.getRazonSocial() + "» se guardó correctamente."
                            + (seleccionado == null ? "\nAhora puede agregar los productos que vende a su catálogo." : ""));
            recargar(p.getIdProveedor());
        } catch (NegocioException e) {
            AlertaUtil.advertencia("No se puede guardar", e.getMessage());
        }
    }

    @FXML
    private void eliminar() {
        Proveedor p = seleccionado;
        if (p == null) {
            return;
        }
        String catalogoTxt = p.getCantidadProductos() == 0 ? ""
                : "\nTambién se borrará su catálogo (" + p.getCantidadProductos() + " productos con precio referencial).";
        if (!AlertaUtil.confirmar("Eliminar proveedor", "¿Eliminar a «" + p.getRazonSocial() + "» (RUC "
                + p.getRuc() + ")?" + catalogoTxt + "\nEsta acción no se puede deshacer.")) {
            return;
        }
        try {
            proveedorService.eliminar(p.getIdProveedor());
            AlertaUtil.info("Proveedor eliminado", "«" + p.getRazonSocial() + "» fue eliminado.");
            nuevo();
            recargar(0);
        } catch (NegocioException e) {
            AlertaUtil.error("No se puede eliminar", e.getMessage());
        }
    }

    private void cargar(Proveedor p) {
        seleccionado = p;
        txtRuc.setText(p.getRuc());
        txtTelefono.setText(p.getTelefono() == null ? "" : p.getTelefono());
        txtRazon.setText(p.getRazonSocial());
        lblModo.setText("Editar proveedor");
        btnGuardar.setText("Guardar cambios");
        btnEliminar.setVisible(true);
        btnEliminar.setManaged(true);
        cargarCatalogo();
        actualizarEstado();
    }

    /** Pista en vivo del formato de RUC y teléfono (la regla se valida en el servicio). */
    private void actualizarEstado() {
        String ruc = txtRuc.getText() == null ? "" : txtRuc.getText();
        String tel = txtTelefono.getText() == null ? "" : txtTelefono.getText();
        String mensaje = "";
        if (!ruc.isEmpty() && ruc.length() < 11) {
            mensaje = "El RUC debe tener 11 dígitos (lleva " + ruc.length() + ").";
        } else if (!tel.isEmpty() && tel.length() < 9) {
            mensaje = "El teléfono debe tener 9 dígitos (lleva " + tel.length() + ") o quedar vacío.";
        }
        lblEstado.setText(mensaje.isEmpty() && seleccionado == null
                ? "Complete RUC y razón social. El teléfono es opcional." : mensaje);
        lblEstado.getStyleClass().setAll("label", mensaje.isEmpty() ? "hint" : "hint-error");
    }

    private void actualizarConteo() {
        lblConteo.setText(proveedoresFiltrados.size() == proveedores.size()
                ? proveedores.size() + " en total"
                : proveedoresFiltrados.size() + " de " + proveedores.size());
    }

    // ════════════════════════════════════════════════════════════
    //  CATÁLOGO (proveedor_producto)
    // ════════════════════════════════════════════════════════════

    private void cargarCatalogo() {
        boolean hay = seleccionado != null;
        catalogo.clear();
        if (hay) {
            try {
                catalogo.setAll(proveedorService.productosDeProveedor(seleccionado.getIdProveedor()));
            } catch (NegocioException e) {
                AlertaUtil.error("Catálogo del proveedor", e.getMessage());
            }
        }
        tablaCatalogo.setPlaceholder(hint(hay
                ? "Este proveedor aún no tiene productos. Elija uno abajo y su precio referencial."
                : "Seleccione o registre un proveedor para administrar su catálogo."));
        lblCatalogoTitulo.setText(hay ? "Catálogo de " + seleccionado.getRazonSocial() : "Catálogo del proveedor");
        lblCatalogoConteo.setText(hay ? catalogo.size() + (catalogo.size() == 1 ? " producto" : " productos") : "");
        cbxProducto.setDisable(!hay);
        txtPrecioRef.setDisable(!hay);
        btnQuitar.setDisable(true);
        productoElegido(cbxProducto.getValue());
    }

    /** Al elegir un producto: si ya está en el catálogo se edita su precio; si no, se sugiere su último costo. */
    private void productoElegido(Producto p) {
        Optional<ProveedorProducto> enCatalogo = p == null ? Optional.empty()
                : catalogo.stream().filter(pp -> pp.getIdProducto() == p.getIdProducto()).findFirst();
        if (enCatalogo.isPresent()) {
            txtPrecioRef.setText(decimal(enCatalogo.get().getPrecioReferencial()));
            btnAsignar.setText("Actualizar precio");
            if (tablaCatalogo.getSelectionModel().getSelectedItem() != enCatalogo.get()) {
                tablaCatalogo.getSelectionModel().select(enCatalogo.get());
            }
        } else {
            txtPrecioRef.setText(p == null ? "" : decimal(p.getPrecioCompra()));
            btnAsignar.setText("Agregar al catálogo");
            tablaCatalogo.getSelectionModel().clearSelection();
        }
        btnAsignar.setDisable(seleccionado == null || p == null);
    }

    @FXML
    private void asignarProducto() {
        Producto p = cbxProducto.getValue();
        if (seleccionado == null || p == null) {
            AlertaUtil.advertencia("Catálogo", "Seleccione un proveedor y un producto.");
            return;
        }
        try {
            double precio = ValidadorUI.leerDecimalPositivo(txtPrecioRef, "el precio referencial");
            proveedorService.asignarProducto(seleccionado.getIdProveedor(), p.getIdProducto(), precio);
            int idProveedor = seleccionado.getIdProveedor();
            recargar(idProveedor);
            cbxProducto.setValue(null);
            txtPrecioRef.clear();
            cbxProducto.requestFocus();
        } catch (NegocioException e) {
            AlertaUtil.advertencia("No se puede guardar en el catálogo", e.getMessage());
        }
    }

    @FXML
    private void quitarProducto() {
        ProveedorProducto pp = tablaCatalogo.getSelectionModel().getSelectedItem();
        if (seleccionado == null || pp == null) {
            AlertaUtil.advertencia("Sin selección", "Seleccione un producto del catálogo.");
            return;
        }
        if (!AlertaUtil.confirmar("Quitar del catálogo", "¿Quitar «" + pp.getNombreProducto()
                + "» del catálogo de «" + seleccionado.getRazonSocial() + "»?\n"
                + "Las compras ya registradas no cambian.")) {
            return;
        }
        try {
            proveedorService.quitarProducto(seleccionado.getIdProveedor(), pp.getIdProducto());
            cbxProducto.setValue(null);
            recargar(seleccionado.getIdProveedor());
        } catch (NegocioException e) {
            AlertaUtil.error("No se pudo quitar", e.getMessage());
        }
    }

    // ════════════════════════════════════════════════════════════
    //  CONSULTA POR PRODUCTO
    // ════════════════════════════════════════════════════════════

    private void consultarOfertas(Producto p) {
        tablaOfertas.getItems().clear();
        if (p == null) {
            lblProductoConsulta.setText("Proveedores del producto");
            tablaOfertas.setPlaceholder(hint("Seleccione un producto de la lista para ver quién lo vende."));
            lblMejorPrecio.setText("");
            btnVerProveedor.setDisable(true);
            return;
        }
        lblProductoConsulta.setText("Proveedores de «" + p.getNombre() + "»");
        try {
            List<ProveedorProducto> ofertas = proveedorService.proveedoresDeProducto(p.getIdProducto());
            tablaOfertas.getItems().setAll(ofertas);
            tablaOfertas.setPlaceholder(hint("Ningún proveedor tiene registrado este producto."));
            if (ofertas.isEmpty()) {
                lblMejorPrecio.setText("Agréguelo al catálogo de un proveedor en «Proveedores y catálogo».");
            } else {
                ProveedorProducto mejor = ofertas.get(0); // la consulta viene ordenada por precio
                lblMejorPrecio.setText("Mejor precio: " + mejor.getRazonSocial() + " ("
                        + Formato.moneda(mejor.getPrecioReferencial()) + "). Último costo pagado: "
                        + Formato.moneda(p.getPrecioCompra()) + ".");
            }
            btnVerProveedor.setDisable(ofertas.isEmpty());
        } catch (NegocioException e) {
            AlertaUtil.error("Proveedores del producto", e.getMessage());
        }
    }

    /** Abre la pestaña de proveedores con el proveedor elegido (o el de mejor precio). */
    @FXML
    private void verProveedor() {
        ProveedorProducto pp = tablaOfertas.getSelectionModel().getSelectedItem();
        if (pp == null && !tablaOfertas.getItems().isEmpty()) {
            pp = tablaOfertas.getItems().get(0);
        }
        if (pp == null) {
            return;
        }
        int idProducto = pp.getIdProducto();
        txtBuscar.clear();
        tglProveedores.setSelected(true);
        recargar(pp.getIdProveedor());
        cbxProducto.setValue(producto(idProducto));
    }

    private Producto producto(int idProducto) {
        return productos.stream().filter(x -> x.getIdProducto() == idProducto).findFirst().orElse(null);
    }

    private static Label hint(String texto) {
        Label l = new Label(texto);
        l.getStyleClass().add("hint");
        l.setWrapText(true);
        return l;
    }

    private static String decimal(double valor) {
        return String.format(Locale.US, "%.2f", valor);
    }
}
