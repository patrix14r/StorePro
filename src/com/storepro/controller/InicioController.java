package com.storepro.controller;

import com.storepro.model.Producto;
import com.storepro.model.ResumenDashboard;
import com.storepro.service.DashboardService;
import com.storepro.service.NegocioException;
import com.storepro.service.ProductoService;
import com.storepro.util.AlertaUtil;
import com.storepro.util.Formato;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

/** Panel principal con tarjetas de métricas y alertas de stock bajo. */
public class InicioController implements Refrescable {

    @FXML private Label lblTotalProductos;
    @FXML private Label lblStockBajo;
    @FXML private Label lblStockBajoHint;
    @FXML private Label lblVentasHoy;
    @FXML private Label lblMontoHoy;
    @FXML private Label lblValorInventario;

    @FXML private TableView<Producto> tablaStockBajo;
    @FXML private TableColumn<Producto, Integer> colId;
    @FXML private TableColumn<Producto, String> colNombre;
    @FXML private TableColumn<Producto, String> colCategoria;
    @FXML private TableColumn<Producto, Integer> colStock;

    private final DashboardService dashboardService = new DashboardService();
    private final ProductoService productoService = new ProductoService();

    @FXML
    public void initialize() {
        TablaUtil.columnasProducto(colId, null, colNombre, colCategoria, null, colStock);
        TablaUtil.resaltarStockBajo(tablaStockBajo);
        lblStockBajoHint.setText("Productos con " + ProductoService.umbralStockBajo() + " unidades o menos");
    }

    @Override
    public void refrescar() {
        try {
            ResumenDashboard r = dashboardService.resumen();
            lblTotalProductos.setText(String.valueOf(r.totalProductos()));
            lblStockBajo.setText(String.valueOf(r.productosStockBajo()));
            lblVentasHoy.setText(String.valueOf(r.ventasHoy()));
            lblMontoHoy.setText(Formato.moneda(r.montoVentasHoy()));
            lblValorInventario.setText(Formato.moneda(r.valorInventario()));
            tablaStockBajo.setItems(FXCollections.observableArrayList(productoService.listarStockBajo()));
        } catch (NegocioException e) {
            AlertaUtil.error("Panel principal", e.getMessage());
        }
    }
}
