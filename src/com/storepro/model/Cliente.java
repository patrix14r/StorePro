package com.storepro.model;

public class Cliente extends Persona {
    private String telefono;
    private String direccion;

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



}