package com.eduwealth.dao.jdbc;

import com.eduwealth.dao.LeccionDAO;
import com.eduwealth.model.Leccion;
import com.eduwealth.model.Nivel;

import java.util.List;

public class LeccionDAOJdbc extends BaseDAOJdbc implements LeccionDAO {

    private static final String ERROR_GUARDAR = "Error al guardar la lección.";

    @Override
    public List<Leccion> listarTodas() {
        // ORDER BY sobre un ENUM ordena por su posición en la definición: PRINCIPIANTE, INTERMEDIO, AVANZADO
        return listar("Error al listar las lecciones.",
                "SELECT id_leccion, titulo, contenido, nivel FROM lecciones ORDER BY nivel, id_leccion",
                rs -> new Leccion(
                        rs.getInt("id_leccion"),
                        rs.getString("titulo"),
                        rs.getString("contenido"),
                        Nivel.valueOf(rs.getString("nivel"))));
    }

    @Override
    public int insertar(Leccion l) {
        l.setIdLeccion(insertarFila(ERROR_GUARDAR,
                "INSERT INTO lecciones (titulo, contenido, nivel) VALUES (?, ?, ?)",
                l.getTitulo(), l.getContenido(), l.getNivel()));
        return l.getIdLeccion();
    }

    @Override
    public void actualizar(Leccion l) {
        actualizarFilas(ERROR_GUARDAR,
                "UPDATE lecciones SET titulo = ?, contenido = ?, nivel = ? WHERE id_leccion = ?",
                l.getTitulo(), l.getContenido(), l.getNivel(), l.getIdLeccion());
    }

    @Override
    public boolean eliminar(int idLeccion) {
        return actualizarFilas("Error al eliminar la lección.",
                "DELETE FROM lecciones WHERE id_leccion = ?", idLeccion) > 0;
    }
}
