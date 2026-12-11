package com.storepro.model;

/**
 * Cifras de un periodo. Solo las ventas activas suman a lo vendido y a la ganancia;
 * las anuladas se informan aparte.
 *
 * @param totalVendido   suma de las ventas activas
 * @param tickets        número de ventas activas
 * @param costoVendido   costo (al momento de la venta) de lo vendido en ventas activas
 * @param anuladas       número de ventas anuladas
 * @param montoAnulado   suma de las ventas anuladas
 * @param totalCompras   suma de las compras a proveedores
 * @param numeroCompras  número de compras a proveedores
 */
public record ResumenVentas(double totalVendido,
                            int tickets,
                            double costoVendido,
                            int anuladas,
                            double montoAnulado,
                            double totalCompras,
                            int numeroCompras) {

    public static final ResumenVentas VACIO = new ResumenVentas(0, 0, 0, 0, 0, 0, 0);

    /** Ventas menos el costo de lo vendido. */
    public double ganancia() {
        return Math.round((totalVendido - costoVendido) * 100.0) / 100.0;
    }

    /** Ganancia sobre lo vendido, en porcentaje (0 si no hubo ventas). */
    public double margen() {
        return totalVendido <= 0 ? 0 : ganancia() * 100.0 / totalVendido;
    }

    public double ticketPromedio() {
        return tickets == 0 ? 0 : Math.round(totalVendido / tickets * 100.0) / 100.0;
    }
}
