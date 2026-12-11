package com.storepro.service;

import java.util.function.LongSupplier;

/**
 * Bloqueo temporal tras varios intentos fallidos (login y PIN de recuperación).
 * <p>
 * El estado vive en el servicio y no en la pantalla: cerrar sesión o volver a abrir
 * el login no reinicia el contador. Cada bloqueo seguido dura el doble que el anterior
 * (con un tope) y un acceso correcto lo reinicia todo.
 */
final class ControlIntentos {

    private final int maxIntentos;
    private final long bloqueoBaseMs;
    private final long bloqueoMaximoMs;
    private final LongSupplier reloj;

    private int fallos;
    private int bloqueos;
    private long bloqueadoHasta;

    ControlIntentos(int maxIntentos, long bloqueoBaseMs, long bloqueoMaximoMs) {
        this(maxIntentos, bloqueoBaseMs, bloqueoMaximoMs, System::currentTimeMillis);
    }

    /** Constructor con reloj inyectable (pruebas). */
    ControlIntentos(int maxIntentos, long bloqueoBaseMs, long bloqueoMaximoMs, LongSupplier reloj) {
        this.maxIntentos = maxIntentos;
        this.bloqueoBaseMs = bloqueoBaseMs;
        this.bloqueoMaximoMs = bloqueoMaximoMs;
        this.reloj = reloj;
    }

    /** Segundos que faltan para poder reintentar (0 si no hay bloqueo). */
    synchronized long segundosRestantes() {
        long faltan = bloqueadoHasta - reloj.getAsLong();
        return faltan <= 0 ? 0 : (faltan + 999) / 1000;
    }

    /** Lanza {@link NegocioException} si hay un bloqueo vigente. */
    synchronized void verificar(String accion) {
        long segundos = segundosRestantes();
        if (segundos > 0) {
            throw new NegocioException("Demasiados intentos fallidos. Espere " + segundos
                    + " s para " + accion + ".");
        }
    }

    /**
     * Registra un intento fallido.
     *
     * @return segundos de bloqueo si este fallo agotó los intentos, o 0 si aún quedan
     */
    synchronized long registrarFallo() {
        fallos++;
        if (fallos < maxIntentos) {
            return 0;
        }
        fallos = 0;
        long duracion = Math.min(bloqueoMaximoMs, bloqueoBaseMs << Math.min(bloqueos, 20));
        bloqueos++;
        bloqueadoHasta = reloj.getAsLong() + duracion;
        return (duracion + 999) / 1000;
    }

    /** Intentos que quedan antes del próximo bloqueo. */
    synchronized int intentosRestantes() {
        return maxIntentos - fallos;
    }

    synchronized int maxIntentos() {
        return maxIntentos;
    }

    synchronized void registrarExito() {
        fallos = 0;
        bloqueos = 0;
        bloqueadoHasta = 0;
    }
}
