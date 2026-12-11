package com.storepro.controller;

import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.ToggleButton;

/**
 * Reportes (solo Administrador): historial de ventas con anulación y cierre de caja
 * diario o mensual. Cada sección tiene su controlador; este solo alterna las pestañas
 * y recarga la sección visible al volver a la vista.
 */
public class ReportesController implements Refrescable {

    @FXML private ToggleButton tglHistorial;
    @FXML private ToggleButton tglCierre;

    @FXML private Node historial;
    @FXML private Node cierre;
    @FXML private HistorialVentasController historialController;
    @FXML private CierreCajaController cierreController;

    @FXML
    public void initialize() {
        tglHistorial.setUserData(historial);
        tglCierre.setUserData(cierre);
        TablaUtil.secciones(tglHistorial, tglCierre);
        // Al cambiar de pestaña se recarga: una anulación en el historial se refleja en el cierre.
        tglHistorial.selectedProperty().addListener((o, a, marcada) -> {
            if (marcada) {
                historialController.refrescar();
            }
        });
        tglCierre.selectedProperty().addListener((o, a, marcada) -> {
            if (marcada) {
                cierreController.refrescar();
            }
        });
    }

    @Override
    public void refrescar() {
        if (tglCierre.isSelected()) {
            cierreController.refrescar();
        } else {
            historialController.refrescar();
        }
    }
}
