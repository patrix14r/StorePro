package com.storepro.util;

import java.util.regex.Pattern;

/**
 * Reglas de formato puras (sin dependencias de JavaFX), compartidas por la capa
 * de servicios y por {@link ValidadorUI}.
 */
public final class Validacion {

    public static final Pattern DNI = Pattern.compile("\\d{8}");
    public static final Pattern RUC = Pattern.compile("\\d{11}");
    public static final Pattern TELEFONO = Pattern.compile("\\d{9}");
    public static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._]{3,20}");
    /** Código de barras o código interno: 3 a 20 letras, dígitos o guiones. */
    public static final Pattern CODIGO_PRODUCTO = Pattern.compile("[0-9A-Za-z-]{3,20}");

    /** Precio unitario máximo (el campo de la UI admite 7 enteros y 2 decimales). */
    public static final double MAX_PRECIO = 9_999_999.99;
    /** Importe máximo de un subtotal o total: {@code DECIMAL(10,2)} en MySQL. */
    public static final double MAX_IMPORTE = 99_999_999.99;
    /** Cantidad o stock máximo por producto (7 dígitos, como el campo de la UI). */
    public static final int MAX_CANTIDAD = 9_999_999;

    private Validacion() {
    }

    /**
     * Precio válido: número finito, de al menos S/ 0.01 una vez redondeado (0.004 se
     * guardaría como 0.00) y dentro del máximo. Rechaza NaN e infinito, que pasarían
     * una comparación simple {@code <= 0}.
     */
    public static boolean esPrecioValido(double valor) {
        return Double.isFinite(valor) && valor <= MAX_PRECIO && redondear(valor) >= 0.01;
    }

    public static boolean esDni(String s) {
        return s != null && DNI.matcher(s).matches();
    }

    public static boolean esRuc(String s) {
        return s != null && RUC.matcher(s).matches();
    }

    /** Documento de cliente: DNI (8 dígitos) o RUC (11 dígitos). */
    public static boolean esDocumentoCliente(String s) {
        return esDni(s) || esRuc(s);
    }

    public static boolean esCodigoProducto(String s) {
        return s != null && CODIGO_PRODUCTO.matcher(s).matches();
    }

    public static boolean esTelefono(String s) {
        return s != null && TELEFONO.matcher(s).matches();
    }

    /** Teléfono opcional: vacío o exactamente 9 dígitos. */
    public static boolean esTelefonoOpcional(String s) {
        return s == null || s.isBlank() || esTelefono(s.trim());
    }

    public static boolean esUsername(String s) {
        return s != null && USERNAME.matcher(s).matches();
    }

    public static boolean vacio(String s) {
        return s == null || s.isBlank();
    }

    /** Quita espacios al inicio y al final y reduce los espacios internos a uno ("  Lácteos   y quesos " → "Lácteos y quesos"). */
    public static String normalizarEspacios(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ");
    }

    /**
     * Redondeo monetario a 2 decimales (HALF_UP).
     *
     * @throws IllegalArgumentException si el valor es NaN o infinito
     */
    public static double redondear(double valor) {
        if (!Double.isFinite(valor)) {
            throw new IllegalArgumentException("Monto no válido: " + valor);
        }
        return java.math.BigDecimal.valueOf(valor)
                .setScale(2, java.math.RoundingMode.HALF_UP)
                .doubleValue();
    }
}
