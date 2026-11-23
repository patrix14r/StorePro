package com.storepro.service;

import com.storepro.dao.ProductoDAO;
import com.storepro.model.Producto;
import com.storepro.util.Configuracion;
import com.storepro.util.SesionUsuario;
import com.storepro.util.Validacion;

import java.util.List;
import java.util.Optional;

public class ProductoService {

    private final ProductoDAO dao = new ProductoDAO();

    public static int umbralStockBajo() {
        return Math.max(0, Configuracion.getInt(Configuracion.STOCK_MINIMO, 10));
    }

    public List<Producto> listarTodos() {
        return Datos.ejecutar("Error al listar productos", dao::listarTodos);
    }

    public List<Producto> listarStockBajo() {
        return Datos.ejecutar("Error al consultar stock bajo", () -> dao.listarStockBajo(umbralStockBajo()));
    }

    public Optional<Producto> buscarPorId(int idProducto) {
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
     * Actualiza nombre, precio de venta y stock (solo Administrador).
     * Reglas: nombre obligatorio (≤100), precio &gt; 0, stock &gt;= 0, el producto debe existir.
     */
    public void actualizar(int idProducto, String nombre, double precioVenta, int stock) {
        SesionUsuario.requerirAdmin();
        if (Validacion.vacio(nombre)) {
            throw new NegocioException("El nombre del producto es obligatorio.");
        }
        if (nombre.trim().length() > 100) {
            throw new NegocioException("El nombre no puede superar 100 caracteres.");
        }
        if (precioVenta <= 0) {
            throw new NegocioException("El precio de venta debe ser mayor que S/ 0.00.");
        }
        if (stock < 0) {
            throw new NegocioException("El stock no puede ser negativo.");
        }
        Producto actual = obtener(idProducto);
        actual.setNombre(nombre.trim());
        actual.setPrecioVenta(Validacion.redondear(precioVenta));
        actual.setStock(stock);
        Datos.ejecutar("No se pudo actualizar el producto", () -> dao.editarProducto(actual));
    }
}
