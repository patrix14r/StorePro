package com.storepro.service;

import com.storepro.dao.ReporteDAO;
import com.storepro.model.AnaliticaPeriodo;
import com.storepro.model.CierreCaja;
import com.storepro.model.PeriodoGrafico;
import com.storepro.model.PeriodoGrafico.Agrupacion;
import com.storepro.model.PuntoSerie;
import com.storepro.model.RangoFechas;
import com.storepro.util.SesionUsuario;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Analítica del Panel y Cierre de caja (solo Administrador). Las cifras salen de
 * consultas agregadas en MySQL; aquí se definen los rangos de cada periodo, se
 * validan las fechas y se completan con cero los días o meses sin ventas.
 */
public class ReporteService {

    public static final int TOP_PRODUCTOS = 5;

    private final ReporteDAO dao = new ReporteDAO();

    /** Datos del gráfico principal, sus métricas y el Top 5 del periodo. */
    public AnaliticaPeriodo analitica(PeriodoGrafico periodo) {
        SesionUsuario.requerirAdmin();
        if (periodo == null) {
            throw new NegocioException("Seleccione un periodo.");
        }
        LocalDate hoy = LocalDate.now();
        RangoFechas rango = rango(periodo, hoy);
        return Datos.ejecutar("Error al calcular la analítica del periodo", () -> new AnaliticaPeriodo(
                periodo, rango,
                completarSerie(dao.serieVentas(rango.inicio(), rango.fin(), periodo.getAgrupacion()),
                        rango, periodo.getAgrupacion()),
                dao.resumen(rango.inicio(), rango.fin()),
                dao.topProductos(rango.inicio(), rango.fin(), TOP_PRODUCTOS)));
    }

    /** Cierre de caja de un día. No admite fechas futuras. */
    public CierreCaja cierreDiario(LocalDate dia) {
        SesionUsuario.requerirAdmin();
        if (dia == null) {
            throw new NegocioException("Seleccione el día del cierre.");
        }
        if (dia.isAfter(LocalDate.now())) {
            throw new NegocioException("No se puede generar el cierre de un día futuro.");
        }
        return cierre(CierreCaja.Tipo.DIARIO, RangoFechas.dia(dia));
    }

    /** Cierre de un mes completo; el mes en curso se cierra hasta hoy. */
    public CierreCaja cierreMensual(YearMonth mes) {
        SesionUsuario.requerirAdmin();
        if (mes == null) {
            throw new NegocioException("Seleccione el mes y el año del cierre.");
        }
        LocalDate hoy = LocalDate.now();
        if (mes.isAfter(YearMonth.from(hoy))) {
            throw new NegocioException("No se puede generar el cierre de un mes futuro.");
        }
        return cierre(CierreCaja.Tipo.MENSUAL, rangoMes(mes, hoy));
    }

    private CierreCaja cierre(CierreCaja.Tipo tipo, RangoFechas rango) {
        return Datos.ejecutar("Error al generar el cierre de caja", () -> new CierreCaja(tipo, rango,
                dao.resumen(rango.inicio(), rango.fin()),
                dao.ventasPorCajero(rango.inicio(), rango.fin()),
                dao.topProductos(rango.inicio(), rango.fin(), TOP_PRODUCTOS)));
    }

    // ════════════════════════════════════════════════════════════
    //  Reglas puras (sin BD): públicas para poder probarlas
    // ════════════════════════════════════════════════════════════

    /**
     * Días que cubre cada periodo: los últimos 7 días incluyen hoy; "Este mes" va del día 1
     * a hoy; los últimos 6 meses empiezan el día 1 del mes de hace 5 meses.
     */
    public static RangoFechas rango(PeriodoGrafico periodo, LocalDate hoy) {
        return switch (periodo) {
            case ULTIMOS_7_DIAS -> new RangoFechas(hoy.minusDays(6), hoy);
            case ESTE_MES -> new RangoFechas(hoy.withDayOfMonth(1), hoy);
            case ULTIMOS_6_MESES -> new RangoFechas(hoy.withDayOfMonth(1).minusMonths(5), hoy);
        };
    }

    /** Mes completo, o hasta hoy si es el mes en curso. */
    public static RangoFechas rangoMes(YearMonth mes, LocalDate hoy) {
        LocalDate fin = mes.atEndOfMonth();
        return new RangoFechas(mes.atDay(1), fin.isAfter(hoy) ? hoy : fin);
    }

    /** Una barra por cada día (o mes) del rango, en orden; los vacíos van con cero. */
    public static List<PuntoSerie> completarSerie(List<PuntoSerie> datos, RangoFechas rango, Agrupacion agrupacion) {
        Map<LocalDate, PuntoSerie> porFecha = new HashMap<>();
        for (PuntoSerie p : datos) {
            porFecha.put(p.fecha(), p);
        }
        List<PuntoSerie> serie = new ArrayList<>();
        LocalDate cursor = agrupacion == Agrupacion.MES ? rango.desde().withDayOfMonth(1) : rango.desde();
        while (!cursor.isAfter(rango.hasta())) {
            serie.add(porFecha.getOrDefault(cursor, new PuntoSerie(cursor, 0, 0)));
            cursor = agrupacion == Agrupacion.MES ? cursor.plusMonths(1) : cursor.plusDays(1);
        }
        return serie;
    }
}
