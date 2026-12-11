package com.storepro.service;

import com.storepro.dao.ProveedorDAO;
import com.storepro.dao.ProveedorProductoDAO;
import com.storepro.model.Producto;
import com.storepro.model.Proveedor;
import com.storepro.model.ProveedorProducto;
import com.storepro.util.SesionUsuario;
import com.storepro.util.Validacion;

import java.util.List;

/**
 * Proveedores y su catálogo (tabla N:M {@code proveedor_producto} con precio referencial).
 * Todas las escrituras requieren rol Administrador.
 */
public class ProveedorService {

    public static final int MAX_RAZON_SOCIAL = 100;

    private final ProveedorDAO dao = new ProveedorDAO();
    private final ProveedorProductoDAO catalogoDAO = new ProveedorProductoDAO();
    private final ProductoService productoService = new ProductoService();

    /** Proveedores (solo Administrador: Compras y Proveedores son vistas de administración). */
    public List<Proveedor> listar() {
        SesionUsuario.requerirAdmin();
        return Datos.ejecutar("Error al listar proveedores", dao::listarProveedores);
    }

    public Proveedor registrar(String ruc, String razonSocial, String telefono) {
        SesionUsuario.requerirAdmin();
        Proveedor p = validar(0, ruc, razonSocial, telefono);
        p.setIdProveedor(Datos.ejecutar("No se pudo registrar el proveedor", () -> dao.registrarProveedor(p)));
        return p;
    }

    public Proveedor actualizar(int idProveedor, String ruc, String razonSocial, String telefono) {
        SesionUsuario.requerirAdmin();
        validarExiste(idProveedor);
        Proveedor p = validar(idProveedor, ruc, razonSocial, telefono);
        boolean ok = Datos.ejecutar("No se pudo actualizar el proveedor", () -> dao.actualizarProveedor(p));
        if (!ok) {
            throw new NegocioException("El proveedor ya no existe. Actualice la lista.");
        }
        return p;
    }

    /**
     * Elimina un proveedor y su catálogo. Se bloquea si tiene compras registradas,
     * para no perder el historial.
     */
    public void eliminar(int idProveedor) {
        SesionUsuario.requerirAdmin();
        int compras = Datos.ejecutar("Error al validar el proveedor", () -> dao.contarCompras(idProveedor));
        if (compras > 0) {
            throw new NegocioException("No se puede eliminar: el proveedor tiene " + compras
                    + (compras == 1 ? " compra registrada" : " compras registradas")
                    + " y se perdería el historial.");
        }
        boolean ok = Datos.ejecutar("No se pudo eliminar el proveedor", () -> dao.eliminarProveedor(idProveedor));
        if (!ok) {
            throw new NegocioException("El proveedor ya no existe. Actualice la lista.");
        }
    }

    // ─── Catálogo proveedor ↔ producto ──────────────────────────

    /** Productos que ofrece un proveedor, por nombre. */
    public List<ProveedorProducto> productosDeProveedor(int idProveedor) {
        SesionUsuario.requerirAdmin();
        return Datos.ejecutar("Error al consultar el catálogo del proveedor",
                () -> catalogoDAO.listarPorProveedor(idProveedor));
    }

    /** Proveedores que venden un producto, del precio referencial más bajo al más alto. */
    public List<ProveedorProducto> proveedoresDeProducto(int idProducto) {
        SesionUsuario.requerirAdmin();
        return Datos.ejecutar("Error al consultar los proveedores del producto",
                () -> catalogoDAO.listarPorProducto(idProducto));
    }

    /** Agrega el producto al catálogo del proveedor o actualiza su precio referencial (&gt; 0). */
    public void asignarProducto(int idProveedor, int idProducto, double precioReferencial) {
        SesionUsuario.requerirAdmin();
        if (!Validacion.esPrecioValido(precioReferencial)) {
            throw new NegocioException("El precio referencial debe ser mayor que S/ 0.00 y no superar S/ 9,999,999.99.");
        }
        validarExiste(idProveedor);
        Producto producto = productoService.obtener(idProducto);
        double precio = Validacion.redondear(precioReferencial);
        Datos.ejecutarVoid("No se pudo guardar «" + producto.getNombre() + "» en el catálogo",
                () -> catalogoDAO.guardar(idProveedor, idProducto, precio));
    }

    /** Quita el producto del catálogo del proveedor (las compras ya registradas no cambian). */
    public void quitarProducto(int idProveedor, int idProducto) {
        SesionUsuario.requerirAdmin();
        boolean ok = Datos.ejecutar("No se pudo quitar el producto del catálogo",
                () -> catalogoDAO.eliminar(idProveedor, idProducto));
        if (!ok) {
            throw new NegocioException("El producto ya no estaba en el catálogo del proveedor.");
        }
    }

    private void validarExiste(int idProveedor) {
        if (idProveedor <= 0 || !Datos.ejecutar("Error al validar el proveedor", () -> dao.existe(idProveedor))) {
            throw new NegocioException("Seleccione un proveedor válido.");
        }
    }

    private Proveedor validar(int id, String ruc, String razonSocial, String telefono) {
        String r = ruc == null ? "" : ruc.trim();
        String razon = Validacion.normalizarEspacios(razonSocial);
        String tel = telefono == null ? "" : telefono.trim();
        if (!Validacion.esRuc(r)) {
            throw new NegocioException("El RUC debe tener exactamente 11 dígitos.");
        }
        if (razon.isEmpty()) {
            throw new NegocioException("La razón social es obligatoria.");
        }
        if (razon.length() > MAX_RAZON_SOCIAL) {
            throw new NegocioException("La razón social no puede superar " + MAX_RAZON_SOCIAL + " caracteres.");
        }
        if (!Validacion.esTelefonoOpcional(tel)) {
            throw new NegocioException("El teléfono debe tener exactamente 9 dígitos (o dejarse vacío).");
        }
        if (Datos.ejecutar("Error al validar el RUC", () -> dao.existeRuc(r, id))) {
            throw new NegocioException("Ya existe otro proveedor registrado con el RUC " + r + ".");
        }
        return new Proveedor(id, r, razon, tel.isEmpty() ? null : tel);
    }
}
