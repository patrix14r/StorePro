package com.storepro.controller;

import com.storepro.model.Producto;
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

/** Catálogo de productos de solo lectura con búsqueda en tiempo real. */
public class InventarioController implements Refrescable {

    @FXML private TextField txtBusqueda;
    @FXML private Label lblConteo;
    @FXML private TableView<Producto> tablaProductos;
    @FXML private TableColumn<Producto, Integer> colId;
    @FXML private TableColumn<Producto, String> colCodigo;
    @FXML private TableColumn<Producto, String> colNombre;
    @FXML private TableColumn<Producto, String> colCategoria;
    @FXML private TableColumn<Producto, Double> colPrecio;
    @FXML private TableColumn<Producto, Integer> colStock;

    private final ProductoService productoService = new ProductoService();
    private final ObservableList<Producto> productos = FXCollections.observableArrayList();
    private FilteredList<Producto> filtrada;

    @FXML
    public void initialize() {
        TablaUtil.columnasProducto(colId, colCodigo, colNombre, colCategoria, colPrecio, colStock);
        TablaUtil.resaltarStockBajo(tablaProductos);
        filtrada = TablaUtil.enlazarFiltrado(tablaProductos, productos);
        txtBusqueda.textProperty().addListener((o, a, filtro) -> {
            filtrada.setPredicate(p -> p.coincide(filtro));
            actualizarConteo();
        });
    }

    @Override
    public void refrescar() {
        try {
            productos.setAll(productoService.listarTodos());
        } catch (NegocioException e) {
            AlertaUtil.error("Inventario", e.getMessage());
        }
        actualizarConteo();
    }

    private void actualizarConteo() {
        lblConteo.setText(filtrada.size() + " de " + productos.size() + " productos");
    }
}
