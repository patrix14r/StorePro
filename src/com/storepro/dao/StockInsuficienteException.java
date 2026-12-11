package com.storepro.dao;

import java.sql.SQLException;

/** El stock de un producto cambió y ya no alcanza para completar la venta. */
public class StockInsuficienteException extends SQLException {

    private static final long serialVersionUID = 1L;

    private final int idProducto;

    public StockInsuficienteException(int idProducto, String nombreProducto) {
        super("Stock insuficiente para el producto " + idProducto
                + (nombreProducto == null ? "" : " (" + nombreProducto + ")"));
        this.idProducto = idProducto;
    }

    public int getIdProducto() {
        return idProducto;
    }
}
