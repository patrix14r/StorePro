package com.storepro.dao;

import com.storepro.model.Cliente;
import com.storepro.model.DetalleVenta;
import com.storepro.model.FiltroVentas;
import com.storepro.model.Producto;
import com.storepro.model.RangoFechas;
import com.storepro.model.Usuario;
import com.storepro.model.Venta;
import com.storepro.service.ClienteService;
import com.storepro.service.NegocioException;
import com.storepro.service.ProductoService;
import com.storepro.service.UsuarioService;
import com.storepro.service.VentaService;
import com.storepro.util.SesionUsuario;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static com.storepro.Prueba.check;
import static com.storepro.Prueba.lanza;
import static com.storepro.Prueba.seccion;

/** Pruebas contra la BD aislada storepro_audit_test (nunca contra storepro_db). */
public final class PruebasBD {

    public static void ejecutar() throws Exception {
        try (Connection c = Conexion.conectar()) {
            if (!"storepro_audit_test".equals(c.getCatalog())) {
                throw new IllegalStateException("Las pruebas solo corren en storepro_audit_test, no en " + c.getCatalog());
            }
        }
        sqlInjection();
        autenticacion();
        protecciones();
        concurrencia();
        transacciones();
        limites();
        fugas();
        SesionUsuario.cerrar();
    }

    static void login(String u, String p) {
        SesionUsuario.cerrar();
        if (new UsuarioService().login(u, p).isEmpty()) {
            throw new IllegalStateException("No se pudo iniciar sesión como " + u);
        }
    }

    static int unValor(String sql) throws SQLException {
        try (Connection c = Conexion.conectar(); Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    static void ejecutarSql(String sql) throws SQLException {
        try (Connection c = Conexion.conectar(); Statement s = c.createStatement()) {
            s.executeUpdate(sql);
        }
    }

    static void sqlInjection() throws Exception {
        seccion("Inyección SQL (consultas parametrizadas)");
        login("admin", "admin123");
        VentaService ventas = new VentaService();
        RangoFechas anio = new RangoFechas(LocalDate.now().minusDays(300), LocalDate.now());
        int todas = ventas.buscarVentas(new FiltroVentas(anio, "", null)).size();
        String[] ataques = {"' OR '1'='1", "' OR 1=1 -- ", "\" OR \"\"=\"", "1; DROP TABLE ventas; --",
                "' UNION SELECT username, password FROM usuarios -- ", "%' OR '%'='", "\\' OR 1=1 #"};
        for (String a : ataques) {
            List<Venta> r = ventas.buscarVentas(new FiltroVentas(anio, a, null));
            check("Historial con «" + a + "» no devuelve filas extra (" + r.size() + ")", r.isEmpty());
        }
        check("La tabla ventas sigue intacta", unValor("SELECT COUNT(*) FROM ventas") > 0);
        check("Comodín % se busca literal (no devuelve todo)",
                ventas.buscarVentas(new FiltroVentas(anio, "%", null)).isEmpty() && todas > 0);
        check("Comodín _ se busca literal", ventas.buscarVentas(new FiltroVentas(anio, "_", null)).isEmpty());
        check("Búsqueda legítima por nombre sigue funcionando",
                !ventas.buscarVentas(new FiltroVentas(anio, "María", null)).isEmpty());
        SesionUsuario.cerrar();
        check("Login con «admin' -- » no entra", new UsuarioService().login("admin' -- ", "x").isEmpty());
        login("admin", "admin123"); // reinicia el contador de intentos
        lanza("DNI con inyección rechazado por formato", "8 dígitos", () -> new ClienteService().buscarPorDni("1' OR '1'='1"));
        check("Producto con código «' OR 1=1» no se crea (formato)", lanzo(() -> new ProductoService()
                .registrar("' OR 1=1", "X", 1, 2, 1, 1)));
    }

    static boolean lanzo(Runnable r) {
        try { r.run(); return false; } catch (NegocioException e) { return true; }
    }

    static void autenticacion() throws Exception {
        seccion("Autenticación y bloqueo de intentos (con BD)");
        SesionUsuario.cerrar();
        UsuarioService u = new UsuarioService();
        check("Clave errada 1 → vacío", u.login("admin", "mala").isEmpty());
        check("Usuario inexistente cuenta igual (no revela usuarios)", u.login("noexiste", "mala").isEmpty());
        lanza("Tercer fallo bloquea el acceso", "bloqueado por 30 segundos", () -> u.login("admin", "mala"));
        lanza("Bloqueado: ni la clave correcta entra", "Demasiados intentos", () -> u.login("admin", "admin123"));
        lanza("Un controlador de login nuevo (reabrir pantalla) no reinicia el bloqueo", "Demasiados intentos",
                () -> new UsuarioService().login("admin", "admin123"));
        reiniciarBloqueo("INTENTOS_LOGIN");
        check("Clave de 10 000 caracteres: rechazada sin colgar (sin PBKDF2)",
                tiempo(() -> u.login("admin", "x".repeat(10_000))) < 500);
        reiniciarBloqueo("INTENTOS_LOGIN");
        long tReal = tiempo(() -> u.login("admin", "mala"));
        long tFalso = tiempo(() -> u.login("usuario_que_no_existe", "mala"));
        check("Usuario inexistente tarda parecido (PBKDF2 señuelo): " + tReal + " ms vs " + tFalso + " ms",
                tFalso > tReal / 3);
        reiniciarBloqueo("INTENTOS_LOGIN");
        login("admin", "admin123");
        check("Sesión sin hash de contraseña en memoria", SesionUsuario.get().getPassword() == null);
        SesionUsuario.cerrar();
        lanza("PIN errado 1", "PIN incorrecto", () -> u.recuperarClave("frank", "0000", "nueva123"));
        lanza("PIN errado 2", "PIN incorrecto", () -> u.recuperarClave("frank", "1111", "nueva123"));
        lanza("PIN errado 3 → bloqueo", "bloqueada por 60 segundos", () -> u.recuperarClave("frank", "2222", "nueva123"));
        lanza("Con bloqueo, ni el PIN correcto pasa (anti fuerza bruta)", "Demasiados intentos",
                () -> u.recuperarClave("frank", "4321", "nueva123"));
        reiniciarBloqueo("INTENTOS_PIN");
        lanza("Usuario nulo en recuperación → mensaje, no NullPointerException", "usuario",
                () -> u.recuperarClave(null, "4321", "nueva123"));
        u.recuperarClave("frank", "4321", "venta123");
        check("PIN correcto cambia la clave (frank sigue entrando)", u.login("frank", "venta123").isPresent());
        SesionUsuario.cerrar();
    }

    static long tiempo(Runnable r) {
        long t0 = System.nanoTime();
        try { r.run(); } catch (RuntimeException ignorada) { }
        return (System.nanoTime() - t0) / 1_000_000;
    }

    static void reiniciarBloqueo(String campo) throws Exception {
        var f = UsuarioService.class.getDeclaredField(campo);
        f.setAccessible(true);
        Object control = f.get(null);
        var m = control.getClass().getDeclaredMethod("registrarExito");
        m.setAccessible(true);
        m.invoke(control);
    }

    static void protecciones() throws Exception {
        seccion("Cuentas y registros protegidos (servicio + triggers)");
        login("admin", "admin123");
        UsuarioService u = new UsuarioService();
        u.registrar("segundo", "segundo123", "Segundo Admin", Usuario.ROL_ADMIN);
        int idSegundo = unValor("SELECT id_usuario FROM usuarios WHERE username = 'segundo'");
        login("segundo", "segundo123");
        lanza("Otro admin no cambia la clave del Administrador principal", "solo el propio Administrador principal",
                () -> u.actualizar(1, "admin", "tomada123", "Jair Nolasco", Usuario.ROL_ADMIN));
        lanza("Otro admin no renombra al Administrador principal", "solo el propio Administrador principal",
                () -> u.actualizar(1, "hacker", "", "Jair Nolasco", Usuario.ROL_ADMIN));
        lanza("Otro admin no degrada al principal", "solo el propio",
                () -> u.actualizar(1, "admin", "", "Jair Nolasco", Usuario.ROL_CAJERO));
        lanza("Nadie elimina al principal", "no puede eliminarse", () -> u.eliminar(1));
        lanza("No se elimina la propia cuenta en sesión", "propia cuenta", () -> u.eliminar(idSegundo));
        lanza("No se quita a sí mismo el rol", "a sí mismo", () -> u.actualizar(idSegundo, "segundo", "", "Segundo", Usuario.ROL_CAJERO));
        check("La clave del principal no cambió", u.login("admin", "admin123").isPresent());
        lanza("Trigger: DELETE directo del usuario 1", "protegido", () -> ejecutarSql("DELETE FROM usuarios WHERE id_usuario = 1"));
        lanza("Trigger: UPDATE directo del rol del usuario 1", "protegido",
                () -> ejecutarSql("UPDATE usuarios SET rol = 'Cajero' WHERE id_usuario = 1"));
        ClienteService cs = new ClienteService();
        lanza("Servicio: Público General no se modifica", "protegido", () -> cs.actualizar(1, "12345678", "Otro", ""));
        lanza("Servicio: Público General no se elimina", "protegido", () -> cs.eliminar(1));
        lanza("Trigger: UPDATE directo de Público General", "protegido",
                () -> ejecutarSql("UPDATE clientes SET nombre_completo = 'x' WHERE id_cliente = 1"));
        lanza("Trigger: DELETE de una venta", "no se eliminan",
                () -> ejecutarSql("DELETE FROM ventas WHERE id_venta = 1"));
        login("frank", "venta123");
        lanza("Cajero no anula ventas (con sesión real)", "Acceso denegado", () -> new VentaService().anularVenta(1));
        int ajena = unValor("SELECT MIN(id_venta) FROM ventas WHERE id_usuario <> 2");
        lanza("Cajero no reimprime boletas ajenas", "ventas que usted registró", () -> new VentaService().comprobante(ajena));
        SesionUsuario.cerrar();
    }

    static void concurrencia() throws Exception {
        seccion("Concurrencia (dos cajas, dos administradores)");
        ejecutarSql("UPDATE productos SET stock = 1 WHERE id_producto = 102");
        VentaDAO dao = new VentaDAO();
        List<Callable<Boolean>> tareas = new ArrayList<>();
        CountDownLatch salida = new CountDownLatch(1);
        for (int i = 0; i < 2; i++) {
            tareas.add(() -> {
                salida.await();
                try {
                    dao.registrarVenta(2, 1, 2.5, List.of(new DetalleVenta(102, "Agua", 1, 2.5)));
                    return true;
                } catch (StockInsuficienteException e) {
                    return false;
                }
            });
        }
        check("Última unidad vendida a la vez por 2 cajas: solo 1 venta", correr(tareas, salida) == 1);
        check("Stock final 0 (nunca negativo)", unValor("SELECT stock FROM productos WHERE id_producto = 102") == 0);

        ejecutarSql("UPDATE productos SET stock = 5 WHERE id_producto = 117");
        tareas.clear();
        CountDownLatch salida2 = new CountDownLatch(1);
        for (int i = 0; i < 20; i++) {
            tareas.add(() -> {
                salida2.await();
                try {
                    dao.registrarVenta(2, 1, 2.5, List.of(new DetalleVenta(117, "Piqueo", 1, 2.5)));
                    return true;
                } catch (StockInsuficienteException e) {
                    return false;
                }
            });
        }
        check("20 cajas compiten por 5 unidades: exactamente 5 ventas", correr(tareas, salida2) == 5);
        check("Stock final 0", unValor("SELECT stock FROM productos WHERE id_producto = 117") == 0);

        ejecutarSql("UPDATE productos SET stock = 10 WHERE id_producto = 118");
        int idVenta = dao.registrarVenta(2, 1, 3.0, List.of(new DetalleVenta(118, "Cuates", 3, 1.0)));
        check("Venta de 3 unidades deja stock 7", unValor("SELECT stock FROM productos WHERE id_producto = 118") == 7);
        tareas.clear();
        CountDownLatch salida3 = new CountDownLatch(1);
        for (int i = 0; i < 2; i++) {
            tareas.add(() -> {
                salida3.await();
                return dao.anularVenta(idVenta, 1);
            });
        }
        check("Doble anulación simultánea: solo una procede", correr(tareas, salida3) == 1);
        check("El stock se devolvió una sola vez (10)", unValor("SELECT stock FROM productos WHERE id_producto = 118") == 10);
    }

    static int correr(List<Callable<Boolean>> tareas, CountDownLatch salida) throws Exception {
        ExecutorService ex = Executors.newFixedThreadPool(tareas.size());
        try {
            List<Future<Boolean>> fs = new ArrayList<>();
            for (Callable<Boolean> t : tareas) {
                fs.add(ex.submit(t));
            }
            salida.countDown();
            int ok = 0;
            for (Future<Boolean> f : fs) {
                if (f.get()) {
                    ok++;
                }
            }
            return ok;
        } finally {
            ex.shutdownNow();
        }
    }

    static void transacciones() throws Exception {
        seccion("Transacciones: rollback completo");
        ejecutarSql("UPDATE productos SET stock = 50 WHERE id_producto = 106");
        int antes = unValor("SELECT COUNT(*) FROM ventas");
        boolean fallo = false;
        try {
            new VentaDAO().registrarVenta(2, 1, 5.0, List.of(new DetalleVenta(106, "Arroz", 1, 4.9),
                    new DetalleVenta(999_999, "No existe", 1, 1.0)));
        } catch (SQLException e) {
            fallo = true;
        }
        check("Venta con un producto inexistente falla", fallo);
        check("No quedó cabecera de venta huérfana", unValor("SELECT COUNT(*) FROM ventas") == antes);
        check("El stock del primer producto no cambió (50)", unValor("SELECT stock FROM productos WHERE id_producto = 106") == 50);

        login("frank", "venta123");
        ejecutarSql("UPDATE productos SET precio_venta = 5.50 WHERE id_producto = 106");
        List<DetalleVenta> carrito = List.of(new DetalleVenta(106, "Arroz", 2, 4.90));
        lanza("Precio cambiado con la venta abierta → no se cobra el precio viejo", "cambió de S/ 4.90 a S/ 5.50",
                () -> new VentaService().registrarVenta(carrito, 1));
        check("Y no se registró nada", unValor("SELECT COUNT(*) FROM ventas") == antes);
        int id = new VentaService().registrarVenta(List.of(new DetalleVenta(106, "Arroz", 2, 5.50)), 1);
        check("Con el precio vigente la venta se registra", id > 0);
        ejecutarSql("UPDATE productos SET precio_venta = 4.90 WHERE id_producto = 106");
        SesionUsuario.cerrar();
    }

    static void limites() throws Exception {
        seccion("Entradas extremas contra la BD");
        login("admin", "admin123");
        ProductoService ps = new ProductoService();
        lanza("Nombre de 10 000 caracteres rechazado", "no puede superar", () -> ps.registrar("LARGO1", "x".repeat(10_000), 1, 2, 1, 1));
        lanza("Precio 1e12 rechazado", "no superar", () -> ps.registrar("CARO01", "Caro", 1, 1e12, 1, 1));
        lanza("Precio NaN rechazado", "mayor que", () -> ps.registrar("NAN001", "Nan", Double.NaN, 1, 1, 1));
        lanza("Precio 0.004 rechazado (sería 0.00 en la BD)", "mayor que", () -> ps.registrar("CERO01", "Cero", 0.004, 1, 1, 1));
        lanza("Stock 10 millones rechazado", "no puede superar", () -> ps.registrar("STOCK1", "Stock", 1, 2, 10_000_000, 1));
        Producto p = ps.registrar("MAXIMO", "Producto al máximo", 9_999_999.99, 9_999_999.99, 20, 1);
        check("Precio máximo permitido se guarda exacto", ps.obtener(p.getIdProducto()).getPrecioVenta() == 9_999_999.99);
        login("frank", "venta123");
        VentaService vs = new VentaService();
        lanza("Línea de 20 × S/ 9,999,999.99 supera DECIMAL(10,2): se rechaza antes de la BD", "supera el máximo",
                () -> vs.validarAgregar(p.getIdProducto(), 20, List.of()));
        login("admin", "admin123");
        lanza("Cliente con nombre de 10 000 caracteres", "no puede superar",
                () -> new ClienteService().registrar("87654321", "y".repeat(10_000), ""));
        Cliente c = new ClienteService().registrar("87654321", "  José   Ñuñez  O'Brien <b>  ", "");
        check("Nombre con espacios, ñ, apóstrofo y < > se guarda normalizado y literal",
                c.getNombre().equals("José Ñuñez O'Brien <b>"));
        lanza("Error de BD crudo no llega a la alerta (columna demasiado larga vía DAO)", "demasiado largo",
                () -> com.storepro.service.PruebasPuente.traducir(() -> new ClienteDAO()
                        .registrarCliente("11223344", "z".repeat(500), null)));
        SesionUsuario.cerrar();
    }

    static void fugas() throws Exception {
        seccion("Higiene de recursos (conexiones)");
        login("admin", "admin123");
        int antes = unValor("SELECT COUNT(*) FROM information_schema.PROCESSLIST WHERE DB = 'storepro_audit_test'");
        ProductoService ps = new ProductoService();
        VentaService vs = new VentaService();
        RangoFechas r = new RangoFechas(LocalDate.now().minusDays(30), LocalDate.now());
        for (int i = 0; i < 150; i++) {
            ps.listarTodos();
            vs.buscarVentas(new FiltroVentas(r, "María", null));
            try { ps.registrar("' OR 1", "x", 1, 1, 1, 1); } catch (NegocioException ignorada) { }
            try { new ClienteDAO().registrarCliente("123", "x", null); } catch (SQLException ignorada) { }
        }
        Thread.sleep(300);
        int despues = unValor("SELECT COUNT(*) FROM information_schema.PROCESSLIST WHERE DB = 'storepro_audit_test'");
        check("600 operaciones (incluidos errores) no dejan conexiones abiertas: " + antes + " → " + despues,
                despues <= antes + 1);
        SesionUsuario.cerrar();
    }
}
