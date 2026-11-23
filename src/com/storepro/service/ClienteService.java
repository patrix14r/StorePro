package com.storepro.service;

import com.storepro.dao.ClienteDAO;
import com.storepro.model.Cliente;
import com.storepro.util.Validacion;

import java.util.Optional;

public class ClienteService {

    /** Cliente genérico sembrado en la BD (id_cliente = 1). */
    public static final int ID_PUBLICO_GENERAL = 1;
    public static final String NOMBRE_PUBLICO_GENERAL = "Público General";

    private final ClienteDAO dao = new ClienteDAO();

    public Optional<Cliente> buscarPorDni(String dni) {
        if (!Validacion.esDni(dni)) {
            throw new NegocioException("El DNI debe tener exactamente 8 dígitos.");
        }
        return Datos.ejecutar("Error al buscar el cliente", () -> dao.buscarPorDNI(dni));
    }

    public Cliente registrar(String dni, String nombre, String telefono) {
        if (!Validacion.esDni(dni)) {
            throw new NegocioException("El DNI debe tener exactamente 8 dígitos.");
        }
        if (Validacion.vacio(nombre)) {
            throw new NegocioException("El nombre del cliente es obligatorio.");
        }
        if (nombre.trim().length() > 100) {
            throw new NegocioException("El nombre no puede superar 100 caracteres.");
        }
        String tel = telefono == null ? "" : telefono.trim();
        if (!Validacion.esTelefonoOpcional(tel)) {
            throw new NegocioException("El teléfono debe tener exactamente 9 dígitos.");
        }
        int id = Datos.ejecutar("No se pudo registrar el cliente",
                () -> dao.registrarCliente(dni, nombre.trim(), tel));
        return new Cliente(id, nombre.trim(), dni, tel);
    }
}
