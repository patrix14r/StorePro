package com.storepro.model;

import java.util.List;

/**
 * Datos de una venta listos para imprimir su boleta: cabecera, productos y, si se
 * cobró en Caja en ese momento, el efectivo recibido y el vuelto (no se guardan en la
 * base de datos, así que al reimprimir desde el historial no aparecen).
 *
 * @param venta    cabecera (N°, fecha, cajero, cliente, total y estado)
 * @param items    productos tal como se cobraron
 * @param efectivo efectivo recibido, o {@code null} si no se conoce
 * @param vuelto   vuelto entregado, o {@code null} si no se conoce
 */
public record Comprobante(Venta venta, List<DetalleVenta> items, Double efectivo, Double vuelto) {

    public Comprobante {
        if (venta == null) {
            throw new IllegalArgumentException("El comprobante necesita una venta.");
        }
        items = items == null ? List.of() : List.copyOf(items);
    }

    /** Copia con el pago registrado en Caja. */
    public Comprobante conPago(double efectivoRecibido, double vueltoEntregado) {
        return new Comprobante(venta, items, efectivoRecibido, vueltoEntregado);
    }

    public boolean tienePago() {
        return efectivo != null && vuelto != null;
    }

    /** Suma de los importes de cada producto. */
    public double subtotal() {
        double suma = 0;
        for (DetalleVenta d : items) {
            suma += d.getSubtotal();
        }
        return Math.round(suma * 100.0) / 100.0;
    }

    /** Unidades vendidas. */
    public int unidades() {
        return items.stream().mapToInt(DetalleVenta::getCantidad).sum();
    }

    /** "DNI" (8 dígitos), "RUC" (11) o "Doc." para el documento del cliente. */
    public String tipoDocumento() {
        String doc = venta.getDocumentoCliente();
        if (doc == null) {
            return "Doc.";
        }
        return switch (doc.trim().length()) {
            case 8 -> "DNI";
            case 11 -> "RUC";
            default -> "Doc.";
        };
    }
}
