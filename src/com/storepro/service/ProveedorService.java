package com.storepro.service;

import com.storepro.dao.ProveedorDAO;
import com.storepro.model.Proveedor;
import com.storepro.util.SesionUsuario;
import com.storepro.util.Validacion;

import java.util.List;

public class ProveedorService {

    private final ProveedorDAO dao = new ProveedorDAO();

    public List<Proveedor> listar() {
        return Datos.ejecutar("Error al listar proveedores", dao::listarProveedores);
    }

    public Proveedor registrar(String ruc, String razonSocial, String telefono) {
        SesionUsuario.requerirAdmin();
        String r = ruc == null ? "" : ruc.trim();
        if (!Validacion.esRuc(r)) {
            throw new NegocioException("El RUC debe tener exactamente 11 dígitos.");
        }
        if (Validacion.vacio(razonSocial)) {
            throw new NegocioException("La razón social es obligatoria.");
        }
        if (razonSocial.trim().length() > 100) {
            throw new NegocioException("La razón social no puede superar 100 caracteres.");
        }
        String tel = telefono == null ? "" : telefono.trim();
        if (!Validacion.esTelefonoOpcional(tel)) {
            throw new NegocioException("El teléfono debe tener exactamente 9 dígitos.");
        }
        if (Datos.ejecutar("Error al validar el RUC", () -> dao.existeRuc(r))) {
            throw new NegocioException("Ya existe un proveedor registrado con el RUC " + r + ".");
        }
        Proveedor p = new Proveedor(0, r, razonSocial.trim(), tel);
        Datos.ejecutarVoid("No se pudo registrar el proveedor", () -> dao.registrarProveedor(p));
        return p;
    }
}
