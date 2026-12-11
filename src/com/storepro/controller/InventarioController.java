package com.storepro.controller;

import com.storepro.model.Categoria;
import com.storepro.model.Producto;
import com.storepro.service.CategoriaService;
import com.storepro.service.NegocioException;
import com.storepro.service.ProductoService;
import com.storepro.util.AlertaUtil;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;

import java.util.List;

/**
 * Catálogo de productos de solo lectura. Filtros combinados: texto (nombre, código o
 * categoría), categoría (pastillas) y estado del stock (Stock bajo / Agotado).
 * <p>
 * La tabla no muestra el ID, pero cada fila sigue siendo un {@link Producto} completo.
 */
public class InventarioController implements Refrescable {

    /** Valor de la pastilla "Todas". */
    private static final int TODAS = -1;
    /** Productos con {@code id_categoria} NULL (datos heredados; la columna admite NULL); JDBC los lee como 0. */
    private static final int SIN_CATEGORIA = 0;

    @FXML private TextField txtBusqueda;
    @FXML private ToggleButton tglStockBajo;
    @FXML private ToggleButton tglAgotado;
    @FXML private Label lblConteo;
    @FXML private FlowPane barraCategorias;
    @FXML private TableView<Producto> tablaProductos;
    @FXML private TableColumn<Producto, String> colCodigo;
    @FXML private TableColumn<Producto, String> colNombre;
    @FXML private TableColumn<Producto, String> colCategoria;
    @FXML private TableColumn<Producto, Double> colPrecio;
    @FXML private TableColumn<Producto, Integer> colStock;

    private final ProductoService productoService = new ProductoService();
    private final CategoriaService categoriaService = new CategoriaService();
    private final ObservableList<Producto> productos = FXCollections.observableArrayList();
    private final ToggleGroup grupoCategorias = new ToggleGroup();
    private final int umbral = ProductoService.umbralStockBajo();
    private FilteredList<Producto> filtrada;
    /** Evita reaccionar a los cambios de selección mientras se reconstruyen las pastillas. */
    private boolean reconstruyendo;

    @FXML
    public void initialize() {
        TablaUtil.columnasProducto(null, colCodigo, colNombre, colCategoria, colPrecio, colStock);
        TablaUtil.resaltarStockBajo(tablaProductos);
        filtrada = TablaUtil.enlazarFiltrado(tablaProductos, productos);

        txtBusqueda.textProperty().addListener((o, a, b) -> aplicarFiltros());
        tglStockBajo.selectedProperty().addListener((o, a, b) -> aplicarFiltros());
        tglAgotado.selectedProperty().addListener((o, a, b) -> aplicarFiltros());
        tglStockBajo.getTooltip().setText("Mostrar solo productos con 1 a " + umbral + " unidades");

        // Siempre hay una categoría marcada: volver a pulsar la activa no la desmarca.
        grupoCategorias.selectedToggleProperty().addListener((o, anterior, nuevo) -> {
            if (reconstruyendo) {
                return;
            }
            if (nuevo == null && anterior != null) {
                grupoCategorias.selectToggle(anterior);
                return;
            }
            aplicarFiltros();
        });
    }

    @Override
    public void refrescar() {
        try {
            productos.setAll(productoService.listarTodos());
            construirCategorias(categoriaService.listar());
        } catch (NegocioException e) {
            AlertaUtil.error("Inventario", e.getMessage());
        }
        aplicarFiltros();
    }

    /** Aplica un filtro desde el buscador rápido del sidebar (sobre todo el catálogo). */
    public void buscar(String texto) {
        seleccionarCategoria(TODAS);
        tglStockBajo.setSelected(false);
        tglAgotado.setSelected(false);
        txtBusqueda.setText(texto == null ? "" : texto);
        txtBusqueda.requestFocus();
        txtBusqueda.end();
    }

    // ════════════════════════════════════════════════════════════
    //  FILTROS
    // ════════════════════════════════════════════════════════════

    /** Reconstruye las pastillas conservando la categoría elegida si aún existe. */
    private void construirCategorias(List<Categoria> categorias) {
        int elegida = categoriaSeleccionada();
        reconstruyendo = true;
        try {
            grupoCategorias.selectToggle(null);
            grupoCategorias.getToggles().clear();
            barraCategorias.getChildren().clear();

            agregarPastilla("Todas", TODAS);
            for (Categoria c : categorias) {
                agregarPastilla(c.getNombre(), c.getIdCategoria());
            }
            if (productos.stream().anyMatch(p -> p.getIdCategoria() == SIN_CATEGORIA)) {
                agregarPastilla("Sin categoría", SIN_CATEGORIA);
            }
            seleccionarCategoria(elegida);
        } finally {
            reconstruyendo = false;
        }
    }

    private void agregarPastilla(String texto, int idCategoria) {
        ToggleButton pastilla = new ToggleButton(texto);
        pastilla.getStyleClass().add("filtro-pill");
        pastilla.setUserData(idCategoria);
        pastilla.setToggleGroup(grupoCategorias);
        barraCategorias.getChildren().add(pastilla);
    }

    private void seleccionarCategoria(int idCategoria) {
        Toggle destino = grupoCategorias.getToggles().stream()
                .filter(t -> (int) t.getUserData() == idCategoria)
                .findFirst()
                .orElse(grupoCategorias.getToggles().isEmpty() ? null : grupoCategorias.getToggles().get(0));
        grupoCategorias.selectToggle(destino);
    }

    private int categoriaSeleccionada() {
        Toggle t = grupoCategorias.getSelectedToggle();
        return t == null ? TODAS : (int) t.getUserData();
    }

    /** Texto Y categoría Y estado de stock; sin ningún estado marcado se muestran todos. */
    private void aplicarFiltros() {
        String texto = txtBusqueda.getText();
        int categoria = categoriaSeleccionada();
        boolean soloBajo = tglStockBajo.isSelected();
        boolean soloAgotado = tglAgotado.isSelected();

        filtrada.setPredicate(p -> p.coincide(texto)
                && (categoria == TODAS || p.getIdCategoria() == categoria)
                && cumpleEstadoStock(p, soloBajo, soloAgotado));
        actualizarConteo();
    }

    private boolean cumpleEstadoStock(Producto p, boolean soloBajo, boolean soloAgotado) {
        if (!soloBajo && !soloAgotado) {
            return true;
        }
        boolean agotado = p.getStock() == 0;
        boolean bajo = p.getStock() > 0 && p.getStock() <= umbral;
        return (soloBajo && bajo) || (soloAgotado && agotado);
    }

    private void actualizarConteo() {
        lblConteo.setText(filtrada.size() + " de " + productos.size() + " productos");
    }
}
