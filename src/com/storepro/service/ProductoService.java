package com.storepro.service;

import com.storepro.dao.ProductoDAO;
import com.storepro.model.Producto;
import com.storepro.util.Configuracion;
import com.storepro.util.SesionUsuario;
import com.storepro.util.Validacion;

import java.util.List;
import java.util.Optional;

public class ProductoService {

    public static final int MAX_NOMBRE = 100;

    private final ProductoDAO dao = new ProductoDAO();
    private final CategoriaService categoriaService = new CategoriaService();

    public static int umbralStockBajo() {
        return Math.max(0, Configuracion.getInt(Configuracion.STOCK_MINIMO, 10));
    }

    /** Catálogo completo (Caja, Inventario y vistas de administración: cualquier rol con sesión). */
    public List<Producto> listarTodos() {
        SesionUsuario.requerir();
        return Datos.ejecutar("Error al listar productos", dao::listarTodos);
    }

    public List<Producto> listarStockBajo() {
        SesionUsuario.requerir();
        return Datos.ejecutar("Error al consultar stock bajo", () -> dao.listarStockBajo(umbralStockBajo()));
    }

    public Optional<Producto> buscarPorId(int idProducto) {
        SesionUsuario.requerir();
        if (idProducto <= 0) {
            return Optional.empty();
        }
        return Datos.ejecutar("Error al buscar el producto", () -> dao.buscarPorId(idProducto));
    }

    /** Obtiene un producto o lanza NegocioException si no existe. */
    public Producto obtener(int idProducto) {
        return buscarPorId(idProducto).orElseThrow(() ->
                new NegocioException("No existe un producto con ID " + idProducto + "."));
    }

    /**
     * Registra un producto nuevo (solo Administrador).
     * Reglas: código único de 3 a 20 caracteres, nombre obligatorio (≤ 100), costo &gt; 0,
     * precio de venta &gt; 0, stock &gt;= 0 y categoría existente.
     *
     * @return el producto con su ID generado
     */
    public Producto registrar(String codigo, String nombre, double precioCompra, double precioVenta,
                              int stock, int idCategoria) {
        SesionUsuario.requerirAdmin();
        Producto p = validar(0, codigo, nombre, precioCompra, precioVenta, stock, idCategoria);
        p.setIdProducto(Datos.ejecutar("No se pudo registrar el producto", () -> dao.registrarProducto(p)));
        return p;
    }

    /** Actualiza todos los datos del producto (solo Administrador). Mismas reglas que {@link #registrar}. */
    public void actualizar(int idProducto, String codigo, String nombre, double precioCompra, double precioVenta,
                           int stock, int idCategoria) {
        SesionUsuario.requerirAdmin();
        obtener(idProducto);
        Producto p = validar(idProducto, codigo, nombre, precioCompra, precioVenta, stock, idCategoria);
        boolean ok = Datos.ejecutar("No se pudo actualizar el producto", () -> dao.actualizarProducto(p));
        if (!ok) {
            throw new NegocioException("El producto ya no existe. Actualice la lista.");
        }
    }

    /**
     * Elimina un producto (solo Administrador). Se bloquea si tiene ventas o compras
     * registradas, para no perder el historial.
     */
    public void eliminar(int idProducto) {
        SesionUsuario.requerirAdmin();
        Producto p = obtener(idProducto);
        int movimientos = Datos.ejecutar("Error al validar el producto", () -> dao.contarMovimientos(idProducto));
        if (movimientos > 0) {
            throw new NegocioException("No se puede eliminar «" + p.getNombre() + "»: tiene ventas o compras "
                    + "registradas y se perdería el historial.\nSi ya no lo vende, deje su stock en 0.");
        }
        boolean ok = Datos.ejecutar("No se pudo eliminar el producto", () -> dao.eliminarProducto(idProducto));
        if (!ok) {
            throw new NegocioException("El producto ya no existe. Actualice la lista.");
        }
    }

    private Producto validar(int idProducto, String codigo, String nombre, double precioCompra,
                             double precioVenta, int stock, int idCategoria) {
        String c = codigo == null ? "" : codigo.trim();
        String n = Validacion.normalizarEspacios(nombre);
        if (!Validacion.esCodigoProducto(c)) {
            throw new NegocioException("El código debe tener de 3 a 20 caracteres (letras, números o guiones).");
        }
        if (n.isEmpty()) {
            throw new NegocioException("El nombre del producto es obligatorio.");
        }
        if (n.length() > MAX_NOMBRE) {
            throw new NegocioException("El nombre no puede superar " + MAX_NOMBRE + " caracteres.");
        }
        if (!Validacion.esPrecioValido(precioCompra)) {
            throw new NegocioException("El precio de costo debe ser mayor que S/ 0.00 y no superar S/ 9,999,999.99.");
        }
        if (!Validacion.esPrecioValido(precioVenta)) {
            throw new NegocioException("El precio de venta debe ser mayor que S/ 0.00 y no superar S/ 9,999,999.99.");
        }
        if (stock < 0) {
            throw new NegocioException("El stock no puede ser negativo.");
        }
        if (stock > Validacion.MAX_CANTIDAD) {
            throw new NegocioException("El stock no puede superar " + Validacion.MAX_CANTIDAD + " unidades.");
        }
        categoriaService.validarExiste(idCategoria);
        if (Datos.ejecutar("Error al validar el código", () -> dao.existeCodigo(c, idProducto))) {
            throw new NegocioException("Ya existe otro producto con el código " + c + ".");
        }
        Producto p = new Producto(idProducto, c, n, Validacion.redondear(precioCompra),
                Validacion.redondear(precioVenta), stock);
        p.setIdCategoria(idCategoria);
        return p;
    }
}
