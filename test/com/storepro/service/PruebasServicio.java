package com.storepro.service;

import com.storepro.model.FiltroVentas;
import com.storepro.model.PeriodoGrafico;
import com.storepro.model.RangoFechas;
import com.storepro.model.Usuario;
import com.storepro.model.Venta;
import com.storepro.util.SesionUsuario;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static com.storepro.Prueba.check;
import static com.storepro.Prueba.lanza;
import static com.storepro.Prueba.seccion;

public final class PruebasServicio {

    public static void ejecutar() {
        intentos();
        errores();
        vuelto();
        reglas();
        roles();
    }

    static void intentos() {
        seccion("Bloqueo de intentos (ControlIntentos)");
        AtomicLong ahora = new AtomicLong(1_000_000);
        ControlIntentos c = new ControlIntentos(3, 30_000, 5 * 60_000, ahora::get);
        check("Fallo 1 no bloquea", c.registrarFallo() == 0);
        check("Fallo 2 no bloquea", c.registrarFallo() == 0 && c.intentosRestantes() == 1);
        check("Fallo 3 bloquea 30 s", c.registrarFallo() == 30);
        lanza("Mientras dura el bloqueo, verificar() lanza", "Espere 30 s", () -> c.verificar("reintentar"));
        ahora.addAndGet(29_000);
        lanza("A los 29 s sigue bloqueado (queda 1 s)", "Espere 1 s", () -> c.verificar("reintentar"));
        ahora.addAndGet(1_000);
        c.verificar("reintentar");
        check("A los 30 s se puede reintentar", c.segundosRestantes() == 0);
        c.registrarFallo(); c.registrarFallo();
        check("El segundo bloqueo seguido dura el doble (60 s)", c.registrarFallo() == 60);
        ahora.addAndGet(60_000);
        for (int i = 0; i < 30; i++) { c.registrarFallo(); c.registrarFallo(); c.registrarFallo(); ahora.addAndGet(10 * 60_000); }
        c.registrarFallo(); c.registrarFallo();
        check("El bloqueo tiene tope (5 min)", c.registrarFallo() == 300);
        c.registrarExito();
        check("Un acceso correcto reinicia todo", c.segundosRestantes() == 0 && c.intentosRestantes() == 3);
        check("Los bloqueos son del servicio (estáticos), no de la pantalla",
                java.lang.reflect.Modifier.isStatic(campo("INTENTOS_LOGIN").getModifiers())
                        && java.lang.reflect.Modifier.isStatic(campo("INTENTOS_PIN").getModifiers()));
    }

    private static java.lang.reflect.Field campo(String nombre) {
        try {
            return UsuarioService.class.getDeclaredField(nombre);
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e);
        }
    }

    static void errores() {
        seccion("Sin fugas de detalles técnicos en las alertas (Datos)");
        SQLException largo = new SQLException("Data truncation: Data too long for column 'nombre' at row 1", "22001", 1406);
        String m1 = Datos.mensajeUsuario(largo);
        check("1406 → mensaje claro sin nombre de columna", m1.contains("demasiado largo") && !m1.contains("column"));
        SQLException raro = new SQLException("Table 'storepro_db.secreta' doesn't exist (SELECT password FROM usuarios)", "42S02", 1146);
        String m2 = Datos.mensajeUsuario(raro);
        check("Error desconocido → genérico, sin SQL ni tablas", !m2.contains("SELECT") && !m2.contains("storepro_db")
                && m2.contains("1146"));
        SQLException rango = new SQLException("Out of range value for column 'subtotal'", "22003", 1264);
        check("1264 → 'supera el máximo'", Datos.mensajeUsuario(rango).contains("supera el máximo"));
        SQLException signal = new SQLException("El cliente Público General está protegido y no puede eliminarse.", "45000", 1644);
        check("SIGNAL propio → su mensaje (pensado para el usuario)", Datos.mensajeUsuario(signal).contains("Público General"));
        SQLException con = new SQLException("Communications link failure ... jdbc:mysql://10.0.0.5", "08S01", 0);
        check("Sin conexión → mensaje de conexión, sin URL", Datos.mensajeUsuario(con).contains("No se pudo conectar")
                && !Datos.mensajeUsuario(con).contains("jdbc"));
        SQLException deadlock = new SQLException("Deadlock found", "40001", 1213);
        check("Interbloqueo → 'intente de nuevo'", Datos.mensajeUsuario(deadlock).contains("Intente de nuevo"));
        NegocioException n = Datos.traducir("No se pudo guardar", raro);
        check("traducir(): contexto + mensaje, sin texto crudo del driver", n.getMessage().startsWith("No se pudo guardar")
                && !n.getMessage().contains("doesn't exist"));
    }

    static void vuelto() {
        seccion("Cobro: efectivo y vuelto (casos límite)");
        check("Pago exacto (vacío) → vuelto 0", VentaService.calcularVuelto(10.5, null) == 0);
        check("50 para 37.80 → 12.20", VentaService.calcularVuelto(37.8, 50.0) == 12.2);
        lanza("Efectivo NaN rechazado", "efectivo", () -> VentaService.calcularVuelto(10, Double.NaN));
        lanza("Efectivo infinito rechazado", "efectivo", () -> VentaService.calcularVuelto(10, Double.POSITIVE_INFINITY));
        lanza("Efectivo absurdo (1e9) rechazado", "no puede superar", () -> VentaService.calcularVuelto(10, 1e9));
        lanza("Efectivo insuficiente", "no alcanza", () -> VentaService.calcularVuelto(10, 9.99));
        lanza("Total NaN rechazado", "mayor que 0", () -> VentaService.calcularVuelto(Double.NaN, 10.0));
        check("Céntimos: 0.1 + 0.2 no deja 0.30000000000000004", VentaService.calcularVuelto(0.3, 0.1 + 0.2) == 0);
    }

    static void reglas() {
        seccion("Reglas de acceso puras");
        Usuario cajero = new Usuario(2, "frank", null, "Frank", Usuario.ROL_CAJERO);
        Usuario admin = new Usuario(3, "ana", null, "Ana", Usuario.ROL_ADMIN);
        Venta ajena = new Venta(10, 7, "hoy", 5);
        Venta propia = new Venta(11, 2, "hoy", 5);
        lanza("Cajero no imprime la boleta de otro cajero", "ventas que usted registró",
                () -> VentaService.validarAccesoComprobante(cajero, ajena));
        VentaService.validarAccesoComprobante(cajero, propia);
        VentaService.validarAccesoComprobante(admin, ajena);
        check("Cajero imprime la suya; el Administrador, cualquiera", true);
        check("Otro admin NO puede modificar al Administrador principal", !UsuarioService.esModificablePor(1, 3));
        check("El Administrador principal sí se modifica a sí mismo", UsuarioService.esModificablePor(1, 1));
        check("Cuentas comunes: modificables por un admin", UsuarioService.esModificablePor(5, 3));
        check("Cliente 1 (Público General) no editable", !ClienteService.esEditable(1) && ClienteService.esEditable(2));
        lanza("Historial: rango > 1 año rechazado", "un año", () -> VentaService.validarFiltro(
                new FiltroVentas(new RangoFechas(LocalDate.now().minusYears(2), LocalDate.now()), "", null), LocalDate.now()));
        lanza("Historial: texto de 10 000 caracteres rechazado", "demasiado largo", () -> VentaService.validarFiltro(
                new FiltroVentas(new RangoFechas(LocalDate.now(), LocalDate.now()), "x".repeat(10_000), null), LocalDate.now()));
    }

    /** Cada operación administrativa debe negarse a un Cajero ANTES de tocar la base de datos. */
    static void roles() {
        seccion("Control de acceso por rol (sin base de datos)");
        CategoriaService cat = new CategoriaService();
        ClienteService cli = new ClienteService();
        CompraService com = new CompraService();
        DashboardService das = new DashboardService();
        ProductoService pro = new ProductoService();
        ProveedorService prv = new ProveedorService();
        ReporteService rep = new ReporteService();
        UsuarioService usu = new UsuarioService();
        VentaService ven = new VentaService();
        FiltroVentas f = new FiltroVentas(RangoFechas.dia(LocalDate.now()), "", null);
        List<Object[]> soloAdmin = List.of(
                op("CategoriaService.registrar", () -> cat.registrar("X", null)),
                op("CategoriaService.actualizar", () -> cat.actualizar(1, "X", null)),
                op("CategoriaService.eliminar", () -> cat.eliminar(1)),
                op("ClienteService.listar", cli::listar),
                op("ClienteService.actualizar", () -> cli.actualizar(2, "12345678", "X", "")),
                op("ClienteService.eliminar", () -> cli.eliminar(2)),
                op("CompraService.validarItem", () -> com.validarItem(100, 1, 1)),
                op("CompraService.registrarCompra", () -> com.registrarCompra(1, List.of())),
                op("CompraService.proveedoresDeProducto", () -> com.proveedoresDeProducto(100)),
                op("CompraService.productosDeProveedor", () -> com.productosDeProveedor(1)),
                op("DashboardService.resumen", das::resumen),
                op("ProductoService.registrar", () -> pro.registrar("ABC", "X", 1, 1, 1, 1)),
                op("ProductoService.actualizar", () -> pro.actualizar(100, "ABC", "X", 1, 1, 1, 1)),
                op("ProductoService.eliminar", () -> pro.eliminar(100)),
                op("ProveedorService.listar", prv::listar),
                op("ProveedorService.registrar", () -> prv.registrar("20512345671", "X", "")),
                op("ProveedorService.actualizar", () -> prv.actualizar(1, "20512345671", "X", "")),
                op("ProveedorService.eliminar", () -> prv.eliminar(1)),
                op("ProveedorService.productosDeProveedor", () -> prv.productosDeProveedor(1)),
                op("ProveedorService.proveedoresDeProducto", () -> prv.proveedoresDeProducto(100)),
                op("ProveedorService.asignarProducto", () -> prv.asignarProducto(1, 100, 1)),
                op("ProveedorService.quitarProducto", () -> prv.quitarProducto(1, 100)),
                op("ReporteService.analitica", () -> rep.analitica(PeriodoGrafico.ULTIMOS_7_DIAS)),
                op("ReporteService.cierreDiario", () -> rep.cierreDiario(LocalDate.now())),
                op("ReporteService.cierreMensual", () -> rep.cierreMensual(YearMonth.now())),
                op("UsuarioService.listar", usu::listar),
                op("UsuarioService.registrar", () -> usu.registrar("nuevo", "123456", "X", Usuario.ROL_ADMIN)),
                op("UsuarioService.actualizar", () -> usu.actualizar(2, "frank", "", "X", Usuario.ROL_ADMIN)),
                op("UsuarioService.eliminar", () -> usu.eliminar(1)),
                op("VentaService.buscarVentas", () -> ven.buscarVentas(f)),
                op("VentaService.exportarVentas", () -> ven.exportarVentas(f)),
                op("VentaService.ultimasVentas", () -> ven.ultimasVentas(5)),
                op("VentaService.detalleVenta", () -> ven.detalleVenta(1)),
                op("VentaService.anularVenta", () -> ven.anularVenta(1)));

        SesionUsuario.iniciar(new Usuario(2, "frank", null, "Frank", Usuario.ROL_CAJERO));
        for (Object[] o : soloAdmin) {
            lanza("Cajero → " + o[0] + " denegado", "Acceso denegado", (com.storepro.Prueba.Accion) o[1]);
        }
        SesionUsuario.cerrar();
        List<Object[]> conSesion = List.of(
                op("ProductoService.listarTodos", pro::listarTodos),
                op("ProductoService.listarStockBajo", pro::listarStockBajo),
                op("ProductoService.buscarPorId", () -> pro.buscarPorId(100)),
                op("CategoriaService.listar", cat::listar),
                op("ClienteService.buscarPorDni", () -> cli.buscarPorDni("12345678")),
                op("ClienteService.registrar", () -> cli.registrar("12345678", "X", "")),
                op("VentaService.validarAgregar", () -> ven.validarAgregar(100, 1, List.of())),
                op("VentaService.registrarVenta", () -> ven.registrarVenta(List.of(), 1)),
                op("VentaService.comprobante", () -> ven.comprobante(1)));
        for (Object[] o : conSesion) {
            lanza("Sin sesión → " + o[0] + " exige iniciar sesión", "sesión", (com.storepro.Prueba.Accion) o[1]);
        }
        for (Object[] o : soloAdmin) {
            lanza("Sin sesión → " + o[0] + " exige iniciar sesión", "sesión", (com.storepro.Prueba.Accion) o[1]);
        }
    }

    private static Object[] op(String nombre, com.storepro.Prueba.Accion a) {
        return new Object[]{nombre, a};
    }
}
