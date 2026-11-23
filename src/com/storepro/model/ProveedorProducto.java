package com.storepro.model;

/** Relación N:M proveedor ↔ producto con el precio referencial de compra. */
public class ProveedorProducto {
    private int idProveedor;
    private String razonSocial;
    private int idProducto;
    private String nombreProducto;
    private double precioReferencial;

    public ProveedorProducto() {
    }

    public ProveedorProducto(int idProveedor, String razonSocial, int idProducto,
                             String nombreProducto, double precioReferencial) {
        this.idProveedor = idProveedor;
        this.razonSocial = razonSocial;
        this.idProducto = idProducto;
        this.nombreProducto = nombreProducto;
        this.precioReferencial = precioReferencial;
    }

    public int getIdProveedor() { return idProveedor; }
    public void setIdProveedor(int idProveedor) { this.idProveedor = idProveedor; }

    public String getRazonSocial() { return razonSocial; }
    public void setRazonSocial(String razonSocial) { this.razonSocial = razonSocial; }

    public int getIdProducto() { return idProducto; }
    public void setIdProducto(int idProducto) { this.idProducto = idProducto; }

    public String getNombreProducto() { return nombreProducto; }
    public void setNombreProducto(String nombreProducto) { this.nombreProducto = nombreProducto; }

    public double getPrecioReferencial() { return precioReferencial; }
    public void setPrecioReferencial(double precioReferencial) { this.precioReferencial = precioReferencial; }
}
