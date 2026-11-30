package com.eduwealth.dao.jdbc;

import com.eduwealth.dao.CategoriaGastoDAO;
import com.eduwealth.model.CategoriaGasto;

import java.util.List;

public class CategoriaGastoDAOJdbc extends BaseDAOJdbc implements CategoriaGastoDAO {

    @Override
    public List<CategoriaGasto> listarTodas() {
        return listar("Error al listar las categorías de gasto.",
                "SELECT id_categoria, nombre, descripcion FROM categorias_gastos ORDER BY nombre",
                rs -> new CategoriaGasto(
                        rs.getInt("id_categoria"), rs.getString("nombre"), rs.getString("descripcion")));
    }
}
