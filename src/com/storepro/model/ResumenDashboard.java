package com.storepro.model;

/** Métricas rápidas del panel principal (solo ventas activas). */
public record ResumenDashboard(int totalProductos,
                               int productosStockBajo,
                               int ventasHoy,
                               double montoVentasHoy,
                               double montoVentasAyer,
                               double valorInventario) {
}
