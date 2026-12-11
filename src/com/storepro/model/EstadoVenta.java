package com.storepro.model;

/** Estado de una venta; coincide con los valores de {@code ventas.estado}. */
public enum EstadoVenta {
    ACTIVA("Activa"),
    ANULADA("Anulada");

    private final String valor;

    EstadoVenta(String valor) {
        this.valor = valor;
    }

    /** Valor guardado en la base de datos. */
    public String getValor() { return valor; }

    public static EstadoVenta desde(String valor) {
        return ANULADA.valor.equalsIgnoreCase(valor) ? ANULADA : ACTIVA;
    }
}
