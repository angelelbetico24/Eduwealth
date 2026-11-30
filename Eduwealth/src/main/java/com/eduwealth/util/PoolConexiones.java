package com.eduwealth.util;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Guarda las conexiones libres para reutilizarlas: abrir una conexión con MySQL cuesta mucho más
 * que una consulta. Quien pide una conexión la usa y la cierra como siempre; al cerrarla vuelve aquí.
 * <p>
 * Una conexión nunca se presta con restos del uso anterior: al devolverla se deshace lo no confirmado
 * y se restaura el autocommit. Al prestarla se comprueba que sigue viva (MySQL puede haberse reiniciado).
 */
final class PoolConexiones {

    /** Abre una conexión nueva con la base de datos. */
    @FunctionalInterface
    interface Apertura {
        Connection abrir() throws SQLException;
    }

    /** Segundos de espera al comprobar si una conexión guardada sigue viva. */
    private static final int ESPERA_COMPROBACION = 2;

    private final Apertura apertura;
    private final int maximoLibres;
    private final Deque<Connection> libres = new ArrayDeque<>();

    /** @param maximoLibres conexiones que se conservan sin usar; las demás se cierran al devolverlas */
    PoolConexiones(Apertura apertura, int maximoLibres) {
        this.apertura = apertura;
        this.maximoLibres = maximoLibres;
    }

    /** Conexión libre que siga viva o, si no hay ninguna, una nueva. No hay límite de conexiones en uso. */
    Connection obtener() throws SQLException {
        Connection real;
        while ((real = tomarLibre()) != null) {
            if (real.isValid(ESPERA_COMPROBACION)) {
                return prestar(real);
            }
            cerrar(real);
        }
        return prestar(apertura.abrir());
    }

    /** Cierra las conexiones libres (al salir de la aplicación). */
    void cerrarLibres() {
        Connection real;
        while ((real = tomarLibre()) != null) {
            cerrar(real);
        }
    }

    private Connection tomarLibre() {
        synchronized (libres) {
            return libres.pollFirst();
        }
    }

    private void devolver(Connection real) {
        try {
            if (!real.isClosed() && !real.getAutoCommit()) {
                real.rollback();
                real.setAutoCommit(true);
            }
            if (!real.isClosed()) {
                synchronized (libres) {
                    if (libres.size() < maximoLibres) {
                        libres.addFirst(real);
                        return;
                    }
                }
            }
        } catch (SQLException e) {
            // No se puede garantizar su estado: se descarta
        }
        cerrar(real);
    }

    private static void cerrar(Connection real) {
        try {
            real.close();
        } catch (SQLException ignorada) {
            // La conexión se descarta: no hay nada más que hacer
        }
    }

    /** Envuelve la conexión real para que {@code close()} la devuelva al pool. */
    private Connection prestar(Connection real) {
        return (Connection) Proxy.newProxyInstance(PoolConexiones.class.getClassLoader(),
                new Class<?>[]{Connection.class}, new Prestamo(real));
    }

    private final class Prestamo implements java.lang.reflect.InvocationHandler {

        private final Connection real;
        private boolean devuelta;

        Prestamo(Connection real) {
            this.real = real;
        }

        @Override
        public Object invoke(Object proxy, Method metodo, Object[] argumentos) throws Throwable {
            switch (metodo.getName()) {
                case "close" -> {
                    if (!devuelta) { // cerrar dos veces no debe devolverla dos veces
                        devuelta = true;
                        devolver(real);
                    }
                    return null;
                }
                case "isClosed" -> {
                    return devuelta || real.isClosed();
                }
                default -> {
                    if (devuelta && metodo.getDeclaringClass() != Object.class) {
                        throw new SQLException("La conexión ya está cerrada.");
                    }
                    try {
                        return metodo.invoke(real, argumentos);
                    } catch (InvocationTargetException e) {
                        throw e.getCause(); // la SQLException original
                    }
                }
            }
        }
    }
}
