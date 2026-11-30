package com.eduwealth.dao.jdbc;

import com.eduwealth.dao.PosicionCarteraDAO;
import com.eduwealth.dao.Transaccion;
import com.eduwealth.model.PosicionCartera;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class PosicionCarteraDAOJdbc extends BaseDAOJdbc implements PosicionCarteraDAO {

    private static final String SELECT_BASE =
            "SELECT id_posicion, id_usuario, id_activo, cantidad_titulos, precio_medio_compra FROM posiciones_cartera";

    @Override
    public List<PosicionCartera> listarPorUsuario(int idUsuario) {
        return listar("Error al consultar la cartera.",
                SELECT_BASE + " WHERE id_usuario = ? ORDER BY id_posicion", this::mapear, idUsuario);
    }

    @Override
    public Optional<PosicionCartera> bloquear(Transaccion tx, int idUsuario, int idActivo) {
        return buscarUno(tx, "Error al consultar la posición.",
                SELECT_BASE + " WHERE id_usuario = ? AND id_activo = ? FOR UPDATE", this::mapear,
                idUsuario, idActivo);
    }

    @Override
    public void insertar(Transaccion tx, PosicionCartera posicion) {
        posicion.setIdPosicion(insertarFila(tx, "Error al añadir la posición a la cartera.",
                "INSERT INTO posiciones_cartera (id_usuario, id_activo, cantidad_titulos, precio_medio_compra) "
                        + "VALUES (?, ?, ?, ?)",
                posicion.getIdUsuario(), posicion.getIdActivo(), posicion.getCantidadTitulos(),
                posicion.getPrecioMedioCompra()));
    }

    @Override
    public void actualizar(Transaccion tx, PosicionCartera posicion) {
        actualizarFilas(tx, "Error al actualizar la posición.",
                "UPDATE posiciones_cartera SET cantidad_titulos = ?, precio_medio_compra = ? WHERE id_posicion = ?",
                posicion.getCantidadTitulos(), posicion.getPrecioMedioCompra(), posicion.getIdPosicion());
    }

    @Override
    public void eliminar(Transaccion tx, int idPosicion) {
        actualizarFilas(tx, "Error al cerrar la posición.",
                "DELETE FROM posiciones_cartera WHERE id_posicion = ?", idPosicion);
    }

    @Override
    public void eliminarTodas(Transaccion tx, int idUsuario) {
        actualizarFilas(tx, "Error al vaciar la cartera.",
                "DELETE FROM posiciones_cartera WHERE id_usuario = ?", idUsuario);
    }

    private PosicionCartera mapear(ResultSet rs) throws SQLException {
        return new PosicionCartera(
                rs.getInt("id_posicion"),
                rs.getInt("id_usuario"),
                rs.getInt("id_activo"),
                rs.getBigDecimal("cantidad_titulos"),
                rs.getBigDecimal("precio_medio_compra"));
    }
}
