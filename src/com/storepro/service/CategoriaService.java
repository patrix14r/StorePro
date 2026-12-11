package com.storepro.service;

import com.storepro.dao.CategoriaDAO;
import com.storepro.model.Categoria;

import java.util.List;

public class CategoriaService {

    private final CategoriaDAO dao = new CategoriaDAO();

    /** Categorías registradas en la BD, ordenadas por nombre (lectura; cualquier rol). */
    public List<Categoria> listar() {
        return Datos.ejecutar("Error al listar categorías", dao::listarCategorias);
    }
}
