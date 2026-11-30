package com.eduwealth.dao.jdbc;

import com.eduwealth.dao.OperacionSimuladaDAO;
import com.eduwealth.dao.Transaccion;
import com.eduwealth.model.OperacionSimulada;
import com.eduwealth.model.TipoOperacion;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public class OperacionSimuladaDAOJdbc extends BaseDAOJdbc implements OperacionSimuladaDAO {

    @Override
    public int contarPorUsuario(int idUsuario) {
        return buscarUno("Error al contar las operaciones.",
                "SELECT COUNT(*) FROM operaciones_simuladas WHERE id_usuario = ?",
                rs -> rs.getInt(1), idUsuario).orElse(0);
    }

    @Override
    public List<OperacionSimulada> listarPorUsuario(int idUsuario) {
        return listar("Error al consultar el historial de operaciones.",
                "SELECT id_operacion, id_usuario, id_activo, tipo_operacion, cantidad, precio_unitario, "
                        + "pnl_realizado, fecha_hora FROM operaciones_simuladas WHERE id_usuario = ? "
                        + "ORDER BY fecha_hora DESC, id_operacion DESC",
                this::mapear, idUsuario);
    }

    @Override
    public void insertar(Transaccion tx, OperacionSimulada operacion) {
        operacion.setIdOperacion(insertarFila(tx, "Error al registrar la operación en el historial.",
                "INSERT INTO operaciones_simuladas "
                        + "(id_usuario, id_activo, tipo_operacion, cantidad, precio_unitario, pnl_realizado) "
                        + "VALUES (?, ?, ?, ?, ?, ?)",
                operacion.getIdUsuario(), operacion.getIdActivo(), operacion.getTipoOperacion(),
                operacion.getCantidad(), operacion.getPrecioUnitario(),
                operacion.getPnlRealizado())); // null en las compras
    }

    @Override
    public void eliminarTodas(Transaccion tx, int idUsuario) {
        actualizarFilas(tx, "Error al borrar el historial de operaciones.",
                "DELETE FROM operaciones_simuladas WHERE id_usuario = ?", idUsuario);
    }

    private OperacionSimulada mapear(ResultSet rs) throws SQLException {
        return new OperacionSimulada(
                rs.getInt("id_operacion"),
                rs.getInt("id_usuario"),
                rs.getInt("id_activo"),
                TipoOperacion.valueOf(rs.getString("tipo_operacion")),
                rs.getBigDecimal("cantidad"),
                rs.getBigDecimal("precio_unitario"),
                rs.getBigDecimal("pnl_realizado"),
                fechaHora(rs, "fecha_hora"));
    }
}
