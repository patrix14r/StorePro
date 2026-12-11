package com.storepro.model;

/**
 * Filtros combinables (Y) del historial de ventas.
 *
 * @param rango  días incluidos
 * @param texto  cliente, documento o N° de venta; vacío = sin filtro
 * @param estado {@code null} = todas
 */
public record FiltroVentas(RangoFechas rango, String texto, EstadoVenta estado) {
}
