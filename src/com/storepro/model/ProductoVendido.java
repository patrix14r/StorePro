package com.storepro.model;

/** Producto del ranking de más vendidos de un periodo. */
public record ProductoVendido(int idProducto, String nombre, int unidades, double monto) {
}
