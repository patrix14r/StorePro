package com.storepro.service;

import com.storepro.dao.CategoriaDAO;
import com.storepro.model.Categoria;
import com.storepro.util.SesionUsuario;
import com.storepro.util.Validacion;

import java.util.List;

/**
 * Categorías de productos. Reglas: nombre obligatorio (≤ 50) y único sin distinguir
 * mayúsculas, tildes ni espacios sobrantes; una categoría con productos no se elimina.
 */
public class CategoriaService {

    public static final int MAX_NOMBRE = 50;
    public static final int MAX_DESCRIPCION = 100;

    private final CategoriaDAO dao = new CategoriaDAO();

    /** Categorías registradas en la BD, ordenadas por nombre (lectura; cualquier rol). */
    public List<Categoria> listar() {
        SesionUsuario.requerir();
        return Datos.ejecutar("Error al listar categorías", dao::listarCategorias);
    }

    public Categoria registrar(String nombre, String descripcion) {
        SesionUsuario.requerirAdmin();
        Categoria c = validar(0, nombre, descripcion);
        c.setIdCategoria(Datos.ejecutar("No se pudo registrar la categoría", () -> dao.registrar(c)));
        return c;
    }

    public Categoria actualizar(int idCategoria, String nombre, String descripcion) {
        SesionUsuario.requerirAdmin();
        if (idCategoria <= 0) {
            throw new NegocioException("Seleccione la categoría que desea modificar.");
        }
        Categoria c = validar(idCategoria, nombre, descripcion);
        boolean ok = Datos.ejecutar("No se pudo actualizar la categoría", () -> dao.actualizar(c));
        if (!ok) {
            throw new NegocioException("La categoría ya no existe. Actualice la lista.");
        }
        return c;
    }

    /** Elimina la categoría solo si no tiene productos asociados. */
    public void eliminar(int idCategoria) {
        SesionUsuario.requerirAdmin();
        int productos = Datos.ejecutar("Error al validar la categoría", () -> dao.contarProductos(idCategoria));
        if (productos > 0) {
            throw new NegocioException("No se puede eliminar: la categoría tiene " + productos
                    + (productos == 1 ? " producto asociado" : " productos asociados")
                    + ".\nAsígnelos a otra categoría o elimínelos primero.");
        }
        boolean ok = Datos.ejecutar("No se pudo eliminar la categoría", () -> dao.eliminar(idCategoria));
        if (!ok) {
            throw new NegocioException("La categoría ya no existe. Actualice la lista.");
        }
    }

    /** Lanza NegocioException si la categoría no existe (usado al guardar productos). */
    void validarExiste(int idCategoria) {
        if (idCategoria <= 0 || !Datos.ejecutar("Error al validar la categoría", () -> dao.existe(idCategoria))) {
            throw new NegocioException("Seleccione una categoría válida.");
        }
    }

    private Categoria validar(int id, String nombre, String descripcion) {
        String n = Validacion.normalizarEspacios(nombre);
        String d = Validacion.normalizarEspacios(descripcion);
        if (n.isEmpty()) {
            throw new NegocioException("El nombre de la categoría es obligatorio.");
        }
        if (n.length() > MAX_NOMBRE) {
            throw new NegocioException("El nombre no puede superar " + MAX_NOMBRE + " caracteres.");
        }
        if (d.length() > MAX_DESCRIPCION) {
            throw new NegocioException("La descripción no puede superar " + MAX_DESCRIPCION + " caracteres.");
        }
        if (Datos.ejecutar("Error al validar la categoría", () -> dao.existeNombre(n, id))) {
            throw new NegocioException("Ya existe una categoría llamada «" + n + "» "
                    + "(no se distinguen mayúsculas, tildes ni espacios).");
        }
        return new Categoria(id, n, d.isEmpty() ? null : d);
    }
}
