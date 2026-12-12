package com.storepro.controller;

import com.storepro.model.Producto;
import com.storepro.service.ProductoService;
import com.storepro.util.Formato;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.util.StringConverter;

import java.util.function.Consumer;

/**
 * Configuración compartida de tablas de productos (antes duplicada en Inventario,
 * Caja, Compras y Mantenimiento), combos de productos y pestañas de sección.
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
        if (stock != null) {
            stock.setCellValueFactory(new PropertyValueFactory<>("stock"));
            // Las celdas heredan la clase: en filas de stock bajo el número va en magenta.
            stock.getStyleClass().add("columna-stock");
        }
    }

    /** Muestra cada producto del combo como "Nombre · Código" (el modelo no define toString). */
    static void comboProductos(ComboBox<Producto> combo) {
        combo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Producto p) {
                return p == null ? "" : p.getNombre() + " · " + p.getCodigoBarras();
            }

            @Override
            public Producto fromString(String texto) {
                return null;
            }
        });
    }

    /**
     * Grupo de pestañas que siempre tiene una marcada: volver a pulsar la activa no la desmarca.
     * Cada ToggleButton lleva en {@code userData} el nodo de su sección; solo la marcada se muestra.
     */
    static void secciones(ToggleButton... pestanas) {
        ToggleGroup grupo = new ToggleGroup();
        for (ToggleButton t : pestanas) {
            t.setToggleGroup(grupo);
        }
        grupo.selectedToggleProperty().addListener((o, anterior, nueva) -> {
            if (nueva == null) {
                grupo.selectToggle(anterior);
                return;
            }
            for (ToggleButton t : pestanas) {
                Node seccion = (Node) t.getUserData();
                seccion.setVisible(t == nueva);
                seccion.setManaged(t == nueva);
            }
        });
        grupo.selectToggle(pestanas[0]);
    }

    /**
     * Control segmentado que siempre tiene una opción marcada (selector de periodo, tipo de
     * cierre, estado). Marca la primera y llama a {@code alCambiar} cada vez que cambia la
     * opción (no al marcar la inicial).
     */
    static ToggleGroup selector(Consumer<ToggleButton> alCambiar, ToggleButton... opciones) {
        ToggleGroup grupo = new ToggleGroup();
        for (ToggleButton t : opciones) {
            t.setToggleGroup(grupo);
        }
        grupo.selectToggle(opciones[0]);
        grupo.selectedToggleProperty().addListener((o, anterior, nueva) -> {
            if (nueva == null) {
                grupo.selectToggle(anterior);
                return;
            }
            alCambiar.accept((ToggleButton) nueva);
        });
        return grupo;
    }

    /** Pipeline ObservableList → FilteredList → SortedList → TableView. */
    static FilteredList<Producto> enlazarFiltrado(TableView<Producto> tabla, ObservableList<Producto> origen) {
        FilteredList<Producto> filtrada = new FilteredList<>(origen, p -> true);
        SortedList<Producto> ordenada = new SortedList<>(filtrada);
        ordenada.comparatorProperty().bind(tabla.comparatorProperty());
        tabla.setItems(ordenada);
        return filtrada;
    }

    /**
     * Marca filas con stock bajo (clase CSS "fila-stock-bajo": línea magenta a la izquierda)
     * o agotado ("fila-agotado": línea roja). La fila no se tiñe; solo el número de stock
     * toma el color.
     */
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
