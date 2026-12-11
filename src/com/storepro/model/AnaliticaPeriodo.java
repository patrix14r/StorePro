package com.storepro.model;

import java.util.List;

/** Datos del gráfico principal del Panel para un periodo. */
public record AnaliticaPeriodo(PeriodoGrafico periodo,
                               RangoFechas rango,
                               List<PuntoSerie> serie,
                               ResumenVentas resumen,
                               List<ProductoVendido> topProductos) {
}
