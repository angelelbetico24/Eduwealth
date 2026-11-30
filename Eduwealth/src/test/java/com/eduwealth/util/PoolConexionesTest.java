package com.eduwealth.util;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Reutilización de conexiones (optimización O1) con conexiones falsas. */
class PoolConexionesTest {

    /** Estado de una conexión falsa. */
    private static final class Falsa {
        boolean viva = true;
        boolean cerrada;
        boolean autocommit = true;
        boolean fallaRollback;
        int deshechas;
    }

    private final List<Falsa> abiertas = new ArrayList<>();
    private final PoolConexiones pool = new PoolConexiones(this::abrir, 2);

    private Connection abrir() {
        Falsa f = new Falsa();
        abiertas.add(f);
        return (Connection) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{Connection.class},
                (p, metodo, a) -> switch (metodo.getName()) {
                    case "isValid" -> f.viva && !f.cerrada;
                    case "isClosed" -> f.cerrada;
                    case "getAutoCommit" -> f.autocommit;
                    case "setAutoCommit" -> {
                        f.autocommit = (boolean) a[0];
                        yield null;
                    }
                    case "rollback" -> {
                        if (f.fallaRollback) {
                            throw new SQLException("rota");
                        }
                        f.deshechas++;
                        yield null;
                    }
                    case "close" -> {
                        f.cerrada = true;
                        yield null;
                    }
                    case "createStatement" -> throw new SQLException("error de MySQL");
                    default -> null;
                });
    }

    @Test
    void reutilizaLaConexionDevuelta() throws SQLException {
        for (int i = 0; i < 5; i++) {
            pool.obtener().close();
        }
        assertEquals(1, abiertas.size());
        assertFalse(abiertas.get(0).cerrada);
    }

    @Test
    void dosUsosALaVezTienenConexionesDistintas() throws SQLException {
        // Por ejemplo, una consulta suelta mientras hay una transacción abierta
        try (Connection a = pool.obtener(); Connection b = pool.obtener()) {
            assertEquals(2, abiertas.size());
        }
        pool.obtener().close();
        assertEquals(2, abiertas.size());
    }

    @Test
    void unaTransaccionSinConfirmarSeDeshaceAntesDeReutilizar() throws SQLException {
        Connection c = pool.obtener();
        c.setAutoCommit(false);
        c.close();

        assertEquals(1, abiertas.get(0).deshechas);
        assertTrue(abiertas.get(0).autocommit);
        assertTrue(pool.obtener().getAutoCommit());
        assertEquals(1, abiertas.size());
    }

    @Test
    void descartaLasConexionesRotas() throws SQLException {
        pool.obtener().close();
        abiertas.get(0).viva = false; // MySQL se ha reiniciado
        pool.obtener().close();
        assertEquals(2, abiertas.size());
        assertTrue(abiertas.get(0).cerrada);

        Connection c = pool.obtener();
        c.setAutoCommit(false);
        abiertas.get(1).fallaRollback = true; // no se sabe en qué estado queda
        c.close();
        assertTrue(abiertas.get(1).cerrada);
        pool.obtener();
        assertEquals(3, abiertas.size());
    }

    @Test
    void cerrarDosVecesNoLaPrestaDosVeces() throws SQLException {
        Connection c = pool.obtener();
        c.close();
        c.close();
        assertTrue(c.isClosed());
        assertThrows(SQLException.class, c::createStatement);

        pool.obtener();
        pool.obtener();
        assertEquals(2, abiertas.size());
    }

    @Test
    void conservaLosErroresOriginalesDeJdbc() throws SQLException {
        Connection c = pool.obtener();
        assertEquals("error de MySQL", assertThrows(SQLException.class, c::createStatement).getMessage());
    }

    @Test
    void limitaLasLibresYLasCierraAlSalir() throws SQLException {
        Connection a = pool.obtener();
        Connection b = pool.obtener();
        Connection c = pool.obtener();
        a.close();
        b.close();
        c.close(); // la tercera sobra
        assertEquals(1, abiertas.stream().filter(f -> f.cerrada).count());

        pool.cerrarLibres();
        assertTrue(abiertas.stream().allMatch(f -> f.cerrada));
    }
}
