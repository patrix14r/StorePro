package com.storepro.controller;

import javafx.scene.shape.SVGPath;

/**
 * Íconos lineales de la aplicación (cuadrícula de 24 px, trazo uniforme).
 * <p>
 * Todos se dibujan con trazo, nunca con relleno: el color, el grosor y las puntas
 * redondeadas los define la clase CSS {@code icono}. Desde FXML se usan así:
 * <pre>{@code
 * <SVGPath styleClass="icono"><content><Iconos fx:constant="INICIO"/></content></SVGPath>
 * }</pre>
 * Prohibido usar emojis o caracteres Unicode como íconos.
 */
public final class Iconos {

    private Iconos() {
    }

    public static final String MARCA =
            "M4.5 4h15L21 9H3z M3 9h18v1a3 3 0 0 1-6 0a3 3 0 0 1-6 0a3 3 0 0 1-6 0z "
                    + "M5 12.5V20h14v-7.5 M10 20v-4.5h4V20";

    public static final String INICIO =
            "M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8 "
                    + "M3 10a2 2 0 0 1 .71-1.53l7-6a2 2 0 0 1 2.58 0l7 6A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5"
                    + "a2 2 0 0 1-2-2z";

    public static final String INVENTARIO =
            "M11 21.73a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4"
                    + "A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73z M12 22V12 M3.29 7L12 12l8.71-5 M7.5 4.27l9 5.15";

    public static final String CAJA =
            "M2.05 2.05h2l2.66 12.42a2 2 0 0 0 2 1.58h9.78a2 2 0 0 0 1.95-1.57l1.65-7.43H5.12 "
                    + "M9 21a1 1 0 1 1-2 0a1 1 0 1 1 2 0z M20 21a1 1 0 1 1-2 0a1 1 0 1 1 2 0z";

    public static final String COMPRAS =
            "M14 18V6a2 2 0 0 0-2-2H4a2 2 0 0 0-2 2v11a1 1 0 0 0 1 1h2 M15 18H9 "
                    + "M19 18h2a1 1 0 0 0 1-1v-3.65a1 1 0 0 0-.22-.62l-3.48-4.35A1 1 0 0 0 17.52 8H14 "
                    + "M19 18a2 2 0 1 1-4 0a2 2 0 1 1 4 0z M9 18a2 2 0 1 1-4 0a2 2 0 1 1 4 0z";

    public static final String MANTENIMIENTO =
            "M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91"
                    + "a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z";

    public static final String PROVEEDORES =
            "M18 21V10a1 1 0 0 0-1-1H7a1 1 0 0 0-1 1v11 "
                    + "M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V8a2 2 0 0 1 1.13-1.8l7.95-3.97a2 2 0 0 1 1.84 0"
                    + "l7.95 3.97A2 2 0 0 1 22 8z M6 13h12 M6 17h12";

    public static final String EMPLEADOS =
            "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2 M13 7a4 4 0 1 1-8 0a4 4 0 1 1 8 0z "
                    + "M22 21v-2a4 4 0 0 0-3-3.87 M16 3.13a4 4 0 0 1 0 7.75";

    public static final String BUSCAR =
            "M19 11a8 8 0 1 1-16 0a8 8 0 1 1 16 0z M21 21l-4.3-4.3";

    public static final String SALIR =
            "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4 M16 17l5-5-5-5 M21 12H9";

    public static final String SOL =
            "M16 12a4 4 0 1 1-8 0a4 4 0 1 1 8 0z M12 2v2 M12 20v2 M4.93 4.93l1.41 1.41 "
                    + "M17.66 17.66l1.41 1.41 M2 12h2 M20 12h2 M6.34 17.66l-1.41 1.41 M19.07 4.93l-1.41 1.41";

    public static final String LUNA =
            "M12 3a6 6 0 0 0 9 9a9 9 0 1 1-9-9z";

    public static final String ALERTA =
            "M21.73 18l-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3z M12 9v4 M12 17h.01";

    public static final String CHEQUE =
            "M22 12a10 10 0 1 1-20 0a10 10 0 1 1 20 0z M8.5 12.5l2.5 2.5 4.5-5";

    public static final String FLECHA_DERECHA =
            "M5 12h14 M13 6l6 6-6 6";

    public static final String RECIBO =
            "M4 2v20l2-1 2 1 2-1 2 1 2-1 2 1 2-1 2 1V2l-2 1-2-1-2 1-2-1-2 1-2-1-2 1z "
                    + "M16 8H8 M16 12H8 M13 16H8";

    public static final String CODIGO_BARRAS =
            "M3 7V5a2 2 0 0 1 2-2h2 M17 3h2a2 2 0 0 1 2 2v2 M21 17v2a2 2 0 0 1-2 2h-2 "
                    + "M7 21H5a2 2 0 0 1-2-2v-2 M8 7v10 M12 7v10 M16 7v10";

    public static final String CLIENTE =
            "M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2 M16 7a4 4 0 1 1-8 0a4 4 0 1 1 8 0z";

    public static final String PAPELERA =
            "M3 6h18 M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6 M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2";

    public static final String QUITAR =
            "M18 6L6 18 M6 6l12 12";

    public static final String MAS =
            "M5 12h14 M12 5v14";

    public static final String REPORTES =
            "M3 3v16a2 2 0 0 0 2 2h16 M18 17V9 M13 17V5 M8 17v-3";

    public static final String CALENDARIO =
            "M8 2v4 M16 2v4 M5 4h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z M3 10h18";

    public static final String IMPRESORA =
            "M6 9V3h12v6 M6 18H4a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2h-2 "
                    + "M6 14h12v7H6z";

    public static final String DESCARGAR =
            "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4 M7 10l5 5 5-5 M12 15V3";

    public static final String ANULAR =
            "M22 12a10 10 0 1 1-20 0a10 10 0 1 1 20 0z M15 9l-6 6 M9 9l6 6";

    /** Crea un ícono con la clase CSS {@code icono} y, opcionalmente, clases adicionales. */
    public static SVGPath crear(String contenido, String... clases) {
        SVGPath p = new SVGPath();
        p.setContent(contenido);
        p.getStyleClass().add("icono");
        p.getStyleClass().addAll(clases);
        return p;
    }
}
