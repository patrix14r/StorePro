package com.storepro.controller;

import com.storepro.model.Venta;
import com.storepro.service.NegocioException;
import com.storepro.service.VentaService;
import com.storepro.util.AlertaUtil;
import com.storepro.util.Formato;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;

/** Mantenimiento › Historial de ventas, con anulación que restituye el stock. */
public class HistorialVentasController implements Refrescable {

    @FXML private TableView<Venta> tablaHistorial;
    @FXML private TableColumn<Venta, Integer> colIdVenta;
    @FXML private TableColumn<Venta, String> colFecha;
    @FXML private TableColumn<Venta, String> colCajero;
    @FXML private TableColumn<Venta, String> colCliente;
    @FXML private TableColumn<Venta, Double> colTotal;

    private final VentaService ventaService = new VentaService();
    private Runnable alAnular = () -> { };

    @FXML
    public void initialize() {
        colIdVenta.setCellValueFactory(new PropertyValueFactory<>("idVenta"));
        colFecha.setCellValueFactory(new PropertyValueFactory<>("fecha"));
        colCajero.setCellValueFactory(new PropertyValueFactory<>("cajero"));
        colCliente.setCellValueFactory(new PropertyValueFactory<>("cliente"));
        colTotal.setCellValueFactory(new PropertyValueFactory<>("total"));
        colTotal.setCellFactory(Formato.celdaMoneda());
    }

    /** Se ejecuta tras anular una venta (el stock de los productos cambió). */
    void setAlAnular(Runnable accion) {
        alAnular = accion == null ? () -> { } : accion;
    }

    @Override
    public void refrescar() {
        try {
            tablaHistorial.setItems(FXCollections.observableArrayList(ventaService.listarVentas()));
        } catch (NegocioException e) {
            AlertaUtil.error("Historial de ventas", e.getMessage());
        }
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
            alAnular.run();
        } catch (NegocioException e) {
            AlertaUtil.error("No se pudo anular", e.getMessage());
        }
    }
}
