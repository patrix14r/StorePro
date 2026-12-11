package com.storepro.util;

import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.util.Callback;

import java.util.Locale;

/** Formateo de moneda y celdas de tabla monetarias. */
public final class Formato {

    private Formato() {
    }

    public static String moneda(double valor) {
        return String.format(Locale.US, "S/ %,.2f", valor);
    }

    /** Fábrica de celdas que muestra un Double como moneda, alineado a la derecha. */
    public static <S> Callback<TableColumn<S, Double>, TableCell<S, Double>> celdaMoneda() {
        return col -> new TableCell<>() {
            {
                // Alineación y margen derecho (separa el monto de la barra de scroll) en storepro.css.
                getStyleClass().add("columna-numero");
            }

            @Override
            protected void updateItem(Double item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : moneda(item));
            }
        };
    }
}
