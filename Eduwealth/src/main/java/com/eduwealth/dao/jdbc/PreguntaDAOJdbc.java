package com.eduwealth.dao.jdbc;

import com.eduwealth.dao.PreguntaDAO;
import com.eduwealth.model.Pregunta;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class PreguntaDAOJdbc extends BaseDAOJdbc implements PreguntaDAO {

    private static final String ERROR_GUARDAR = "Error al guardar la pregunta.";

    @Override
    public List<Pregunta> listarPorLeccion(int idLeccion) {
        return listar("Error al cargar las preguntas del test.",
                "SELECT id_pregunta, id_leccion, enunciado, opcion_a, opcion_b, opcion_c, opcion_d, "
                        + "respuesta_correcta FROM preguntas WHERE id_leccion = ? ORDER BY id_pregunta",
                this::mapear, idLeccion);
    }

    @Override
    public Map<Integer, Integer> contarPorLeccion() {
        return listar("Error al contar las preguntas.",
                "SELECT id_leccion, COUNT(*) AS total FROM preguntas GROUP BY id_leccion",
                rs -> Map.entry(rs.getInt("id_leccion"), rs.getInt("total")))
                .stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    @Override
    public int insertar(Pregunta p) {
        p.setIdPregunta(insertarFila(ERROR_GUARDAR,
                "INSERT INTO preguntas (id_leccion, enunciado, opcion_a, opcion_b, opcion_c, opcion_d, "
                        + "respuesta_correcta) VALUES (?, ?, ?, ?, ?, ?, ?)",
                p.getIdLeccion(), p.getEnunciado(), p.getOpcionA(), p.getOpcionB(), p.getOpcionC(), p.getOpcionD(),
                String.valueOf(p.getRespuestaCorrecta())));
        return p.getIdPregunta();
    }

    @Override
    public void actualizar(Pregunta p) {
        actualizarFilas(ERROR_GUARDAR,
                "UPDATE preguntas SET enunciado = ?, opcion_a = ?, opcion_b = ?, opcion_c = ?, opcion_d = ?, "
                        + "respuesta_correcta = ? WHERE id_pregunta = ?",
                p.getEnunciado(), p.getOpcionA(), p.getOpcionB(), p.getOpcionC(), p.getOpcionD(),
                String.valueOf(p.getRespuestaCorrecta()), p.getIdPregunta());
    }

    @Override
    public boolean eliminar(int idPregunta) {
        return actualizarFilas("Error al eliminar la pregunta.",
                "DELETE FROM preguntas WHERE id_pregunta = ?", idPregunta) > 0;
    }

    private Pregunta mapear(ResultSet rs) throws SQLException {
        return new Pregunta(
                rs.getInt("id_pregunta"),
                rs.getInt("id_leccion"),
                rs.getString("enunciado"),
                rs.getString("opcion_a"),
                rs.getString("opcion_b"),
                rs.getString("opcion_c"),
                rs.getString("opcion_d"),
                rs.getString("respuesta_correcta").charAt(0));
    }
}
