package com.storepro.dao;

import com.storepro.model.PeriodoGrafico.Agrupacion;
import com.storepro.model.ProductoVendido;
import com.storepro.model.PuntoSerie;
import com.storepro.model.ResumenVentas;
import com.storepro.model.VentasCajero;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Consultas agregadas para el Panel y el Cierre de caja. Todas reciben un intervalo
 * semiabierto {@code [desde, hasta)} sobre {@code fecha} (usa el índice
 * {@code ix_ventas_fecha}) y solo cuentan como vendidas las ventas activas.
 */
public class ReporteDAO {

    private static final String RANGO = "v.fecha >= ? AND v.fecha < ?";

    /**
     * Ventas activas agrupadas por día o por mes. Solo devuelve los grupos con ventas;
     * el servicio completa los días o meses vacíos con cero.
     */
    public List<PuntoSerie> serieVentas(LocalDateTime desde, LocalDateTime hasta, Agrupacion agrupacion)
            throws SQLException {
        String clave = agrupacion == Agrupacion.MES ? "DATE_FORMAT(v.fecha, '%Y-%m-01')" : "DATE(v.fecha)";
        String sql = "SELECT " + clave + " AS clave, SUM(v.total) AS monto, COUNT(*) AS ventas "
                + "FROM ventas v WHERE v.estado = 'Activa' AND " + RANGO + " "
                + "GROUP BY clave ORDER BY clave";
        List<PuntoSerie> serie = new ArrayList<>();
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            enlazarRango(ps, desde, hasta);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    serie.add(new PuntoSerie(LocalDate.parse(rs.getString("clave")),
                            rs.getDouble("monto"), rs.getInt("ventas")));
                }
            }
        }
        return serie;
    }

    /** Totales del periodo: ventas activas, costo de lo vendido, anuladas y compras. */
    public ResumenVentas resumen(LocalDateTime desde, LocalDateTime hasta) throws SQLException {
        String sqlVentas = "SELECT COALESCE(SUM(v.estado = 'Activa'), 0), "
                + "COALESCE(SUM(CASE WHEN v.estado = 'Activa' THEN v.total END), 0), "
                + "COALESCE(SUM(v.estado = 'Anulada'), 0), "
                + "COALESCE(SUM(CASE WHEN v.estado = 'Anulada' THEN v.total END), 0) "
                + "FROM ventas v WHERE " + RANGO;
        String sqlCosto = "SELECT COALESCE(SUM(d.cantidad * d.costo_unitario), 0) "
                + "FROM detalle_ventas d JOIN ventas v ON v.id_venta = d.id_venta "
                + "WHERE v.estado = 'Activa' AND " + RANGO;
        String sqlCompras = "SELECT COUNT(*), COALESCE(SUM(c.total), 0) FROM compras c "
                + "WHERE c.fecha >= ? AND c.fecha < ?";

        try (Connection con = Conexion.conectar()) {
            int tickets;
            int anuladas;
            double vendido;
            double anulado;
            try (PreparedStatement ps = con.prepareStatement(sqlVentas)) {
                enlazarRango(ps, desde, hasta);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    tickets = rs.getInt(1);
                    vendido = rs.getDouble(2);
                    anuladas = rs.getInt(3);
                    anulado = rs.getDouble(4);
                }
            }
            double costo;
            try (PreparedStatement ps = con.prepareStatement(sqlCosto)) {
                enlazarRango(ps, desde, hasta);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    costo = rs.getDouble(1);
                }
            }
            int compras;
            double totalCompras;
            try (PreparedStatement ps = con.prepareStatement(sqlCompras)) {
                enlazarRango(ps, desde, hasta);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    compras = rs.getInt(1);
                    totalCompras = rs.getDouble(2);
                }
            }
            return new ResumenVentas(vendido, tickets, costo, anuladas, anulado, totalCompras, compras);
        }
    }

    /** Productos más vendidos (por unidades) en ventas activas del periodo. */
    public List<ProductoVendido> topProductos(LocalDateTime desde, LocalDateTime hasta, int limite)
            throws SQLException {
        String sql = "SELECT p.id_producto, p.nombre, SUM(d.cantidad) AS unidades, SUM(d.subtotal) AS monto "
                + "FROM detalle_ventas d "
                + "JOIN ventas v ON v.id_venta = d.id_venta "
                + "JOIN productos p ON p.id_producto = d.id_producto "
                + "WHERE v.estado = 'Activa' AND " + RANGO + " "
                + "GROUP BY p.id_producto, p.nombre "
                + "ORDER BY unidades DESC, monto DESC, p.nombre LIMIT ?";
        List<ProductoVendido> lista = new ArrayList<>();
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            enlazarRango(ps, desde, hasta);
            ps.setInt(3, limite);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(new ProductoVendido(rs.getInt("id_producto"), rs.getString("nombre"),
                            rs.getInt("unidades"), rs.getDouble("monto")));
                }
            }
        }
        return lista;
    }

    /** Desglose por usuario que registró las ventas del periodo (mayor monto primero). */
    public List<VentasCajero> ventasPorCajero(LocalDateTime desde, LocalDateTime hasta) throws SQLException {
        String sql = "SELECT u.id_usuario, u.nombre_completo, u.rol, "
                + "SUM(v.estado = 'Activa') AS tickets, "
                + "COALESCE(SUM(CASE WHEN v.estado = 'Activa' THEN v.total END), 0) AS total, "
                + "SUM(v.estado = 'Anulada') AS anuladas "
                + "FROM ventas v JOIN usuarios u ON u.id_usuario = v.id_usuario "
                + "WHERE " + RANGO + " "
                + "GROUP BY u.id_usuario, u.nombre_completo, u.rol "
                + "ORDER BY total DESC, u.nombre_completo";
        List<VentasCajero> lista = new ArrayList<>();
        try (Connection con = Conexion.conectar();
             PreparedStatement ps = con.prepareStatement(sql)) {
            enlazarRango(ps, desde, hasta);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(new VentasCajero(rs.getInt("id_usuario"), rs.getString("nombre_completo"),
                            rs.getString("rol"), rs.getInt("tickets"), rs.getDouble("total"),
                            rs.getInt("anuladas")));
                }
            }
        }
        return lista;
    }

    private static void enlazarRango(PreparedStatement ps, LocalDateTime desde, LocalDateTime hasta)
            throws SQLException {
        ps.setObject(1, desde);
        ps.setObject(2, hasta);
    }
}
