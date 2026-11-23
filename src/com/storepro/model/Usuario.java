package com.storepro.model;

public class Usuario {

    public static final String ROL_ADMIN = "Administrador";
    public static final String ROL_CAJERO = "Cajero";
    /** ID del Administrador principal: nunca puede eliminarse ni degradarse. */
    public static final int ID_ADMIN_PRINCIPAL = 1;

    private int idUsuario;
    private String username;
    private String password;
    private String nombre;
    private String rol;

    public Usuario() {
    }

    public Usuario(int idUsuario, String username, String password, String nombre, String rol) {
        this.idUsuario = idUsuario;
        this.username = username;
        this.password = password;
        this.nombre = nombre;
        this.rol = rol;
    }

    /** Acepta "Administrador" y el valor heredado "Admin". */
    public boolean esAdmin() {
        return rol != null && (ROL_ADMIN.equalsIgnoreCase(rol) || "Admin".equalsIgnoreCase(rol));
    }

    public boolean esAdminPrincipal() {
        return idUsuario == ID_ADMIN_PRINCIPAL;
    }

    public int getIdUsuario() { return idUsuario; }
    public void setIdUsuario(int idUsuario) { this.idUsuario = idUsuario; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getRol() { return rol; }
    public void setRol(String rol) { this.rol = rol; }
}
