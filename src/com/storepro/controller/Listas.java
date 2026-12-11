package com.storepro.controller;

import com.storepro.model.ProductoVendido;
import com.storepro.util.Formato;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

/** Piezas de lista compartidas por el Panel y los Reportes (ranking y estado vacío). */
final class Listas {

    private Listas() {
    }

    /** Estado vacío con ícono y un texto que explica qué aparecerá ahí. */
    static VBox estadoVacio(String icono, String claseIcono, String mensaje) {
        Label texto = new Label(mensaje);
        texto.getStyleClass().add("hint");
        texto.setWrapText(true);
        VBox caja = new VBox(Iconos.crear(icono, claseIcono), texto);
        caja.getStyleClass().add("estado-vacio");
        return caja;
    }

    /** Ranking compacto de productos: puesto, nombre, unidades y monto, una fila por producto. */
    static void ranking(VBox lista, List<ProductoVendido> productos, String mensajeVacio) {
        lista.getChildren().clear();
        if (productos.isEmpty()) {
            lista.getChildren().add(estadoVacio(Iconos.REPORTES, "icono-acento", mensajeVacio));
            return;
        }
        for (int i = 0; i < productos.size(); i++) {
            ProductoVendido p = productos.get(i);
            Label puesto = new Label(String.valueOf(i + 1));
            puesto.getStyleClass().addAll("ranking", i == 0 ? "ranking-primero" : "ranking-resto");
            puesto.setMinWidth(Region.USE_PREF_SIZE);

            Label nombre = new Label(p.nombre());
            nombre.getStyleClass().add("fila-titulo");
            nombre.setMinWidth(0);
            nombre.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(nombre, Priority.ALWAYS);

            Label unidades = new Label(p.unidades() + " u.");
            unidades.getStyleClass().add("fila-sub");
            unidades.setMinWidth(Region.USE_PREF_SIZE);
            Label monto = new Label(Formato.moneda(p.monto()));
            monto.getStyleClass().add("fila-monto");
            monto.setMinWidth(Region.USE_PREF_SIZE);

            HBox fila = new HBox(puesto, nombre, unidades, monto);
            fila.getStyleClass().addAll("fila-lista", "fila-compacta");
            // Si la lista tiene alto de sobra (pantalla completa), las filas se lo reparten.
            VBox.setVgrow(fila, Priority.SOMETIMES);
            if (i == productos.size() - 1) {
                fila.getStyleClass().add("fila-ultima");
            }
            Tooltip.install(fila, new Tooltip(p.nombre() + "\n" + p.unidades()
                    + (p.unidades() == 1 ? " unidad · " : " unidades · ") + Formato.moneda(p.monto())));
            lista.getChildren().add(fila);
        }
    }
}
