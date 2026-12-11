package com.storepro.model;

import java.util.List;

/** Cierre de caja de un día o de un mes. */
public record CierreCaja(Tipo tipo,
                         RangoFechas rango,
                         ResumenVentas resumen,
                         List<VentasCajero> porCajero,
                         List<ProductoVendido> topProductos) {

    public enum Tipo { DIARIO, MENSUAL }
}
