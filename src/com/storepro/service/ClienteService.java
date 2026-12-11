package com.storepro.service;

import com.storepro.dao.ClienteDAO;
import com.storepro.model.Cliente;
import com.storepro.util.SesionUsuario;
import com.storepro.util.Validacion;

import java.util.List;
import java.util.Optional;

/**
 * Clientes. El documento es un DNI (8 dígitos) o un RUC (11). El cliente
 * "Público General" ({@link Cliente#ID_PUBLICO_GENERAL}) nunca se modifica ni se elimina:
 * lo protegen este servicio, la UI y triggers en MySQL.
 */
public class ClienteService {

    /** Cliente genérico sembrado en la BD (id_cliente = 1). */
    public static final int ID_PUBLICO_GENERAL = Cliente.ID_PUBLICO_GENERAL;
    public static final String NOMBRE_PUBLICO_GENERAL = "Público General";
    public static final int MAX_NOMBRE = 100;

    private final ClienteDAO dao = new ClienteDAO();

    /** Listado completo para la vista de Clientes (solo Administrador). */
    public List<Cliente> listar() {
        SesionUsuario.requerirAdmin();
        return Datos.ejecutar("Error al listar clientes", dao::listar);
    }

    /** Búsqueda por DNI desde Caja (cualquier rol). */
    public Optional<Cliente> buscarPorDni(String dni) {
        SesionUsuario.requerir();
        if (!Validacion.esDni(dni)) {
            throw new NegocioException("El DNI debe tener exactamente 8 dígitos.");
        }
        return Datos.ejecutar("Error al buscar el cliente", () -> dao.buscarPorDocumento(dni));
    }

    /**
     * Registra un cliente. Lo usan Caja (cualquier rol, con DNI) y la vista de Clientes
     * (Administrador, con DNI o RUC).
     */
    public Cliente registrar(String documento, String nombre, String telefono) {
        SesionUsuario.requerir();
        Cliente c = validar(0, documento, nombre, telefono);
        int id = Datos.ejecutar("No se pudo registrar el cliente",
                () -> dao.registrarCliente(c.getNumDocumento(), c.getNombre(), c.getTelefono()));
        c.setId(id);
        return c;
    }

    public Cliente actualizar(int idCliente, String documento, String nombre, String telefono) {
        SesionUsuario.requerirAdmin();
        validarNoProtegido(idCliente, "modificarse");
        Cliente c = validar(idCliente, documento, nombre, telefono);
        boolean ok = Datos.ejecutar("No se pudo actualizar el cliente", () -> dao.actualizarCliente(c));
        if (!ok) {
            throw new NegocioException("El cliente ya no existe. Actualice la lista.");
        }
        return c;
    }

    /** Elimina un cliente sin ventas. Público General está siempre bloqueado. */
    public void eliminar(int idCliente) {
        SesionUsuario.requerirAdmin();
        validarNoProtegido(idCliente, "eliminarse");
        int ventas = Datos.ejecutar("Error al validar el cliente", () -> dao.contarVentas(idCliente));
        if (ventas > 0) {
            throw new NegocioException("No se puede eliminar: el cliente tiene " + ventas
                    + (ventas == 1 ? " venta registrada" : " ventas registradas")
                    + " y se perdería el historial.");
        }
        boolean ok = Datos.ejecutar("No se pudo eliminar el cliente", () -> dao.eliminarCliente(idCliente));
        if (!ok) {
            throw new NegocioException("El cliente ya no existe. Actualice la lista.");
        }
    }

    /** Regla de protección (usada también por la UI para deshabilitar controles). */
    public static boolean esEditable(int idCliente) {
        return idCliente != ID_PUBLICO_GENERAL;
    }

    private void validarNoProtegido(int idCliente, String accion) {
        if (!esEditable(idCliente)) {
            throw new NegocioException("Operación bloqueada: el cliente «" + NOMBRE_PUBLICO_GENERAL
                    + "» está protegido y no puede " + accion + ".");
        }
    }

    private Cliente validar(int id, String documento, String nombre, String telefono) {
        String doc = documento == null ? "" : documento.trim();
        String n = Validacion.normalizarEspacios(nombre);
        String tel = telefono == null ? "" : telefono.trim();
        if (!Validacion.esDocumentoCliente(doc)) {
            throw new NegocioException("El documento debe ser un DNI de 8 dígitos o un RUC de 11 dígitos.");
        }
        if (n.isEmpty()) {
            throw new NegocioException("El nombre del cliente es obligatorio.");
        }
        if (n.length() > MAX_NOMBRE) {
            throw new NegocioException("El nombre no puede superar " + MAX_NOMBRE + " caracteres.");
        }
        if (!Validacion.esTelefonoOpcional(tel)) {
            throw new NegocioException("El teléfono debe tener exactamente 9 dígitos (o dejarse vacío).");
        }
        if (Datos.ejecutar("Error al validar el documento", () -> dao.existeDocumento(doc, id))) {
            throw new NegocioException("Ya existe otro cliente con el " + (doc.length() == 11 ? "RUC " : "DNI ")
                    + doc + ".");
        }
        return new Cliente(id, n, doc, tel.isEmpty() ? null : tel);
    }
}
