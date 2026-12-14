package com.eduwealth.service;

import com.eduwealth.model.CategoriaGasto;
import com.eduwealth.model.EstadoPresupuesto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proyecto III, bloque 2A: casos de prueba de Presupuestos (CU-10, CU-11, RN-03) que no cubría
 * {@link PresupuestoServiceTest}. Los identificadores CPxx son los de la tabla de casos de prueba.
 */
class CasosPruebaPresupuestosTest {

    private static final int USUARIO = 1;
    private static final LocalDate HOY = LocalDate.of(2026, 12, 14);
    private static final YearMonth DICIEMBRE = YearMonth.of(2026, 12);
    private static final CategoriaGasto OCIO = new CategoriaGasto(4, "Ocio y Restauración", null);

    private DaosEnMemoria.Gastos gastos;
    private DaosEnMemoria.Presupuestos presupuestos;
    private PresupuestoService servicio;

    @BeforeEach
    void preparar() {
        DaosEnMemoria.Categorias categorias = new DaosEnMemoria.Categorias().con(OCIO);
        gastos = new DaosEnMemoria.Gastos();
        presupuestos = new DaosEnMemoria.Presupuestos(gastos, categorias);
        servicio = new PresupuestoService(presupuestos, gastos, categorias, new DaosEnMemoria.Transacciones());
    }

    @ParameterizedTest(name = "gastar {0} € de 500 € → {1}")
    @CsvSource({
            "399.95, DENTRO_LIMITE", // 79,99 %
            "400.00, EN_ALERTA",     // 80 % exacto
            "499.95, EN_ALERTA",     // 99,99 %
            "500.00, EXCEDIDO",      // 100 % exacto
            "500.01, EXCEDIDO"
    })
    @DisplayName("CP09 · Límite RN-03: el estado cambia justo en el 80 % y en el 100 %")
    void fronterasDeLosUmbrales(String importe, EstadoPresupuesto esperado) {
        servicio.definirPresupuesto(USUARIO, OCIO, "500", DICIEMBRE);

        ResultadoGasto r = servicio.registrarGasto(USUARIO, OCIO, importe.replace('.', ','), HOY, null, HOY);

        assertEquals(esperado, r.categoria().estado());
        assertEquals(EstadoPresupuesto.DENTRO_LIMITE, r.estadoAnterior());
        assertEquals(esperado, servicio.resumenDelMes(USUARIO, DICIEMBRE).categorias().get(0).estado());
    }

    @ParameterizedTest(name = "límite «{0}» se rechaza")
    @ValueSource(strings = {"", "   ", "cien", "0", "-1", "1,999", "10000000000"})
    @DisplayName("CP12 · Límite: el límite de un presupuesto debe ser positivo, con 2 decimales y caber en DECIMAL(12,2)")
    void limitesNoValidos(String importe) {
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> servicio.definirPresupuesto(USUARIO, OCIO, importe, DICIEMBRE));

        assertEquals("limite", e.getCampo());
        assertTrue(servicio.resumenDelMes(USUARIO, DICIEMBRE).categorias().isEmpty());
    }

    @Test
    @DisplayName("CP12 · Límite: el máximo admitido (9.999.999.999,99) y el mínimo (0,01) sí se guardan")
    void limitesEnLosExtremosValidos() {
        servicio.definirPresupuesto(USUARIO, OCIO, "9.999.999.999,99", DICIEMBRE);
        assertEquals(new BigDecimal("9999999999.99"), limiteDeOcio());

        servicio.definirPresupuesto(USUARIO, OCIO, "0,01", DICIEMBRE);
        assertEquals(new BigDecimal("0.01"), limiteDeOcio());
    }

    @Test
    @DisplayName("CP12 · Negativa: sin categoría o sin mes no se define el presupuesto")
    void faltaLaCategoriaOElMes() {
        assertEquals("categoria", assertThrows(ValidacionException.class,
                () -> servicio.definirPresupuesto(USUARIO, null, "100", DICIEMBRE)).getCampo());
        assertEquals("mes", assertThrows(ValidacionException.class,
                () -> servicio.definirPresupuesto(USUARIO, OCIO, "100", null)).getCampo());
    }

    @Test
    @DisplayName("CP13 · Límite: un concepto de 150 caracteres y la fecha de hoy se aceptan")
    void conceptoYFechaEnElLimiteValido() {
        servicio.definirPresupuesto(USUARIO, OCIO, "500", DICIEMBRE);
        String concepto = "x".repeat(PresupuestoService.LONGITUD_MAXIMA_CONCEPTO);

        servicio.registrarGasto(USUARIO, OCIO, "10", HOY, concepto, HOY);

        assertEquals(1, gastos.todos.size());
        assertEquals(concepto, gastos.todos.get(0).getConcepto());
    }

    @Test
    @DisplayName("CP13 · Límite: 151 caracteres o la fecha de mañana se rechazan sin guardar el gasto")
    void conceptoYFechaJustoFueraDelLimite() {
        servicio.definirPresupuesto(USUARIO, OCIO, "500", DICIEMBRE);

        assertEquals("concepto", assertThrows(ValidacionException.class, () -> servicio.registrarGasto(
                USUARIO, OCIO, "10", HOY, "x".repeat(151), HOY)).getCampo());
        assertEquals("fecha", assertThrows(ValidacionException.class, () -> servicio.registrarGasto(
                USUARIO, OCIO, "10", HOY.plusDays(1), null, HOY)).getCampo());
        assertTrue(gastos.todos.isEmpty());
    }

    private BigDecimal limiteDeOcio() {
        return servicio.resumenDelMes(USUARIO, DICIEMBRE).categorias().get(0).limite();
    }
}
