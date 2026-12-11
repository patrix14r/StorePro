package com.storepro.service;

import com.storepro.dao.StockInsuficienteException;
import com.storepro.dao.VentaDAO;
import com.storepro.model.DetalleVenta;
import com.storepro.model.FiltroVentas;
import com.storepro.model.Producto;
import com.storepro.model.RangoFechas;
import com.storepro.model.Usuario;
import com.storepro.model.Venta;
import com.storepro.util.SesionUsuario;
import com.storepro.util.Validacion;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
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

    /** Tope de filas del historial; con más resultados se pide acotar los filtros. */
    public static final int LIMITE_HISTORIAL = 500;
    /** Rango máximo de una búsqueda del historial (en días). */
    public static final int MAX_DIAS_HISTORIAL = 366;

    /**
     * Historial con filtros combinables (solo Administrador): rango de fechas, cliente o
     * documento (también N° de venta) y estado. Devuelve como máximo {@link #LIMITE_HISTORIAL} filas.
     */
    public List<Venta> buscarVentas(FiltroVentas filtro) {
        SesionUsuario.requerirAdmin();
        FiltroVentas f = validarFiltro(filtro, LocalDate.now());
        return Datos.ejecutar("Error al consultar el historial de ventas", () -> dao.buscarVentas(
                f.rango().inicio(), f.rango().fin(), f.texto(), f.estado(), LIMITE_HISTORIAL));
    }

    /** Últimas ventas registradas (Panel principal, solo Administrador). */
    public List<Venta> ultimasVentas(int cantidad) {
        SesionUsuario.requerirAdmin();
        int limite = Math.clamp(cantidad, 1, 50);
        return Datos.ejecutar("Error al listar las últimas ventas", () -> dao.ultimasVentas(limite));
    }

    /** Productos de una venta: cantidad, precio unitario y subtotal (solo Administrador). */
    public List<DetalleVenta> detalleVenta(int idVenta) {
        SesionUsuario.requerirAdmin();
        return Datos.ejecutar("Error al cargar el detalle de la venta", () -> dao.listarDetalle(idVenta));
    }

    /**
     * Anula una venta activa y devuelve su stock en una sola transacción (solo Administrador).
     * La venta queda en el historial como "Anulada", con la fecha y el usuario que la anuló.
     */
    public void anularVenta(int idVenta) {
        Usuario admin = SesionUsuario.requerirAdmin();
        Venta venta = Datos.ejecutar("No se pudo anular la venta", () -> dao.buscarPorId(idVenta))
                .orElseThrow(() -> new NegocioException("La venta N° " + idVenta + " no existe."));
        if (venta.esAnulada()) {
            throw new NegocioException("La venta N° " + idVenta + " ya fue anulada"
                    + (venta.getAnuladaEn() == null ? "." : " el " + venta.getAnuladaEn() + "."));
        }
        boolean ok = Datos.ejecutar("No se pudo anular la venta",
                () -> dao.anularVenta(idVenta, admin.getIdUsuario()));
        if (!ok) {
            // Otro administrador la anuló entre la verificación y la transacción.
            throw new NegocioException("La venta N° " + idVenta + " ya fue anulada por otro usuario.");
        }
    }

    /**
     * Normaliza y valida los filtros del historial: rango completo, sin fechas futuras ni
     * invertidas y de hasta {@link #MAX_DIAS_HISTORIAL} días; texto con espacios normalizados.
     */
    public static FiltroVentas validarFiltro(FiltroVentas filtro, LocalDate hoy) {
        if (filtro == null || filtro.rango() == null) {
            throw new NegocioException("Indique el rango de fechas (Desde y Hasta).");
        }
        RangoFechas r = filtro.rango();
        if (r.desde().isAfter(hoy)) {
            throw new NegocioException("La fecha «Desde» no puede ser posterior a hoy.");
        }
        if (ChronoUnit.DAYS.between(r.desde(), r.hasta()) >= MAX_DIAS_HISTORIAL) {
            throw new NegocioException("El rango de fechas no puede superar un año. Acote las fechas.");
        }
        String texto = Validacion.normalizarEspacios(filtro.texto());
        if (texto.length() > 100) {
            throw new NegocioException("El texto de búsqueda es demasiado largo.");
        }
        return new FiltroVentas(r, texto, filtro.estado());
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
