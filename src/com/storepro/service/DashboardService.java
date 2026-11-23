package com.storepro.service;

import com.storepro.dao.ProductoDAO;
import com.storepro.dao.VentaDAO;
import com.storepro.model.ResumenDashboard;

public class DashboardService {

    private final ProductoDAO productoDAO = new ProductoDAO();
    private final VentaDAO ventaDAO = new VentaDAO();

    public ResumenDashboard resumen() {
        return Datos.ejecutar("Error al calcular las métricas del panel", () -> {
            double[] inv = productoDAO.resumenInventario(ProductoService.umbralStockBajo());
            double[] hoy = ventaDAO.resumenHoy();
            return new ResumenDashboard((int) inv[0], (int) inv[1], (int) hoy[0], hoy[1], inv[2]);
        });
    }
}
