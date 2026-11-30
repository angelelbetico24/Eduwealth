package com.eduwealth.dao.jdbc;

import com.eduwealth.dao.DivisaDAO;
import com.eduwealth.model.Divisa;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class DivisaDAOJdbc extends BaseDAOJdbc implements DivisaDAO {

    private static final String SELECT_BASE =
            "SELECT id_divisa, codigo, nombre, simbolo, tipo_cambio_base, fecha_actualizacion FROM divisas";
    private static final String ERROR_BUSCAR = "Error al buscar la divisa.";

    @Override
    public List<Divisa> listarTodas() {
        return listar("Error al listar las divisas.", SELECT_BASE + " ORDER BY id_divisa", this::mapear);
    }

    @Override
    public Optional<Divisa> buscarPorId(int idDivisa) {
        return buscarUno(ERROR_BUSCAR, SELECT_BASE + " WHERE id_divisa = ?", this::mapear, idDivisa);
    }

    @Override
    public Optional<Divisa> buscarPorCodigo(String codigo) {
        return buscarUno(ERROR_BUSCAR, SELECT_BASE + " WHERE codigo = ?", this::mapear, codigo);
    }

    @Override
    public void actualizarTipoCambio(int idDivisa, BigDecimal tipoCambio, LocalDateTime fecha) {
        actualizarFilas("Error al actualizar el tipo de cambio.",
                "UPDATE divisas SET tipo_cambio_base = ?, fecha_actualizacion = ? WHERE id_divisa = ?",
                tipoCambio, fecha, idDivisa);
    }

    private Divisa mapear(ResultSet rs) throws SQLException {
        return new Divisa(
                rs.getInt("id_divisa"),
                rs.getString("codigo"),
                rs.getString("nombre"),
                rs.getString("simbolo"),
                rs.getBigDecimal("tipo_cambio_base"),
                fechaHora(rs, "fecha_actualizacion"));
    }
}
