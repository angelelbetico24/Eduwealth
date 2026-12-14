package com.eduwealth.service;

import com.eduwealth.dao.ActivoDAO;
import com.eduwealth.dao.DataAccessException;
import com.eduwealth.dao.GestorTransacciones;
import com.eduwealth.dao.OperacionSimuladaDAO;
import com.eduwealth.dao.PosicionCarteraDAO;
import com.eduwealth.dao.Transaccion;
import com.eduwealth.dao.UsuarioDAO;
import com.eduwealth.model.Activo;
import com.eduwealth.model.Divisa;
import com.eduwealth.model.OperacionSimulada;
import com.eduwealth.model.PosicionCartera;
import com.eduwealth.model.Rol;
import com.eduwealth.model.TipoActivo;
import com.eduwealth.model.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Proyecto III, bloque 2B. CP15: la base de datos falla a mitad de una compra (E-02).
 * <p>
 * Aquí Mockito aporta lo que los DAO en memoria no pueden: provocar un fallo en un paso concreto
 * de la transacción y comprobar las interacciones (que no se confirma y que el saldo no se toca).
 * Las divisas no se simulan: {@link DivisaService} con un DAO en memoria es más sencillo y real.
 */
@ExtendWith(MockitoExtension.class)
class SimuladorServiceMockitoTest {

    private static final Divisa EUR = new Divisa(1, "EUR", "Euro", "€", new BigDecimal("1.0000"), null);
    private static final int ID_USUARIO = 7;
    private static final int SAN = 3;

    @Mock private UsuarioDAO usuarioDAO;
    @Mock private ActivoDAO activoDAO;
    @Mock private PosicionCarteraDAO posicionDAO;
    @Mock private OperacionSimuladaDAO operacionDAO;
    @Mock private GestorTransacciones gestor;
    @Mock private Transaccion tx;

    private SimuladorService simulador;

    @BeforeEach
    void preparar() {
        DivisaService divisas = new DivisaService(new DaosEnMemoria.Divisas().con(EUR));
        simulador = new SimuladorService(usuarioDAO, activoDAO, posicionDAO, operacionDAO, gestor, divisas);

        when(gestor.iniciar()).thenReturn(tx);
        when(usuarioDAO.bloquearPorId(tx, ID_USUARIO)).thenReturn(Optional.of(new Usuario(ID_USUARIO, "Ana",
                "ana@correo.com", "hash", Rol.USUARIO, new BigDecimal("1000.00"), EUR.getIdDivisa(), null)));
        when(activoDAO.buscarPorId(SAN)).thenReturn(Optional.of(
                new Activo(SAN, "SAN", "Banco Santander", TipoActivo.ACCION, new BigDecimal("4.0000"), 1)));
        when(posicionDAO.bloquear(tx, ID_USUARIO, SAN)).thenReturn(Optional.empty());
    }

    @Test
    @DisplayName("CP15 · Si falla el registro de la operación, no se actualiza el saldo ni se confirma la transacción")
    void falloAlRegistrarLaOperacionDeshaceLaCompra() {
        DataAccessException fallo = new DataAccessException("No se pudo guardar la operación.");
        doThrow(fallo).when(operacionDAO).insertar(any(Transaccion.class), any(OperacionSimulada.class));

        DataAccessException e = assertThrows(DataAccessException.class,
                () -> simulador.comprar(ID_USUARIO, SAN, new BigDecimal("10")));

        assertSame(fallo, e); // el error llega intacto al controlador, que muestra su mensaje
        verify(usuarioDAO, never()).actualizarSaldo(any(), anyInt(), any());
        verify(tx, never()).confirmar();
        verify(tx).close(); // al cerrar sin confirmar, TransaccionJdbc hace rollback
    }

    @Test
    @DisplayName("CP15 · Si falla la actualización del saldo (último paso), tampoco se confirma nada")
    void falloAlActualizarElSaldoDeshaceLaCompra() {
        doThrow(new DataAccessException("Conexión perdida"))
                .when(usuarioDAO).actualizarSaldo(any(Transaccion.class), anyInt(), any(BigDecimal.class));

        assertThrows(DataAccessException.class, () -> simulador.comprar(ID_USUARIO, SAN, new BigDecimal("10")));

        // La posición y la operación se escribieron dentro de la transacción, pero nunca se confirman
        verify(posicionDAO).insertar(any(Transaccion.class), any(PosicionCartera.class));
        verify(tx, never()).confirmar();
        verify(tx).close();
    }

    @Test
    @DisplayName("CP15 · En una compra correcta se confirma una sola vez y después de todas las escrituras")
    void compraCorrectaConfirmaAlFinal() {
        ResultadoOperacion r = simulador.comprar(ID_USUARIO, SAN, new BigDecimal("10"));

        assertEquals(new BigDecimal("960.00"), r.saldoRestante());
        InOrder orden = inOrder(posicionDAO, operacionDAO, usuarioDAO, tx);
        orden.verify(posicionDAO).insertar(any(Transaccion.class), any(PosicionCartera.class));
        orden.verify(operacionDAO).insertar(any(Transaccion.class), any(OperacionSimulada.class));
        orden.verify(usuarioDAO).actualizarSaldo(tx, ID_USUARIO, new BigDecimal("960.00"));
        orden.verify(tx).confirmar();
        orden.verify(tx).close();
    }
}
