package com.storepro.model;

/** Métricas rápidas del panel principal. */
public record ResumenDashboard(int totalProductos,
                               int productosStockBajo,
                               int ventasHoy,
                               double montoVentasHoy,
                               double valorInventario) {
}
