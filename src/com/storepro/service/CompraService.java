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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
        if (cantidad > Validacion.MAX_CANTIDAD) {
            throw new NegocioException("La cantidad no puede superar " + Validacion.MAX_CANTIDAD + " unidades.");
        }
        if (!Validacion.esPrecioValido(costoUnitario)) {
            throw new NegocioException("El precio de costo debe ser mayor que S/ 0.00 y no superar S/ 9,999,999.99.");
        }
        if (cantidad * costoUnitario > Validacion.MAX_IMPORTE) {
            throw new NegocioException("El importe de la línea supera el máximo permitido (S/ 99,999,999.99).");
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
        Map<Integer, Integer> porProducto = new LinkedHashMap<>();
        for (DetalleVenta d : carrito) {
            if (d.getCantidad() <= 0 || d.getCantidad() > Validacion.MAX_CANTIDAD
                    || !Validacion.esPrecioValido(d.getPrecioUnitario())) {
                throw new NegocioException("El carrito contiene cantidades o costos inválidos.");
            }
            porProducto.merge(d.getIdProducto(), d.getCantidad(), Integer::sum);
        }
        for (Map.Entry<Integer, Integer> e : porProducto.entrySet()) {
            Producto p = productoService.obtener(e.getKey());
            if ((long) p.getStock() + e.getValue() > Validacion.MAX_CANTIDAD) {
                throw new NegocioException("El stock de «" + p.getNombre() + "» superaría "
                        + Validacion.MAX_CANTIDAD + " unidades. Revise la cantidad.");
            }
        }
        double total = calcularTotal(carrito);
        if (total <= 0 || total > Validacion.MAX_IMPORTE) {
            throw new NegocioException("El total de la compra debe estar entre S/ 0.01 y S/ 99,999,999.99.");
        }
        return Datos.ejecutar("No se pudo registrar la compra",
                () -> compraDAO.registrarCompra(admin.getIdUsuario(), idProveedor, total, carrito));
    }

    /** Proveedores que venden el producto, ordenados por precio referencial (solo Administrador). */
    public List<ProveedorProducto> proveedoresDeProducto(int idProducto) {
        SesionUsuario.requerirAdmin();
        return Datos.ejecutar("Error al consultar proveedores del producto",
                () -> proveedorProductoDAO.listarPorProducto(idProducto));
    }

    /** Productos que ofrece un proveedor (solo Administrador). */
    public List<ProveedorProducto> productosDeProveedor(int idProveedor) {
        SesionUsuario.requerirAdmin();
        return Datos.ejecutar("Error al consultar productos del proveedor",
                () -> proveedorProductoDAO.listarPorProveedor(idProveedor));
    }
}
