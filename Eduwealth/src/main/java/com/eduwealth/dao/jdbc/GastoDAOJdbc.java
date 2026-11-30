package com.eduwealth.dao.jdbc;

import com.eduwealth.dao.GastoDAO;
import com.eduwealth.dao.Transaccion;
import com.eduwealth.model.Gasto;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public class GastoDAOJdbc extends BaseDAOJdbc implements GastoDAO {

    @Override
    public int insertar(Gasto gasto) {
        gasto.setIdGasto(insertarFila("Error al registrar el gasto.",
                "INSERT INTO gastos (id_usuario, id_categoria, monto, fecha, concepto) VALUES (?, ?, ?, ?, ?)",
                gasto.getIdUsuario(), gasto.getIdCategoria(), gasto.getMonto(), gasto.getFecha(),
                gasto.getConcepto())); // el concepto puede ser null
        return gasto.getIdGasto();
    }

    @Override
    public List<Gasto> listarDelMes(int idUsuario, int mes, int anio) {
        // Rango de fechas [día 1, día 1 del mes siguiente): aprovecha el índice (id_usuario, fecha)
        LocalDate inicio = LocalDate.of(anio, mes, 1);
        return listar("Error al consultar los gastos.",
                "SELECT id_gasto, id_usuario, id_categoria, monto, fecha, concepto FROM gastos "
                        + "WHERE id_usuario = ? AND fecha >= ? AND fecha < ? ORDER BY fecha DESC, id_gasto DESC",
                this::mapear, idUsuario, inicio, inicio.plusMonths(1));
    }

    @Override
    public boolean eliminar(int idGasto, int idUsuario) {
        return actualizarFilas("Error al eliminar el gasto.",
                "DELETE FROM gastos WHERE id_gasto = ? AND id_usuario = ?", idGasto, idUsuario) > 0;
    }

    @Override
    public void convertirImportes(Transaccion tx, int idUsuario, BigDecimal factor) {
        // Mínimo 0,01: un importe muy pequeño no debe redondearse a 0 (lo impediría el CHECK > 0)
        actualizarFilas(tx, "Error al convertir los importes a la nueva divisa.",
                "UPDATE gastos SET monto = GREATEST(ROUND(monto * ?, 2), 0.01) WHERE id_usuario = ?",
                factor, idUsuario);
    }

    private Gasto mapear(ResultSet rs) throws SQLException {
        return new Gasto(
                rs.getInt("id_gasto"),
                rs.getInt("id_usuario"),
                rs.getInt("id_categoria"),
                rs.getBigDecimal("monto"),
                rs.getDate("fecha").toLocalDate(),
                rs.getString("concepto"));
    }
}
