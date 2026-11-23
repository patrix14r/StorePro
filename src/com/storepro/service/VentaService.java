package com.storepro.service;

import com.storepro.dao.StockInsuficienteException;
import com.storepro.dao.VentaDAO;
import com.storepro.model.DetalleVenta;
import com.storepro.model.Producto;
import com.storepro.model.Usuario;
import com.storepro.model.Venta;
import com.storepro.util.SesionUsuario;
import com.storepro.util.Validacion;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class VentaService {

    private final VentaDAO dao = new VentaDAO();
    private final ProductoService productoService = new ProductoService();

    /**
     * Valida que se puedan agregar {@code cantidad} unidades de un producto al carrito,
     * considerando lo que ya hay en él. Consulta el stock actual en la BD.
     *
     * @return el producto actualizado desde la BD
     */
    public Producto validarAgregar(int idProducto, int cantidad, List<DetalleVenta> carrito) {
        if (cantidad <= 0) {
            throw new NegocioException("La cantidad debe ser mayor que 0.");
        }
        Producto p = productoService.obtener(idProducto);
        if (p.getPrecioVenta() <= 0) {
            throw new NegocioException("El producto «" + p.getNombre() + "» no tiene un precio de venta válido.");
        }
        int enCarrito = cantidadEnCarrito(carrito, idProducto);
        if (enCarrito + cantidad > p.getStock()) {
            throw new NegocioException("Stock insuficiente para «" + p.getNombre() + "».\n"
                    + "Disponible: " + p.getStock() + " · En carrito: " + enCarrito
                    + " · Solicitado: " + cantidad);
        }
        return p;
    }

    public double calcularTotal(List<DetalleVenta> carrito) {
        double total = 0;
        for (DetalleVenta d : carrito) {
            total += d.getSubtotal();
        }
        return Validacion.redondear(total);
    }

    /**
     * Registra la venta. Revalida todas las reglas antes de tocar la BD; el DAO
     * vuelve a verificar el stock de forma atómica dentro de la transacción.
     *
     * @return ID de la venta generada
     */
    public int registrarVenta(List<DetalleVenta> carrito, int idCliente) {
        Usuario cajero = SesionUsuario.requerir();
        if (carrito == null || carrito.isEmpty()) {
            throw new NegocioException("Agregue productos al carrito antes de cobrar.");
        }
        Map<Integer, Integer> porProducto = new LinkedHashMap<>();
        for (DetalleVenta d : carrito) {
            if (d.getCantidad() <= 0 || d.getPrecioUnitario() <= 0) {
                throw new NegocioException("El carrito contiene cantidades o precios inválidos.");
            }
            porProducto.merge(d.getIdProducto(), d.getCantidad(), Integer::sum);
        }
        for (Map.Entry<Integer, Integer> e : porProducto.entrySet()) {
            Producto p = productoService.obtener(e.getKey());
            if (e.getValue() > p.getStock()) {
                throw new NegocioException("Stock insuficiente para «" + p.getNombre() + "». Disponible: "
                        + p.getStock() + ", en carrito: " + e.getValue() + ".");
            }
        }
        double total = calcularTotal(carrito);
        if (total <= 0) {
            throw new NegocioException("El total de la venta debe ser mayor que 0.");
        }
        int cliente = idCliente > 0 ? idCliente : ClienteService.ID_PUBLICO_GENERAL;
        try {
            return dao.registrarVenta(cajero.getIdUsuario(), cliente, total, carrito);
        } catch (StockInsuficienteException e) {
            throw new NegocioException("La venta se canceló sin cambios: " + e.getMessage()
                    + ". Otro usuario pudo haber vendido ese stock. Actualice el carrito.", e);
        } catch (SQLException e) {
            throw Datos.traducir("No se pudo registrar la venta", e);
        }
    }

    public List<Venta> listarVentas() {
        return Datos.ejecutar("Error al listar el historial de ventas", dao::listarVentas);
    }

    /** Anula una venta y devuelve el stock (solo Administrador). */
    public void anularVenta(int idVenta) {
        SesionUsuario.requerirAdmin();
        boolean ok = Datos.ejecutar("No se pudo anular la venta", () -> dao.anularVenta(idVenta));
        if (!ok) {
            throw new NegocioException("La venta N° " + idVenta + " no existe o ya fue anulada.");
        }
    }

    private int cantidadEnCarrito(List<DetalleVenta> carrito, int idProducto) {
        int total = 0;
        if (carrito != null) {
            for (DetalleVenta d : carrito) {
                if (d.getIdProducto() == idProducto) {
                    total += d.getCantidad();
                }
            }
        }
        return total;
    }
}
