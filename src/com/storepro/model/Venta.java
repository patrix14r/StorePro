package com.storepro.model;

public class Venta {
    private int idVenta;
    private int idUsuario;
    private String cajero;
    private String cliente;
    private String documentoCliente;
    private String fecha;
    private double total;
    private EstadoVenta estado = EstadoVenta.ACTIVA;
    private String anuladaEn;
    private String anuladaPor;
    private int productos;

    public Venta() {
    }

    public Venta(int idVenta, int idUsuario, String fecha, double total) {
        this.idVenta = idVenta;
        this.idUsuario = idUsuario;
        this.fecha = fecha;
        this.total = total;
    }

    public boolean esAnulada() {
        return estado == EstadoVenta.ANULADA;
    }

    public int getIdVenta() { return idVenta; }
    public void setIdVenta(int idVenta) { this.idVenta = idVenta; }

    public int getIdUsuario() { return idUsuario; }
    public void setIdUsuario(int idUsuario) { this.idUsuario = idUsuario; }

    public String getCajero() { return cajero; }
    public void setCajero(String cajero) { this.cajero = cajero; }

    public String getCliente() { return cliente; }
    public void setCliente(String cliente) { this.cliente = cliente; }

    public String getDocumentoCliente() { return documentoCliente; }
    public void setDocumentoCliente(String documentoCliente) { this.documentoCliente = documentoCliente; }

    public String getFecha() { return fecha; }
    public void setFecha(String fecha) { this.fecha = fecha; }

    public double getTotal() { return total; }
    public void setTotal(double total) { this.total = total; }

    public EstadoVenta getEstado() { return estado; }
    public void setEstado(EstadoVenta estado) { this.estado = estado == null ? EstadoVenta.ACTIVA : estado; }

    public String getAnuladaEn() { return anuladaEn; }
    public void setAnuladaEn(String anuladaEn) { this.anuladaEn = anuladaEn; }

    public String getAnuladaPor() { return anuladaPor; }
    public void setAnuladaPor(String anuladaPor) { this.anuladaPor = anuladaPor; }

    /** Número de unidades vendidas en la venta. */
    public int getProductos() { return productos; }
    public void setProductos(int productos) { this.productos = productos; }
}
