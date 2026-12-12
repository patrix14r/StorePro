package com.storepro.util;

import com.storepro.service.NegocioException;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;

import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * Fábrica de {@link TextFormatter} reutilizables y lectores tipados de campos.
 * <p>
 * Cada método devuelve una instancia nueva (un TextFormatter solo puede
 * asociarse a un único control).
 */
public final class ValidadorUI {

    private static final Pattern ENTERO_POSITIVO = Pattern.compile("|[1-9]\\d{0,6}");
    private static final Pattern ENTERO_NO_NEGATIVO = Pattern.compile("|0|[1-9]\\d{0,6}");
    private static final Pattern DECIMAL_POSITIVO = Pattern.compile("\\d{0,7}(\\.\\d{0,2})?");
    private static final Pattern DNI_PARCIAL = Pattern.compile("\\d{0,8}");
    private static final Pattern RUC_PARCIAL = Pattern.compile("\\d{0,11}");
    private static final Pattern TELEFONO_PARCIAL = Pattern.compile("\\d{0,9}");
    private static final Pattern CODIGO_PARCIAL = Pattern.compile("[0-9A-Za-z-]{0,20}");

    private ValidadorUI() {
    }

    private static TextFormatter<String> formatter(Pattern patron) {
        UnaryOperator<TextFormatter.Change> filtro = change ->
                patron.matcher(change.getControlNewText()).matches() ? change : null;
        return new TextFormatter<>(filtro);
    }

    /** Enteros &gt; 0 (no permite escribir 0, signos ni decimales). */
    public static TextFormatter<String> enteroPositivo() {
        return formatter(ENTERO_POSITIVO);
    }

    /** Enteros &gt;= 0 (para stock). */
    public static TextFormatter<String> enteroNoNegativo() {
        return formatter(ENTERO_NO_NEGATIVO);
    }

    /** Decimales sin signo, máximo 2 decimales. El valor &gt; 0 se valida al leerlo. */
    public static TextFormatter<String> decimalPositivo() {
        return formatter(DECIMAL_POSITIVO);
    }

    /** DNI: hasta 8 dígitos (se exige exactamente 8 al validar). */
    public static TextFormatter<String> dni() {
        return formatter(DNI_PARCIAL);
    }

    /** RUC: hasta 11 dígitos (se exige exactamente 11 al validar). */
    public static TextFormatter<String> ruc() {
        return formatter(RUC_PARCIAL);
    }

    /** Teléfono: hasta 9 dígitos (se exige exactamente 9 al validar). */
    public static TextFormatter<String> telefono() {
        return formatter(TELEFONO_PARCIAL);
    }

    /** Documento de cliente: hasta 11 dígitos (se exige DNI de 8 o RUC de 11 al validar). */
    public static TextFormatter<String> documento() {
        return formatter(RUC_PARCIAL);
    }

    /** Código de producto: letras, dígitos o guiones, hasta 20 caracteres. */
    public static TextFormatter<String> codigoProducto() {
        return formatter(CODIGO_PARCIAL);
    }

    /** Texto libre con longitud máxima (igual a la de la columna en MySQL). */
    public static TextFormatter<String> longitudMaxima(int maximo) {
        UnaryOperator<TextFormatter.Change> filtro = change ->
                change.getControlNewText().length() <= maximo ? change : null;
        return new TextFormatter<>(filtro);
    }

    // ─── Lectores tipados ───────────────────────────────────────

    public static int leerEnteroPositivo(TextField campo, String nombre) {
        String txt = campo.getText() == null ? "" : campo.getText().trim();
        if (txt.isEmpty()) {
            throw new NegocioException("Ingrese " + nombre + ".");
        }
        try {
            int valor = Integer.parseInt(txt);
            if (valor <= 0) {
                throw new NegocioException(capitalizar(nombre) + " debe ser mayor que 0.");
            }
            return valor;
        } catch (NumberFormatException e) {
            throw new NegocioException(capitalizar(nombre) + " debe ser un número entero válido.");
        }
    }

    public static int leerEnteroNoNegativo(TextField campo, String nombre) {
        String txt = campo.getText() == null ? "" : campo.getText().trim();
        if (txt.isEmpty()) {
            throw new NegocioException("Ingrese " + nombre + ".");
        }
        try {
            int valor = Integer.parseInt(txt);
            if (valor < 0) {
                throw new NegocioException(capitalizar(nombre) + " no puede ser negativo.");
            }
            return valor;
        } catch (NumberFormatException e) {
            throw new NegocioException(capitalizar(nombre) + " debe ser un número entero válido.");
        }
    }

    public static double leerDecimalPositivo(TextField campo, String nombre) {
        String txt = campo.getText() == null ? "" : campo.getText().trim();
        if (txt.isEmpty()) {
            throw new NegocioException("Ingrese " + nombre + ".");
        }
        try {
            double valor = Double.parseDouble(txt);
            // Misma regla que los servicios: "0", "0.00", "00.0" o un valor que redondee a 0.00 no pasan.
            if (!Validacion.esPrecioValido(valor)) {
                throw new NegocioException(capitalizar(nombre) + " debe ser mayor que S/ 0.00 y no superar S/ 9,999,999.99.");
            }
            return Validacion.redondear(valor);
        } catch (NumberFormatException e) {
            throw new NegocioException(capitalizar(nombre) + " debe ser un número válido.");
        }
    }

    private static String capitalizar(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
