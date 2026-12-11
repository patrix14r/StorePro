package com.storepro.controller;

import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.ToggleButton;

/**
 * Mantenimiento (solo Administrador): productos y categorías. El historial de ventas
 * vive en Reportes.
 * Cada sección tiene su controlador; este solo alterna las pestañas y mantiene
 * sincronizadas las secciones (por ejemplo, el combo de categorías de Productos se
 * recarga en cuanto se crea, renombra o elimina una categoría).
 */
public class MantenimientoController implements Refrescable {

    @FXML private ToggleButton tglProductos;
    @FXML private ToggleButton tglCategorias;

    @FXML private Node productos;
    @FXML private Node categorias;
    @FXML private ProductosController productosController;
    @FXML private CategoriasController categoriasController;

    @FXML
    public void initialize() {
        tglProductos.setUserData(productos);
        tglCategorias.setUserData(categorias);
        TablaUtil.secciones(tglProductos, tglCategorias);

        categoriasController.setAlCambiar(productosController::refrescar);
        productosController.setAlCambiar(categoriasController::refrescar);
    }

    @Override
    public void refrescar() {
        productosController.refrescar();
        categoriasController.refrescar();
    }
}
