package com.eduwealth.dao.jdbc;

import com.eduwealth.dao.ActivoDAO;
import com.eduwealth.dao.Transaccion;
import com.eduwealth.model.Activo;
import com.eduwealth.model.TipoActivo;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class ActivoDAOJdbc extends BaseDAOJdbc implements ActivoDAO {

    private static final String SELECT_BASE = "SELECT id_activo, ticker, nombre, tipo_activo, precio_actual, "
            + "id_divisa, fecha_actualizacion FROM activos";
    private static final String ERROR_BUSCAR = "Error al buscar el activo.";

    @Override
    public List<Activo> listarTodos() {
        return listar("Error al listar los activos.", SELECT_BASE + " ORDER BY tipo_activo, ticker", this::mapear);
    }

    @Override
    public Optional<Activo> buscarPorId(int idActivo) {
        return buscarUno(ERROR_BUSCAR, SELECT_BASE + " WHERE id_activo = ?", this::mapear, idActivo);
    }

    @Override
    public Optional<Activo> buscarPorTicker(String ticker) {
        return buscarUno(ERROR_BUSCAR, SELECT_BASE + " WHERE ticker = ?", this::mapear, ticker);
    }

    @Override
    public List<Activo> bloquearTodos(Transaccion tx) {
        return listar(tx, "Error al leer los precios de los activos.",
                SELECT_BASE + " ORDER BY id_activo FOR UPDATE", this::mapear);
    }

    @Override
    public void actualizarPrecio(Transaccion tx, int idActivo, BigDecimal precio, LocalDateTime fecha) {
        actualizarFilas(tx, "Error al actualizar el precio del activo.",
                "UPDATE activos SET precio_actual = ?, fecha_actualizacion = ? WHERE id_activo = ?",
                precio, fecha, idActivo);
    }

    private Activo mapear(ResultSet rs) throws SQLException {
        return new Activo(
                rs.getInt("id_activo"),
                rs.getString("ticker"),
                rs.getString("nombre"),
                TipoActivo.valueOf(rs.getString("tipo_activo")),
                rs.getBigDecimal("precio_actual"),
                rs.getInt("id_divisa"),
                fechaHora(rs, "fecha_actualizacion"));
    }
}
