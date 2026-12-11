package com.storepro.service;

import com.storepro.dao.ProductoDAO;
import com.storepro.dao.VentaDAO;
import com.storepro.model.ResumenDashboard;
import com.storepro.util.SesionUsuario;

import java.time.LocalDate;

/** Métricas del panel principal (solo Administrador). */
public class DashboardService {

    private final ProductoDAO productoDAO = new ProductoDAO();
    private final VentaDAO ventaDAO = new VentaDAO();

    public ResumenDashboard resumen() {
        SesionUsuario.requerirAdmin();
        return Datos.ejecutar("Error al calcular las métricas del panel", () -> {
            LocalDate hoy = LocalDate.now();
            double[] inv = productoDAO.resumenInventario(ProductoService.umbralStockBajo());
            double[] ventasHoy = ventaDAO.resumenDia(hoy);
            double[] ventasAyer = ventaDAO.resumenDia(hoy.minusDays(1));
            return new ResumenDashboard((int) inv[0], (int) inv[1], (int) ventasHoy[0], ventasHoy[1],
                    ventasAyer[1], inv[2]);
        });
    }
}
