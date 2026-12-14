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
import java.util.Comparator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Proyecto III, CP19: prueba de integración del Simulador con los DAO JDBC reales y MariaDB/MySQL.
 * <p>
 * Comprueba lo que los tests con DAO en memoria no pueden: el SQL real, los bloqueos
 * {@code FOR UPDATE}, los tipos DECIMAL y la transacción JDBC.
 * <p>
 * <b>No es destructiva:</b> trabaja con la cuenta de capturas {@code angel@eduwealth.com} sobre una
 * única conexión en la que {@code commit()} no hace nada; al terminar cada prueba se hace
 * {@code rollback()} y se comprueba que el saldo guardado no ha cambiado. Si la base de datos no está
 * disponible o falta la cuenta, la prueba se marca como omitida en lugar de fallar.
 * <p>
 * Excluirla: {@code mvnw test -DexcludedGroups=integracion}.
 */
@Tag("integracion")
class SimuladorIntegracionTest {

    private static final String CUENTA_PRUEBAS = "angel@eduwealth.com";

    private final UsuarioDAOJdbc usuarioDAO = new UsuarioDAOJdbc();
    private final ActivoDAOJdbc activoDAO = new ActivoDAOJdbc();
    private final PosicionCarteraDAOJdbc posicionDAO = new PosicionCarteraDAOJdbc();

    private Connection real;
    private Connection sinCommit;
    private SimuladorService simulador;
    private Usuario angel;
    private BigDecimal saldoGuardado;

    @BeforeEach
    void preparar() throws SQLException {
        try {
            real = ConexionBD.obtenerConexion();
        } catch (RuntimeException e) {
            assumeTrue(false, "Base de datos no disponible: " + e.getMessage());
        }
        angel = usuarioDAO.buscarPorEmail(CUENTA_PRUEBAS).orElse(null);
        assumeTrue(angel != null, "Falta la cuenta de pruebas " + CUENTA_PRUEBAS);
        saldoGuardado = angel.getSaldoFicticio();

        real.setAutoCommit(false);
        sinCommit = conexionSinCommit(real);
        GestorTransacciones gestor = () -> new TransaccionJdbc(sinCommit);
        simulador = new SimuladorService(usuarioDAO, activoDAO, posicionDAO, new OperacionSimuladaDAOJdbc(),
                gestor, new DivisaService(new DivisaDAOJdbc()));
    }

    @AfterEach
    void deshacer() throws SQLException {
        if (real == null) {
            return;
        }
        real.rollback();
        real.setAutoCommit(true);
        real.close();
        if (angel != null) {
            // La cuenta queda exactamente como estaba
            assertEquals(saldoGuardado, usuarioDAO.buscarPorId(angel.getIdUsuario()).orElseThrow().getSaldoFicticio());
        }
    }

    @Test
    @DisplayName("CP19 · Compra y venta reales: el saldo, la cartera y el historial se guardan coherentes en la BD")
    void compraYVentaContraLaBaseDeDatos() throws SQLException {
        Activo activo = activoMasBarato();
        int id = angel.getIdUsuario();
        BigDecimal titulosAntes = titulos(id, activo.getIdActivo());
        int operacionesAntes = contarOperaciones(id);
        assumeTrue(saldoEnBD(id).compareTo(activo.getPrecioActual().multiply(new BigDecimal("2"))) > 0,
                "La cuenta de pruebas no tiene saldo para comprar");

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
     * Envuelve la conexión para que {@code commit()} y {@code close()} no hagan nada: así el servicio
     * «confirma» sus transacciones como siempre, pero todo se puede deshacer al final de la prueba.
     */
    private static Connection conexionSinCommit(Connection conexion) {
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[]{Connection.class},
                (proxy, metodo, args) -> {
                    switch (metodo.getName()) {
                        case "commit", "close" -> {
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
