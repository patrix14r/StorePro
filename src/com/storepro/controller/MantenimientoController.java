package com.storepro.controller;

import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.ToggleButton;

/**
 * Mantenimiento (solo Administrador): productos, categorías e historial de ventas.
 * Cada sección tiene su controlador; este solo alterna las pestañas y mantiene
 * sincronizadas las secciones (por ejemplo, el combo de categorías de Productos se
 * recarga en cuanto se crea, renombra o elimina una categoría).
 */
public class MantenimientoController implements Refrescable {

    @FXML private ToggleButton tglProductos;
    @FXML private ToggleButton tglCategorias;
    @FXML private ToggleButton tglHistorial;

    @FXML private Node productos;
    @FXML private Node categorias;
    @FXML private Node historial;
    @FXML private ProductosController productosController;
    @FXML private CategoriasController categoriasController;
    @FXML private HistorialVentasController historialController;

    @FXML
    public void initialize() {
        tglProductos.setUserData(productos);
        tglCategorias.setUserData(categorias);
        tglHistorial.setUserData(historial);
        TablaUtil.secciones(tglProductos, tglCategorias, tglHistorial);

        categoriasController.setAlCambiar(productosController::refrescar);
        productosController.setAlCambiar(categoriasController::refrescar);
        historialController.setAlAnular(productosController::refrescar);
    }

    @Override
    public void refrescar() {
        productosController.refrescar();
        categoriasController.refrescar();
        historialController.refrescar();
    }
}
