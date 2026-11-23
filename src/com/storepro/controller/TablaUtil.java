package com.storepro.controller;

import com.storepro.model.Producto;
import com.storepro.service.ProductoService;
import com.storepro.util.Formato;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;

/**
 * Configuración compartida de tablas de productos (antes duplicada en Inventario,
 * Caja, Compras y Mantenimiento).
 */
final class TablaUtil {

    private TablaUtil() {
    }

    /** Vincula columnas estándar de producto. Cualquier columna puede ser null. */
    static void columnasProducto(TableColumn<Producto, Integer> id,
                                 TableColumn<Producto, String> codigo,
                                 TableColumn<Producto, String> nombre,
                                 TableColumn<Producto, String> categoria,
                                 TableColumn<Producto, Double> precio,
                                 TableColumn<Producto, Integer> stock) {
        if (id != null) id.setCellValueFactory(new PropertyValueFactory<>("idProducto"));
        if (codigo != null) codigo.setCellValueFactory(new PropertyValueFactory<>("codigoBarras"));
        if (nombre != null) nombre.setCellValueFactory(new PropertyValueFactory<>("nombre"));
        if (categoria != null) categoria.setCellValueFactory(new PropertyValueFactory<>("categoria"));
        if (precio != null) {
            precio.setCellValueFactory(new PropertyValueFactory<>("precioVenta"));
            precio.setCellFactory(Formato.celdaMoneda());
        }
        if (stock != null) stock.setCellValueFactory(new PropertyValueFactory<>("stock"));
    }

    /** Pipeline ObservableList → FilteredList → SortedList → TableView. */
    static FilteredList<Producto> enlazarFiltrado(TableView<Producto> tabla, ObservableList<Producto> origen) {
        FilteredList<Producto> filtrada = new FilteredList<>(origen, p -> true);
        SortedList<Producto> ordenada = new SortedList<>(filtrada);
        ordenada.comparatorProperty().bind(tabla.comparatorProperty());
        tabla.setItems(ordenada);
        return filtrada;
    }

    /** Resalta filas con stock bajo (clase CSS "fila-stock-bajo") o agotado ("fila-agotado"). */
    static void resaltarStockBajo(TableView<Producto> tabla) {
        int umbral = ProductoService.umbralStockBajo();
        tabla.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(Producto p, boolean empty) {
                super.updateItem(p, empty);
                getStyleClass().removeAll("fila-stock-bajo", "fila-agotado");
                if (!empty && p != null) {
                    if (p.getStock() == 0) {
                        getStyleClass().add("fila-agotado");
                    } else if (p.getStock() <= umbral) {
                        getStyleClass().add("fila-stock-bajo");
                    }
                }
            }
        });
    }
}
