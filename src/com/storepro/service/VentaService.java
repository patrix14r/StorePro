package com.storepro.service;

import com.storepro.dao.StockInsuficienteException;
import com.storepro.dao.VentaDAO;
import com.storepro.model.Comprobante;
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
import java.util.Locale;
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
        SesionUsuario.requerir();
        if (cantidad <= 0) {
            throw new NegocioException("La cantidad debe ser mayor que 0.");
        }
        if (cantidad > Validacion.MAX_CANTIDAD) {
            throw new NegocioException("La cantidad no puede superar " + Validacion.MAX_CANTIDAD + " unidades.");
        }
        Producto p = productoService.obtener(idProducto);
        // Cero no es un precio: tampoco un valor que redondee a S/ 0.00, NaN o infinito.
        if (!Validacion.esPrecioValido(p.getPrecioVenta())) {
            throw new NegocioException("El producto «" + p.getNombre() + "» no tiene un precio de venta válido.");
        }
        int enCarrito = cantidadEnCarrito(carrito, idProducto);
        if (enCarrito + cantidad > p.getStock()) {
            throw new NegocioException("Stock insuficiente para «" + p.getNombre() + "».\n"
                    + "Disponible: " + p.getStock() + " · En carrito: " + enCarrito
                    + " · Solicitado: " + cantidad);
        }
        if ((enCarrito + cantidad) * p.getPrecioVenta() > Validacion.MAX_IMPORTE) {
            throw new NegocioException("El importe de «" + p.getNombre() + "» supera el máximo permitido "
                    + "por venta (" + soles(Validacion.MAX_IMPORTE) + ").");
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

    /** Tope del efectivo recibido: evita vueltos absurdos por un error de tipeo. */
    public static final double MAX_EFECTIVO = 100_000;

    /**
     * Vuelto a entregar. El efectivo recibido debe cubrir el total; si no se indica
     * ({@code null}), se asume el monto exacto y el vuelto es 0.
     *
     * @return vuelto redondeado a céntimos
     */
    public static double calcularVuelto(double total, Double efectivoRecibido) {
        if (!Double.isFinite(total) || total <= 0) {
            throw new NegocioException("El total de la venta debe ser mayor que 0.");
        }
        if (efectivoRecibido == null) {
            return 0;
        }
        if (!Double.isFinite(efectivoRecibido)) {
            throw new NegocioException("Escriba el efectivo recibido como un monto, por ejemplo 50 o 20.50.");
        }
        double recibido = Validacion.redondear(efectivoRecibido);
        if (recibido <= 0) {
            throw new NegocioException("El efectivo recibido debe ser mayor que 0.");
        }
        if (recibido > MAX_EFECTIVO) {
            throw new NegocioException("Revise el efectivo recibido: no puede superar "
                    + soles(MAX_EFECTIVO) + ".");
        }
        double totalRedondeado = Validacion.redondear(total);
        if (recibido < totalRedondeado) {
            throw new NegocioException("El efectivo recibido (" + soles(recibido)
                    + ") no alcanza para el total (" + soles(totalRedondeado) + "). Faltan "
                    + soles(Validacion.redondear(totalRedondeado - recibido)) + ".");
        }
        return Validacion.redondear(recibido - totalRedondeado);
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
            if (d.getCantidad() <= 0 || d.getCantidad() > Validacion.MAX_CANTIDAD
                    || !Validacion.esPrecioValido(d.getPrecioUnitario())) {
                throw new NegocioException("El carrito contiene cantidades o precios inválidos.");
            }
            porProducto.merge(d.getIdProducto(), d.getCantidad(), Integer::sum);
        }
        Map<Integer, Producto> actuales = new LinkedHashMap<>();
        for (Map.Entry<Integer, Integer> e : porProducto.entrySet()) {
            Producto p = productoService.obtener(e.getKey());
            actuales.put(p.getIdProducto(), p);
            if (e.getValue() > p.getStock()) {
                throw new NegocioException("Stock insuficiente para «" + p.getNombre() + "». Disponible: "
                        + p.getStock() + ", en carrito: " + e.getValue() + ".");
            }
        }
        // Nunca se cobra un precio distinto al del catálogo: si el administrador lo cambió
        // mientras la venta estaba abierta, se avisa antes de registrar nada.
        for (DetalleVenta d : carrito) {
            Producto p = actuales.get(d.getIdProducto());
            if (Validacion.redondear(d.getPrecioUnitario()) != Validacion.redondear(p.getPrecioVenta())) {
                throw new PrecioCambiadoException(p, d.getPrecioUnitario());
            }
        }
        double total = calcularTotal(carrito);
        if (total <= 0) {
            throw new NegocioException("El total de la venta debe ser mayor que 0.");
        }
        if (total > Validacion.MAX_IMPORTE) {
            throw new NegocioException("El total supera el máximo permitido por venta ("
                    + soles(Validacion.MAX_IMPORTE) + "). Divida la venta en dos.");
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

    /**
     * El precio de un producto del carrito cambió en el catálogo. La venta no se registra;
     * la Caja actualiza los precios del carrito y pide volver a cobrar.
     */
    public static final class PrecioCambiadoException extends NegocioException {

        private static final long serialVersionUID = 1L;

        PrecioCambiadoException(Producto p, double precioCarrito) {
            super("El precio de «" + p.getNombre() + "» cambió de " + soles(precioCarrito) + " a "
                    + soles(p.getPrecioVenta()) + ". La venta no se registró: revise el total y vuelva a cobrar.");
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

    /** Tope de filas al exportar el historial a CSV (el rango ya está limitado a un año). */
    public static final int LIMITE_EXPORTACION = 50_000;

    /**
     * Ventas del filtro actual para exportarlas a CSV (solo Administrador). Usa los mismos
     * filtros y validaciones que {@link #buscarVentas} pero sin el tope de la pantalla.
     */
    public List<Venta> exportarVentas(FiltroVentas filtro) {
        SesionUsuario.requerirAdmin();
        FiltroVentas f = validarFiltro(filtro, LocalDate.now());
        return Datos.ejecutar("Error al exportar el historial de ventas", () -> dao.buscarVentas(
                f.rango().inicio(), f.rango().fin(), f.texto(), f.estado(), LIMITE_EXPORTACION));
    }

    /**
     * Datos para imprimir o guardar la boleta de una venta. El Administrador puede
     * reimprimir cualquier venta; el Cajero, solo las que él mismo registró (por ejemplo,
     * la que acaba de cobrar). Las ventas anuladas se pueden reimprimir y la boleta lo indica.
     */
    public Comprobante comprobante(int idVenta) {
        Usuario usuario = SesionUsuario.requerir();
        Venta venta = Datos.ejecutar("No se pudo preparar la boleta", () -> dao.buscarPorId(idVenta))
                .orElseThrow(() -> new NegocioException("La venta N° " + idVenta + " no existe."));
        validarAccesoComprobante(usuario, venta);
        List<DetalleVenta> items = Datos.ejecutar("No se pudo preparar la boleta",
                () -> dao.listarDetalle(idVenta));
        return new Comprobante(venta, items, null, null);
    }

    /** Regla de acceso a la boleta, separada para poder probarla sin base de datos. */
    static void validarAccesoComprobante(Usuario usuario, Venta venta) {
        if (!usuario.esAdmin() && venta.getIdUsuario() != usuario.getIdUsuario()) {
            throw new NegocioException("Solo puede imprimir la boleta de las ventas que usted registró. "
                    + "Pida al administrador que la reimprima desde Reportes.");
        }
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

    /** Monto en el formato de la app ({@code S/ 1,234.50}) sin depender de clases de JavaFX. */
    private static String soles(double monto) {
        return String.format(Locale.US, "S/ %,.2f", monto);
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
