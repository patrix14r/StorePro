package com.storepro.model;

import java.util.Locale;

public class Producto {
    private int idProducto;
    private String codigoBarras;
    private String nombre;
    private double precioCompra;
    private double precioVenta;
    private int stock;
    private int idCategoria;
    private String categoria;

    public Producto() {
    }

    public Producto(int idProducto, String codigoBarras, String nombre, double precioCompra, double precioVenta, int stock) {
        this.idProducto = idProducto;
        this.codigoBarras = codigoBarras;
        this.nombre = nombre;
        this.precioCompra = precioCompra;
        this.precioVenta = precioVenta;
        this.stock = stock;
    }

    public int getIdProducto() { return idProducto; }
    public void setIdProducto(int idProducto) { this.idProducto = idProducto; }

    public String getCodigoBarras() { return codigoBarras; }
    public void setCodigoBarras(String codigoBarras) { this.codigoBarras = codigoBarras; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public double getPrecioCompra() { return precioCompra; }
    public void setPrecioCompra(double precioCompra) { this.precioCompra = precioCompra; }

    public double getPrecioVenta() { return precioVenta; }
    public void setPrecioVenta(double precioVenta) { this.precioVenta = precioVenta; }

    public int getStock() { return stock; }
    public void setStock(int stock) { this.stock = stock; }

    public int getIdCategoria() { return idCategoria; }
    public void setIdCategoria(int idCategoria) { this.idCategoria = idCategoria; }

    public String getCategoria() { return categoria; }
    public void setCategoria(String categoria) { this.categoria = categoria; }

    /** Coincidencia de búsqueda por ID, código, nombre o categoría (case-insensitive). */
    public boolean coincide(String filtro) {
        if (filtro == null || filtro.isBlank()) {
            return true;
        }
        String f = filtro.toLowerCase(Locale.ROOT).trim();
        return String.valueOf(idProducto).contains(f)
                || (codigoBarras != null && codigoBarras.toLowerCase(Locale.ROOT).contains(f))
                || (nombre != null && nombre.toLowerCase(Locale.ROOT).contains(f))
                || (categoria != null && categoria.toLowerCase(Locale.ROOT).contains(f));
    }
}
