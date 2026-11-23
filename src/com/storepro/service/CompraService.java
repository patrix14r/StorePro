package com.storepro.service;

import com.storepro.dao.CompraDAO;
import com.storepro.dao.ProveedorDAO;
import com.storepro.dao.ProveedorProductoDAO;
import com.storepro.model.DetalleVenta;
import com.storepro.model.Producto;
import com.storepro.model.ProveedorProducto;
import com.storepro.model.Usuario;
import com.storepro.util.SesionUsuario;
import com.storepro.util.Validacion;

import java.util.List;

public class CompraService {

    private final CompraDAO compraDAO = new CompraDAO();
    private final ProveedorDAO proveedorDAO = new ProveedorDAO();
    private final ProveedorProductoDAO proveedorProductoDAO = new ProveedorProductoDAO();
    private final ProductoService productoService = new ProductoService();

    /**
     * Valida un ítem de compra: el producto DEBE existir en la BD, cantidad &gt; 0 y costo &gt; 0.
     *
     * @return el producto validado
     */
    public Producto validarItem(int idProducto, int cantidad, double costoUnitario) {
        SesionUsuario.requerirAdmin();
        if (cantidad <= 0) {
            throw new NegocioException("La cantidad debe ser mayor que 0.");
        }
        if (costoUnitario <= 0) {
            throw new NegocioException("El precio de costo debe ser mayor que S/ 0.00.");
        }
        return productoService.obtener(idProducto);
    }

    public double calcularTotal(List<DetalleVenta> carrito) {
        double total = 0;
        for (DetalleVenta d : carrito) {
            total += d.getSubtotal();
        }
        return Validacion.redondear(total);
    }

    /** @return ID de la compra registrada */
    public int registrarCompra(int idProveedor, List<DetalleVenta> carrito) {
        Usuario admin = SesionUsuario.requerirAdmin();
        if (carrito == null || carrito.isEmpty()) {
            throw new NegocioException("El carrito de compras está vacío.");
        }
        if (idProveedor <= 0 || !Datos.ejecutar("Error al validar el proveedor", () -> proveedorDAO.existe(idProveedor))) {
            throw new NegocioException("Seleccione un proveedor válido.");
        }
        for (DetalleVenta d : carrito) {
            if (d.getCantidad() <= 0 || d.getPrecioUnitario() <= 0) {
                throw new NegocioException("El carrito contiene cantidades o costos inválidos.");
            }
            productoService.obtener(d.getIdProducto());
        }
        double total = calcularTotal(carrito);
        return Datos.ejecutar("No se pudo registrar la compra",
                () -> compraDAO.registrarCompra(admin.getIdUsuario(), idProveedor, total, carrito));
    }

    /** Proveedores que venden el producto, ordenados por precio referencial. */
    public List<ProveedorProducto> proveedoresDeProducto(int idProducto) {
        return Datos.ejecutar("Error al consultar proveedores del producto",
                () -> proveedorProductoDAO.listarPorProducto(idProducto));
    }

    /** Productos que ofrece un proveedor. */
    public List<ProveedorProducto> productosDeProveedor(int idProveedor) {
        return Datos.ejecutar("Error al consultar productos del proveedor",
                () -> proveedorProductoDAO.listarPorProveedor(idProveedor));
    }
}
