package com.eduwealth.util;

import com.eduwealth.dao.DataAccessException;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Proporciona conexiones JDBC a MySQL a partir de {@code db.properties}.
 * <p>
 * Las credenciales se leen del classpath ({@code src/main/resources/db.properties}),
 * un archivo excluido del repositorio. La plantilla es {@code db.properties.example}.
 * Las conexiones se reutilizan ({@link PoolConexiones}): el llamante debe cerrar siempre la suya
 * (try-with-resources) para que vuelva a estar disponible.
 */
public final class ConexionBD {

    private static final String ARCHIVO_CONFIG = "/db.properties";

    /** La interfaz usa una conexión o dos a la vez (una consulta con una transacción abierta). */
    private static final int CONEXIONES_LIBRES = 2;

    private static final PoolConexiones POOL = new PoolConexiones(ConexionBD::abrir, CONEXIONES_LIBRES);

    private static Properties config;

    private ConexionBD() {
    }

    public static Connection obtenerConexion() {
        try {
            return POOL.obtener();
        } catch (SQLException e) {
            throw new DataAccessException(
                    "No se pudo conectar con la base de datos. Comprueba que MySQL está en marcha "
                            + "y que los datos de db.properties son correctos.", e);
        }
    }

    /** Cierra las conexiones que no se están usando, al salir de la aplicación. */
    public static void cerrarLibres() {
        POOL.cerrarLibres();
    }

    private static Connection abrir() throws SQLException {
        Properties props = cargarConfig();
        return DriverManager.getConnection(
                props.getProperty("db.url"),
                props.getProperty("db.user"),
                props.getProperty("db.password"));
    }

    private static synchronized Properties cargarConfig() {
        if (config == null) {
            try (InputStream in = ConexionBD.class.getResourceAsStream(ARCHIVO_CONFIG)) {
                if (in == null) {
                    throw new DataAccessException(
                            "Falta src/main/resources/db.properties. Cópialo desde db.properties.example "
                                    + "y rellena tus credenciales.");
                }
                Properties props = new Properties();
                props.load(in);
                config = props;
            } catch (IOException e) {
                throw new DataAccessException("No se pudo leer db.properties.", e);
            }
        }
        return config;
    }
}
