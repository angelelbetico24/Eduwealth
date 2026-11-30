package com.eduwealth.dao.jdbc;

import com.eduwealth.dao.BrokerDAO;
import com.eduwealth.model.Broker;
import com.eduwealth.model.Nivel;
import com.eduwealth.model.TipoActivo;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class BrokerDAOJdbc extends BaseDAOJdbc implements BrokerDAO {

    private static final String ERROR_GUARDAR = "Error al guardar el broker.";

    @Override
    public List<Broker> listarTodos() {
        return listar("Error al listar los brokers.",
                "SELECT id_broker, nombre, descripcion, comisiones_info, comision_minima, tipos_activo, "
                        + "nivel_recomendado, regulacion, url_referido FROM brokers ORDER BY nombre",
                this::mapear);
    }

    @Override
    public int insertar(Broker b) {
        b.setIdBroker(insertarFila(ERROR_GUARDAR,
                "INSERT INTO brokers (nombre, descripcion, comisiones_info, comision_minima, tipos_activo, "
                        + "nivel_recomendado, regulacion, url_referido) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                b.getNombre(), b.getDescripcion(), b.getComisionesInfo(), b.getComisionMinima(),
                unirTipos(b.getTiposActivo()), b.getNivelRecomendado(), b.getRegulacion(), b.getUrlReferido()));
        return b.getIdBroker();
    }

    @Override
    public void actualizar(Broker b) {
        actualizarFilas(ERROR_GUARDAR,
                "UPDATE brokers SET nombre = ?, descripcion = ?, comisiones_info = ?, comision_minima = ?, "
                        + "tipos_activo = ?, nivel_recomendado = ?, regulacion = ?, url_referido = ? "
                        + "WHERE id_broker = ?",
                b.getNombre(), b.getDescripcion(), b.getComisionesInfo(), b.getComisionMinima(),
                unirTipos(b.getTiposActivo()), b.getNivelRecomendado(), b.getRegulacion(), b.getUrlReferido(),
                b.getIdBroker());
    }

    @Override
    public boolean eliminar(int idBroker) {
        return actualizarFilas("Error al eliminar el broker.",
                "DELETE FROM brokers WHERE id_broker = ?", idBroker) > 0;
    }

    private Broker mapear(ResultSet rs) throws SQLException {
        return new Broker(
                rs.getInt("id_broker"),
                rs.getString("nombre"),
                rs.getString("descripcion"),
                rs.getString("comisiones_info"),
                rs.getBigDecimal("comision_minima"),
                separarTipos(rs.getString("tipos_activo")),
                Nivel.valueOf(rs.getString("nivel_recomendado")),
                rs.getString("regulacion"),
                rs.getString("url_referido"));
    }

    /** Columna SET de MySQL: valores separados por comas, por ejemplo ACCION,ETF. */
    private static String unirTipos(Set<TipoActivo> tipos) {
        return tipos.stream().map(Enum::name).collect(Collectors.joining(","));
    }

    /** Convierte el valor de una columna SET de MySQL ("ACCION,ETF") en un conjunto de enumerados. */
    private static Set<TipoActivo> separarTipos(String valor) {
        Set<TipoActivo> tipos = EnumSet.noneOf(TipoActivo.class);
        if (valor != null && !valor.isBlank()) {
            for (String tipo : valor.split(",")) {
                tipos.add(TipoActivo.valueOf(tipo.trim()));
            }
        }
        return tipos;
    }
}
