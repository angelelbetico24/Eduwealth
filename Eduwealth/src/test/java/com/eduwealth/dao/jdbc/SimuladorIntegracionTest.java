package com.eduwealth.dao.jdbc;

import com.eduwealth.dao.GestorTransacciones;
import com.eduwealth.dao.Transaccion;
import com.eduwealth.model.Activo;
import com.eduwealth.model.PosicionCartera;
import com.eduwealth.model.TipoOperacion;
import com.eduwealth.model.Usuario;
import com.eduwealth.service.DivisaService;
import com.eduwealth.service.ResultadoOperacion;
import com.eduwealth.service.SimuladorService;
import com.eduwealth.service.ValidacionException;
import com.eduwealth.util.ConexionBD;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.util.Comparator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Proyecto III, CP19: prueba de integración del Simulador con los DAO JDBC reales y MariaDB/MySQL.
 * <p>
 * Comprueba lo que los tests con DAO en memoria no pueden: el SQL real, los bloqueos
 * {@code FOR UPDATE}, los tipos DECIMAL y la transacción JDBC.
 * <p>
 * <b>No es destructiva:</b> todo ocurre en una única conexión en la que {@code commit()} no hace nada.
 * Cada prueba crea su propia cuenta temporal dentro de esa transacción, compra y vende con ella y, al
 * terminar, se hace {@code rollback()} y se comprueba que la cuenta no ha quedado en la base de datos.
 * Así no depende de los datos que haya ni modifica ninguno. Si la base de datos no está disponible,
 * la prueba se marca como omitida en lugar de fallar.
 * <p>
 * Excluirla: {@code mvnw test -DexcludedGroups=integracion}.
 */
@Tag("integracion")
class SimuladorIntegracionTest {

    private static final String CUENTA_TEMPORAL = "prueba-integracion@eduwealth.test";
    private static final BigDecimal SALDO_INICIAL = new BigDecimal("10000.00");

    private final UsuarioDAOJdbc usuarioDAO = new UsuarioDAOJdbc();
    private final ActivoDAOJdbc activoDAO = new ActivoDAOJdbc();
    private final PosicionCarteraDAOJdbc posicionDAO = new PosicionCarteraDAOJdbc();

    private Connection real;
    private Connection sinCommit;
    private SimuladorService simulador;
    private Usuario angel; // cuenta temporal de la prueba
    private BigDecimal saldoGuardado;

    @BeforeEach
    void preparar() throws SQLException {
        try {
            real = ConexionBD.obtenerConexion();
        } catch (RuntimeException e) {
            assumeTrue(false, "Base de datos no disponible: " + e.getMessage());
        }
        real.setAutoCommit(false);
        sinCommit = conexionSinCommit(real);
        angel = crearCuentaTemporal();
        sinCommit.commit(); // la cuenta forma parte del estado «confirmado» de la prueba
        saldoGuardado = angel.getSaldoFicticio();
        GestorTransacciones gestor = () -> new TransaccionJdbc(sinCommit);
        simulador = new SimuladorService(usuarioDAO, activoDAO, posicionDAO, new OperacionSimuladaDAOJdbc(),
                gestor, new DivisaService(new DivisaDAOJdbc()));
    }

    @AfterEach
    void deshacer() throws SQLException {
        if (real == null) {
            return;
        }
        try {
            if (!real.getAutoCommit()) {
                real.rollback();
                real.setAutoCommit(true);
            }
        } finally {
            real.close();
        }
        // Nada de la prueba ha quedado guardado: ni la cuenta ni, por tanto, sus operaciones
        assertTrue(usuarioDAO.buscarPorEmail(CUENTA_TEMPORAL).isEmpty());
    }

    /** Inserta la cuenta en la conexión sin commit: solo existe durante la prueba. */
    private Usuario crearCuentaTemporal() throws SQLException {
        try (PreparedStatement ps = sinCommit.prepareStatement("INSERT INTO usuarios (nombre, email, password_hash, "
                + "rol, saldo_ficticio, capital_inicial, id_divisa_base) SELECT 'Prueba integración', ?, 'sin-login', "
                + "'USUARIO', ?, ?, id_divisa FROM divisas WHERE codigo = 'EUR'")) {
            ps.setString(1, CUENTA_TEMPORAL);
            ps.setBigDecimal(2, SALDO_INICIAL);
            ps.setBigDecimal(3, SALDO_INICIAL);
            assumeTrue(ps.executeUpdate() == 1, "La base de datos no tiene la divisa EUR");
        }
        try (PreparedStatement ps = sinCommit.prepareStatement("SELECT LAST_INSERT_ID()");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return usuarioDAO.bloquearPorId(lectura(), rs.getInt(1)).orElseThrow();
        }
    }

    @Test
    @DisplayName("CP19 · Compra y venta reales: el saldo, la cartera y el historial se guardan coherentes en la BD")
    void compraYVentaContraLaBaseDeDatos() throws SQLException {
        Activo activo = activoMasBarato();
        int id = angel.getIdUsuario();
        BigDecimal titulosAntes = titulos(id, activo.getIdActivo());
        int operacionesAntes = contarOperaciones(id);
        assertEquals(0, titulosAntes.signum());
        assertEquals(0, operacionesAntes);

        ResultadoOperacion compra = simulador.comprar(id, activo.getIdActivo(), BigDecimal.ONE);

        assertEquals(saldoGuardado.subtract(compra.importeBase()), saldoEnBD(id));
        assertEquals(0, titulosAntes.add(BigDecimal.ONE).compareTo(titulos(id, activo.getIdActivo())));
        assertEquals(operacionesAntes + 1, contarOperaciones(id));
        assertEquals(TipoOperacion.COMPRA.name(), ultimaOperacion(id));

        ResultadoOperacion venta = simulador.vender(id, activo.getIdActivo(), BigDecimal.ONE);

        // Mismo precio y mismo redondeo: la venta devuelve exactamente lo pagado
        assertEquals(compra.importeBase(), venta.importeBase());
        assertEquals(saldoGuardado, saldoEnBD(id));
        assertEquals(0, titulosAntes.compareTo(titulos(id, activo.getIdActivo())));
        assertEquals(operacionesAntes + 2, contarOperaciones(id));
        assertEquals(TipoOperacion.VENTA.name(), ultimaOperacion(id));
    }

    @Test
    @DisplayName("CP19 · RN-01 contra la BD: una compra sin saldo se rechaza y la transacción no deja rastro")
    void compraSinSaldoNoCambiaLaBaseDeDatos() throws SQLException {
        Activo activo = activoMasBarato();
        int id = angel.getIdUsuario();
        int operacionesAntes = contarOperaciones(id);
        BigDecimal titulosAntes = titulos(id, activo.getIdActivo());

        assertThrows(ValidacionException.class,
                () -> simulador.comprar(id, activo.getIdActivo(), new BigDecimal("99999999")));

        assertEquals(saldoGuardado, saldoEnBD(id));
        assertEquals(operacionesAntes, contarOperaciones(id));
        assertEquals(0, titulosAntes.compareTo(titulos(id, activo.getIdActivo())));
    }

    // ------------------------------------------------------------------ auxiliares

    private Activo activoMasBarato() {
        return activoDAO.listarTodos().stream()
                .min(Comparator.comparing(Activo::getPrecioActual))
                .orElseThrow();
    }

    /** Lecturas dentro de la misma conexión: ven los cambios aún no deshechos. */
    private Transaccion lectura() {
        return new TransaccionJdbc(sinCommit);
    }

    private BigDecimal saldoEnBD(int id) {
        return usuarioDAO.bloquearPorId(lectura(), id).orElseThrow().getSaldoFicticio();
    }

    private BigDecimal titulos(int id, int idActivo) {
        return posicionDAO.bloquear(lectura(), id, idActivo)
                .map(PosicionCartera::getCantidadTitulos)
                .orElse(BigDecimal.ZERO);
    }

    private int contarOperaciones(int id) throws SQLException {
        try (PreparedStatement ps = sinCommit.prepareStatement(
                "SELECT COUNT(*) FROM operaciones_simuladas WHERE id_usuario = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private String ultimaOperacion(int id) throws SQLException {
        try (PreparedStatement ps = sinCommit.prepareStatement("SELECT tipo_operacion FROM operaciones_simuladas "
                + "WHERE id_usuario = ? ORDER BY id_operacion DESC LIMIT 1")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getString(1);
            }
        }
    }

    /**
     * Envuelve la conexión para que el servicio trabaje como siempre pero nada llegue a guardarse:
     * {@code commit()} marca un punto de guardado (savepoint) en lugar de confirmar, y {@code rollback()}
     * vuelve al último punto, igual que un rollback real solo deshace lo no confirmado. Al final de la
     * prueba se deshace todo con un rollback de la conexión real.
     */
    private static Connection conexionSinCommit(Connection conexion) throws SQLException {
        Savepoint[] confirmado = {conexion.setSavepoint()};
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[]{Connection.class},
                (proxy, metodo, args) -> {
                    switch (metodo.getName()) {
                        case "commit" -> {
                            confirmado[0] = conexion.setSavepoint();
                            return null;
                        }
                        case "rollback" -> {
                            conexion.rollback(args == null ? confirmado[0] : (Savepoint) args[0]);
                            return null;
                        }
                        case "close" -> {
                            return null;
                        }
                        case "setAutoCommit" -> {
                            return null; // sigue en modo transaccional
                        }
                        default -> {
                            try {
                                return metodo.invoke(conexion, args);
                            } catch (InvocationTargetException e) {
                                throw e.getCause();
                            }
                        }
                    }
                });
    }
}
