package com.storepro.model;

/** Periodos del gráfico principal del Panel y cómo se agrupa cada uno. */
public enum PeriodoGrafico {
    ULTIMOS_7_DIAS("Últimos 7 días", Agrupacion.DIA),
    ESTE_MES("Este mes", Agrupacion.DIA),
    ULTIMOS_6_MESES("Últimos 6 meses", Agrupacion.MES);

    /** Unidad de cada barra del gráfico. */
    public enum Agrupacion { DIA, MES }

    private final String etiqueta;
    private final Agrupacion agrupacion;

    PeriodoGrafico(String etiqueta, Agrupacion agrupacion) {
        this.etiqueta = etiqueta;
        this.agrupacion = agrupacion;
    }

    public String getEtiqueta() { return etiqueta; }

    public Agrupacion getAgrupacion() { return agrupacion; }
}
