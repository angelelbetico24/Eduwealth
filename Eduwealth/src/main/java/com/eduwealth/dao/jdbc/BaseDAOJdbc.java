package com.eduwealth.dao.jdbc;

import com.eduwealth.dao.DataAccessException;
import com.eduwealth.dao.Transaccion;
import com.eduwealth.util.ConexionBD;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Código JDBC común de los DAO: conexión, parámetros, recorrido de resultados y conversión de
 * {@link SQLException} en {@link DataAccessException}. Cada DAO solo aporta su SQL, sus parámetros
 * y cómo se convierte una fila en un objeto.
 * <p>
 * Cada operación tiene dos versiones: con su propia conexión, o dentro de una {@link Transaccion}.
 */
abstract class BaseDAOJdbc {

    /** Convierte la fila actual del resultado en un objeto. */
    @FunctionalInterface
    protected interface Mapeador<T> {
        T mapear(ResultSet rs) throws SQLException;
    }

    /** Trabajo que se hace con una conexión abierta. */
    @FunctionalInterface
    private interface Trabajo<T> {
        T ejecutar(Connection con) throws SQLException;
    }

    // ------------------------------------------------------------------ consultas

    protected <T> List<T> listar(String mensajeError, String sql, Mapeador<T> mapeador, Object... parametros) {
        return conConexion(mensajeError, con -> consultar(con, sql, mapeador, parametros));
    }

    protected <T> List<T> listar(Transaccion tx, String mensajeError, String sql, Mapeador<T> mapeador,
                                 Object... parametros) {
        return enTransaccion(tx, mensajeError, con -> consultar(con, sql, mapeador, parametros));
    }

    /** Primera fila de la consulta, si existe. */
    protected <T> Optional<T> buscarUno(String mensajeError, String sql, Mapeador<T> mapeador, Object... parametros) {
        return listar(mensajeError, sql, mapeador, parametros).stream().findFirst();
    }

    protected <T> Optional<T> buscarUno(Transaccion tx, String mensajeError, String sql, Mapeador<T> mapeador,
                                        Object... parametros) {
        return listar(tx, mensajeError, sql, mapeador, parametros).stream().findFirst();
    }

    // ------------------------------------------------------------------ escritura

    /** UPDATE o DELETE: devuelve el número de filas afectadas. */
    protected int actualizarFilas(String mensajeError, String sql, Object... parametros) {
        return conConexion(mensajeError, con -> modificar(con, sql, parametros));
    }

    protected int actualizarFilas(Transaccion tx, String mensajeError, String sql, Object... parametros) {
        return enTransaccion(tx, mensajeError, con -> modificar(con, sql, parametros));
    }

    /** INSERT en una tabla con clave autogenerada: devuelve esa clave. */
    protected int insertarFila(String mensajeError, String sql, Object... parametros) {
        return conConexion(mensajeError, con -> insertar(con, sql, parametros));
    }

    protected int insertarFila(Transaccion tx, String mensajeError, String sql, Object... parametros) {
        return enTransaccion(tx, mensajeError, con -> insertar(con, sql, parametros));
    }

    // ------------------------------------------------------------------ lectura de columnas

    /** Columna DATETIME que puede ser NULL. */
    protected static LocalDateTime fechaHora(ResultSet rs, String columna) throws SQLException {
        Timestamp valor = rs.getTimestamp(columna);
        return valor != null ? valor.toLocalDateTime() : null;
    }

    // ------------------------------------------------------------------ JDBC

    private static <T> T conConexion(String mensajeError, Trabajo<T> trabajo) {
        try (Connection con = ConexionBD.obtenerConexion()) {
            return trabajo.ejecutar(con);
        } catch (SQLException e) {
            throw new DataAccessException(mensajeError, e);
        }
    }

    /** La conexión es de la transacción: no se cierra aquí. */
    private static <T> T enTransaccion(Transaccion tx, String mensajeError, Trabajo<T> trabajo) {
        try {
            return trabajo.ejecutar(TransaccionJdbc.conexion(tx));
        } catch (SQLException e) {
            throw new DataAccessException(mensajeError, e);
        }
    }

    private static <T> List<T> consultar(Connection con, String sql, Mapeador<T> mapeador, Object[] parametros)
            throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            asignar(ps, parametros);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> filas = new ArrayList<>();
                while (rs.next()) {
                    filas.add(mapeador.mapear(rs));
                }
                return filas;
            }
        }
    }

    private static int modificar(Connection con, String sql, Object[] parametros) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            asignar(ps, parametros);
            return ps.executeUpdate();
        }
    }

    private static int insertar(Connection con, String sql, Object[] parametros) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            asignar(ps, parametros);
            ps.executeUpdate();
            try (ResultSet claves = ps.getGeneratedKeys()) {
                if (!claves.next()) {
                    throw new SQLException("La inserción no devolvió la clave generada.");
                }
                return claves.getInt(1);
            }
        }
    }

    private static void asignar(PreparedStatement ps, Object[] parametros) throws SQLException {
        for (int i = 0; i < parametros.length; i++) {
            ps.setObject(i + 1, aJdbc(parametros[i]));
        }
    }

    /** Tipos de Java que se guardan con otro tipo en JDBC; el resto (y null) se envía tal cual. */
    private static Object aJdbc(Object valor) {
        if (valor instanceof LocalDateTime fechaHora) {
            return Timestamp.valueOf(fechaHora);
        }
        if (valor instanceof LocalDate fecha) {
            return Date.valueOf(fecha);
        }
        if (valor instanceof Enum<?> enumerado) {
            return enumerado.name();
        }
        return valor;
    }
}
