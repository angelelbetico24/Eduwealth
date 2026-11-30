package com.eduwealth.dao.jdbc;

import com.eduwealth.dao.ProgresoLeccionDAO;
import com.eduwealth.dao.Transaccion;
import com.eduwealth.model.ProgresoLeccion;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class ProgresoLeccionDAOJdbc extends BaseDAOJdbc implements ProgresoLeccionDAO {

    private static final String SELECT_BASE = "SELECT id_progreso, id_usuario, id_leccion, completada, nota_test, "
            + "fecha_completado FROM progresos_lecciones";
    private static final String ERROR_GUARDAR = "Error al guardar el resultado del test.";

    @Override
    public List<ProgresoLeccion> listarPorUsuario(int idUsuario) {
        return listar("Error al consultar el progreso educativo.", SELECT_BASE + " WHERE id_usuario = ?",
                this::mapear, idUsuario);
    }

    @Override
    public Optional<ProgresoLeccion> bloquear(Transaccion tx, int idUsuario, int idLeccion) {
        return buscarUno(tx, "Error al consultar el progreso de la lección.",
                SELECT_BASE + " WHERE id_usuario = ? AND id_leccion = ? FOR UPDATE", this::mapear,
                idUsuario, idLeccion);
    }

    @Override
    public void insertar(Transaccion tx, ProgresoLeccion p) {
        p.setIdProgreso(insertarFila(tx, ERROR_GUARDAR,
                "INSERT INTO progresos_lecciones (id_usuario, id_leccion, completada, nota_test, fecha_completado) "
                        + "VALUES (?, ?, ?, ?, ?)",
                p.getIdUsuario(), p.getIdLeccion(), p.isCompletada(), p.getNotaTest(), p.getFechaCompletado()));
    }

    @Override
    public void actualizar(Transaccion tx, ProgresoLeccion p) {
        actualizarFilas(tx, ERROR_GUARDAR,
                "UPDATE progresos_lecciones SET completada = ?, nota_test = ?, fecha_completado = ? "
                        + "WHERE id_progreso = ?",
                p.isCompletada(), p.getNotaTest(), p.getFechaCompletado(), p.getIdProgreso());
    }

    private ProgresoLeccion mapear(ResultSet rs) throws SQLException {
        return new ProgresoLeccion(
                rs.getInt("id_progreso"),
                rs.getInt("id_usuario"),
                rs.getInt("id_leccion"),
                rs.getBoolean("completada"),
                rs.getBigDecimal("nota_test"),
                fechaHora(rs, "fecha_completado"));
    }
}
