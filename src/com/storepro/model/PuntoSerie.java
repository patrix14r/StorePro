package com.storepro.model;

import java.time.LocalDate;

/** Una barra del gráfico: día (o primer día del mes), monto vendido y número de ventas. */
public record PuntoSerie(LocalDate fecha, double monto, int ventas) {
}
