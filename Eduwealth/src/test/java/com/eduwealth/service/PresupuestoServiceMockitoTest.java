package com.eduwealth.service;

import com.eduwealth.dao.CategoriaGastoDAO;
import com.eduwealth.dao.DataAccessException;
import com.eduwealth.dao.GastoDAO;
import com.eduwealth.dao.GestorTransacciones;
import com.eduwealth.dao.PresupuestoDAO;
import com.eduwealth.model.CategoriaGasto;
import com.eduwealth.model.EstadoPresupuesto;
import com.eduwealth.model.Gasto;
import com.eduwealth.model.ResumenCategoria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Proyecto III, bloque 2B. CP16: respuesta del servicio de presupuestos cuando el DAO devuelve
 * un resultado vacío o lanza una excepción.
 */
@ExtendWith(MockitoExtension.class)
class PresupuestoServiceMockitoTest {

    private static final int USUARIO = 1;
    private static final LocalDate HOY = LocalDate.of(2026, 12, 14);
    private static final CategoriaGasto OCIO = new CategoriaGasto(4, "Ocio y Restauración", null);

    @Mock private PresupuestoDAO presupuestoDAO;
    @Mock private GastoDAO gastoDAO;
    @Mock private CategoriaGastoDAO categoriaDAO;
    @Mock private GestorTransacciones transacciones;

    private PresupuestoService servicio;

    @BeforeEach
    void preparar() {
        servicio = new PresupuestoService(presupuestoDAO, gastoDAO, categoriaDAO, transacciones);
    }

    @Test
    @DisplayName("CP16 · Si el DAO no devuelve presupuesto para el mes, el gasto no llega a insertarse")
    void sinPresupuestoNoSeInserta() {
        when(presupuestoDAO.listarResumenMes(USUARIO, 12, 2026)).thenReturn(List.of());

        ValidacionException e = assertThrows(ValidacionException.class,
                () -> servicio.registrarGasto(USUARIO, OCIO, "20", HOY, null, HOY));

        assertEquals("categoria", e.getCampo());
        assertTrue(e.getMessage().contains("diciembre de 2026"));
        verify(gastoDAO, never()).insertar(any());
    }

    @Test
    @DisplayName("CP16 · Si la base de datos falla al insertar, la excepción se propaga y no se calcula un estado falso")
    void falloAlInsertarElGastoSePropaga() {
        when(presupuestoDAO.listarResumenMes(USUARIO, 12, 2026)).thenReturn(List.of(
                new ResumenCategoria(OCIO.getIdCategoria(), OCIO.getNombre(), new BigDecimal("100.00"),
                        new BigDecimal("70.00"))));
        when(gastoDAO.insertar(any(Gasto.class))).thenThrow(new DataAccessException("Error al guardar el gasto."));

        DataAccessException e = assertThrows(DataAccessException.class,
                () -> servicio.registrarGasto(USUARIO, OCIO, "20", HOY, null, HOY));

        assertEquals("Error al guardar el gasto.", e.getMessage());
    }

    @Test
    @DisplayName("CP16 · El gasto se envía al DAO normalizado y el nuevo estado se calcula sin volver a consultar")
    void gastoNormalizadoYEstadoEnMemoria() {
        when(presupuestoDAO.listarResumenMes(USUARIO, 12, 2026)).thenReturn(List.of(
                new ResumenCategoria(OCIO.getIdCategoria(), OCIO.getNombre(), new BigDecimal("100.00"),
                        new BigDecimal("70.00"))));

        ResultadoGasto r = servicio.registrarGasto(USUARIO, OCIO, " 15,5 ", HOY, "  Cine  ", HOY);

        ArgumentCaptor<Gasto> enviado = ArgumentCaptor.forClass(Gasto.class);
        verify(gastoDAO).insertar(enviado.capture());
        assertEquals(new BigDecimal("15.50"), enviado.getValue().getMonto());
        assertEquals("Cine", enviado.getValue().getConcepto());
        assertEquals(EstadoPresupuesto.EN_ALERTA, r.categoria().estado()); // 85,5 %
        assertEquals(EstadoPresupuesto.DENTRO_LIMITE, r.estadoAnterior());
        // Una sola consulta del resumen y ninguna transacción: el gasto es una única inserción
        verify(presupuestoDAO).listarResumenMes(USUARIO, 12, 2026);
        verifyNoInteractions(transacciones);
    }
}
