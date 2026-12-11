package com.storepro.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Rango de días cerrado {@code [desde, hasta]}. Las consultas lo usan como intervalo
 * semiabierto {@code [inicio, fin)} para aprovechar el índice de fechas.
 */
public record RangoFechas(LocalDate desde, LocalDate hasta) {

    public RangoFechas {
        if (desde == null || hasta == null) {
            throw new IllegalArgumentException("El rango de fechas está incompleto.");
        }
        if (hasta.isBefore(desde)) {
            throw new IllegalArgumentException("La fecha final es anterior a la inicial.");
        }
    }

    public static RangoFechas dia(LocalDate dia) {
        return new RangoFechas(dia, dia);
    }

    /** Primer instante incluido. */
    public LocalDateTime inicio() {
        return desde.atStartOfDay();
    }

    /** Primer instante excluido (medianoche del día siguiente a {@code hasta}). */
    public LocalDateTime fin() {
        return hasta.plusDays(1).atStartOfDay();
    }
}
