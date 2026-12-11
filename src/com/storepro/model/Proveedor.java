package com.storepro.model;

import java.util.Locale;

public class Proveedor {
    private int idProveedor;
    private String ruc;
    private String razonSocial;
    private String telefono;
    /** Productos de su catálogo (proveedor_producto); solo informativo. */
    private int cantidadProductos;

    public Proveedor() {
    }

    public Proveedor(int idProveedor, String ruc, String razonSocial, String telefono) {
        this.idProveedor = idProveedor;
        this.ruc = ruc;
        this.razonSocial = razonSocial;
        this.telefono = telefono;
    }

    public int getIdProveedor() { return idProveedor; }
    public void setIdProveedor(int idProveedor) { this.idProveedor = idProveedor; }

    public String getRuc() { return ruc; }
    public void setRuc(String ruc) { this.ruc = ruc; }

    public String getRazonSocial() { return razonSocial; }
    public void setRazonSocial(String razonSocial) { this.razonSocial = razonSocial; }

    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }

    public int getCantidadProductos() { return cantidadProductos; }
    public void setCantidadProductos(int cantidadProductos) { this.cantidadProductos = cantidadProductos; }

    /** Coincidencia de búsqueda por RUC, razón social o teléfono (case-insensitive). */
    public boolean coincide(String filtro) {
        if (filtro == null || filtro.isBlank()) {
            return true;
        }
        String f = filtro.toLowerCase(Locale.ROOT).trim();
        return (ruc != null && ruc.contains(f))
                || (razonSocial != null && razonSocial.toLowerCase(Locale.ROOT).contains(f))
                || (telefono != null && telefono.contains(f));
    }

    @Override
    public String toString() {
        return razonSocial;
    }
}