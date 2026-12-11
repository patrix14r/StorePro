package com.storepro.model;

import java.util.Locale;

/**
 * Cliente de ventas. {@code numDocumento} es un DNI (8 dígitos, persona) o un
 * RUC (11 dígitos, empresa). El ID 1 es "Público General" y está protegido.
 */
public class Cliente extends Persona {

    /** Cliente genérico sembrado en la BD: nunca se modifica ni se elimina. */
    public static final int ID_PUBLICO_GENERAL = 1;

    private String telefono;
    private String direccion;
    /** Ventas registradas a nombre del cliente (solo informativo; lo llena el listado). */
    private int cantidadVentas;

    public Cliente() {
        super();
    }

    public Cliente(int id, String nombre, String numDocumento, String telefono, String direccion) {
        super(id, nombre, numDocumento);
        this.telefono = telefono;
        this.direccion = direccion;
    }
    public Cliente(int id, String nombre, String numDocumento) {
        super(id, nombre, numDocumento);
    }
    public Cliente(int id, String nombre, String numDocumento, String telefono) {
        super(id, nombre, numDocumento);
        this.telefono = telefono;
    }


    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }

    public String getDireccion() { return direccion; }
    public void setDireccion(String direccion) { this.direccion = direccion; }

    public int getCantidadVentas() { return cantidadVentas; }
    public void setCantidadVentas(int cantidadVentas) { this.cantidadVentas = cantidadVentas; }

    /** "DNI" o "RUC" según la longitud del documento. */
    public String getTipoDocumento() {
        return numDocumento != null && numDocumento.length() == 11 ? "RUC" : "DNI";
    }

    public boolean esPublicoGeneral() {
        return id == ID_PUBLICO_GENERAL;
    }

    /** Coincidencia de búsqueda por documento, nombre o teléfono (case-insensitive). */
    public boolean coincide(String filtro) {
        if (filtro == null || filtro.isBlank()) {
            return true;
        }
        String f = filtro.toLowerCase(Locale.ROOT).trim();
        return (numDocumento != null && numDocumento.contains(f))
                || (nombre != null && nombre.toLowerCase(Locale.ROOT).contains(f))
                || (telefono != null && telefono.contains(f));
    }
}
