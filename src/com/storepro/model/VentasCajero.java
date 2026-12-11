package com.storepro.model;

/** Desglose del cierre por usuario que registró las ventas. */
public record VentasCajero(int idUsuario,
                           String nombre,
                           String rol,
                           int tickets,
                           double total,
                           int anuladas) {
}
