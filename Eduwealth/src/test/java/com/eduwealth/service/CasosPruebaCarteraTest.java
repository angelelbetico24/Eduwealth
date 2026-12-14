package com.eduwealth.service;

import com.eduwealth.model.Activo;
import com.eduwealth.model.Divisa;
import com.eduwealth.model.PosicionCartera;
import com.eduwealth.model.Rol;
import com.eduwealth.model.TipoActivo;
import com.eduwealth.model.TipoOperacion;
import com.eduwealth.model.Usuario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proyecto III, bloque 2C: pruebas añadidas tras el informe de JaCoCo. La cartera (CU-06), el
 * historial (CU-07) y parte de la vista previa de órdenes solo se ejecutaban con la cartera vacía.
 */
class CasosPruebaCarteraTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 14, 12, 0);
    private static final Divisa EUR = new Divisa(1, "EUR", "Euro", "€", new BigDecimal("1.0000"), null);
    private static final int AAPL = 1;
    private static final int SAN = 2;

    private final DaosEnMemoria.Usuarios usuarios = new DaosEnMemoria.Usuarios();
    private final DaosEnMemoria.Activos activos = new DaosEnMemoria.Activos()
            .con(new Activo(AAPL, "AAPL", "Apple Inc.", TipoActivo.ACCION, new BigDecimal("195.0000"), 2))
            .con(new Activo(SAN, "SAN", "Banco Santander", TipoActivo.ACCION, new BigDecimal("4.0000"), 1));

    private SimuladorService simuladorCon(Divisa usd) {
        return new SimuladorService(usuarios, activos, new DaosEnMemoria.Posiciones(),
                new DaosEnMemoria.Operaciones(), new DaosEnMemoria.Transacciones(),
                new DivisaService(new DaosEnMemoria.Divisas().con(EUR).con(usd)));
    }

    private static Divisa usd(LocalDateTime actualizada) {
        return new Divisa(2, "USD", "Dólar", "$", new BigDecimal("1.0850"), actualizada);
    }

    private int nuevoUsuario() {
        return usuarios.insertar(new Usuario(0, "Ana", "ana@correo.com", "hash", Rol.USUARIO,
                new BigDecimal("10000.00"), EUR.getIdDivisa(), null));
    }

    private void precio(int idActivo, String precio) {
        activos.porId.get(idActivo).setPrecioActual(new BigDecimal(precio));
    }

    @Test
    @DisplayName("CP21 · Cartera con dos divisas: P&L no realizado por posición y totales convertidos a la divisa base")
    void carteraConGananciasEnDosDivisas() {
        SimuladorService simulador = simuladorCon(usd(AHORA.minusDays(1)));
        int id = nuevoUsuario();
        simulador.comprar(id, SAN, new BigDecimal("10"));  // 40,00 €
        simulador.comprar(id, AAPL, new BigDecimal("10")); // 1.950 $ = 1.797,24 €
        precio(SAN, "5.0000");
        precio(AAPL, "217.0000");

        ResumenCartera r = simulador.resumenCartera(usuarios.porId.get(id), AHORA);

        PosicionDetalle san = detalle(r, "SAN");
        assertEquals(0, new BigDecimal("50").compareTo(san.valorActual()));
        assertEquals(0, new BigDecimal("10").compareTo(san.pnl()));
        assertEquals(new BigDecimal("25.00"), san.pnlPorcentaje());
        PosicionDetalle aapl = detalle(r, "AAPL");
        assertEquals(0, new BigDecimal("220").compareTo(aapl.pnl()));       // en dólares
        assertEquals(new BigDecimal("11.28"), aapl.pnlPorcentaje());          // 220 / 1.950

        // RN-04: 50 € + 2.170 $ / 1,085 = 2.050,00 €; P&L 10 € + 220 $ / 1,085 = 212,76 €
        assertEquals(new BigDecimal("2050.00"), r.valorCartera());
        assertEquals(new BigDecimal("212.76"), r.pnlNoRealizado());
        assertEquals(new BigDecimal("8162.76"), r.saldoDisponible());
        assertEquals(new BigDecimal("10212.76"), r.patrimonioTotal());
        assertEquals(new BigDecimal("212.76"), r.rentabilidad());
        assertEquals(new BigDecimal("2.13"), r.rentabilidadPorcentaje());
        assertFalse(r.tiposCambioDesactualizados());
    }

    @Test
    @DisplayName("CP21 · Pérdidas: el P&L y su porcentaje salen negativos y la rentabilidad baja")
    void carteraConPerdidas() {
        SimuladorService simulador = simuladorCon(usd(null));
        int id = nuevoUsuario();
        simulador.comprar(id, SAN, new BigDecimal("10"));
        precio(SAN, "3.0000");

        ResumenCartera r = simulador.resumenCartera(usuarios.porId.get(id), AHORA);

        assertEquals(new BigDecimal("-25.00"), detalle(r, "SAN").pnlPorcentaje());
        assertEquals(new BigDecimal("-10.00"), r.pnlNoRealizado());
        assertEquals(new BigDecimal("-0.10"), r.rentabilidadPorcentaje());
    }

    @Test
    @DisplayName("CP21 · C-08: se avisa del tipo de cambio desactualizado solo si hay posiciones en esa divisa")
    void avisoDeTipoDeCambioDesactualizado() {
        SimuladorService simulador = simuladorCon(usd(AHORA.minusDays(8)));
        int id = nuevoUsuario();
        simulador.comprar(id, SAN, BigDecimal.ONE);
        assertFalse(simulador.resumenCartera(usuarios.porId.get(id), AHORA).tiposCambioDesactualizados());

        simulador.comprar(id, AAPL, BigDecimal.ONE);
        assertTrue(simulador.resumenCartera(usuarios.porId.get(id), AHORA).tiposCambioDesactualizados());
    }

    @Test
    @DisplayName("CP21 · Una posición con coste cero no divide entre cero al calcular el porcentaje")
    void porcentajeConCosteCero() {
        PosicionCartera p = new PosicionCartera(1, 1, SAN, new BigDecimal("5"), BigDecimal.ZERO);
        assertEquals(BigDecimal.ZERO, p.calcularPorcentajePnL(new BigDecimal("4")));
    }

    @Test
    @DisplayName("CP22 · Historial: compra y venta con ticker, símbolo de la divisa y P&L realizado solo en la venta")
    void historialDeOperaciones() {
        SimuladorService simulador = simuladorCon(usd(null));
        int id = nuevoUsuario();
        simulador.comprar(id, SAN, new BigDecimal("10"));
        precio(SAN, "5.0000");
        simulador.vender(id, SAN, new BigDecimal("4"));

        List<OperacionDetalle> historial = simulador.historial(id);

        assertEquals(2, historial.size());
        OperacionDetalle compra = historial.stream().filter(o -> o.tipo() == TipoOperacion.COMPRA).findFirst().orElseThrow();
        OperacionDetalle venta = historial.stream().filter(o -> o.tipo() == TipoOperacion.VENTA).findFirst().orElseThrow();
        assertEquals("SAN", venta.ticker());
        assertEquals("€", venta.simbolo());
        assertNull(compra.pnlRealizado());
        assertEquals(0, new BigDecimal("4").compareTo(venta.pnlRealizado())); // (5 − 4) × 4
        assertTrue(simulador.historial(nuevoUsuario()).isEmpty());
    }

    @Test
    @DisplayName("CP23 · Vista previa: avisa de títulos insuficientes y del importe mínimo, pero permite vender un resto pequeño")
    void cotizacionDeVentas() {
        SimuladorService simulador = simuladorCon(usd(null));
        Activo san = activos.porId.get(SAN);
        BigDecimal saldo = new BigDecimal("100.00");

        Cotizacion demasiados = simulador.cotizar(TipoOperacion.VENTA, san, EUR, EUR,
                new BigDecimal("6"), saldo, new BigDecimal("5"));
        assertFalse(demasiados.permitida());
        assertEquals("Solo tienes 5 títulos de SAN.", demasiados.motivo());

        Cotizacion diminuta = simulador.cotizar(TipoOperacion.COMPRA, san, EUR, EUR,
                new BigDecimal("0.0001"), saldo, BigDecimal.ZERO);
        assertFalse(diminuta.permitida());

        // Vender todo lo que queda está permitido aunque valga menos de 0,01 (C-24)
        Cotizacion resto = simulador.cotizar(TipoOperacion.VENTA, san, EUR, EUR,
                new BigDecimal("0.0001"), saldo, new BigDecimal("0.0001"));
        assertTrue(resto.permitida());
    }

    private static PosicionDetalle detalle(ResumenCartera r, String ticker) {
        return r.posiciones().stream().filter(p -> p.activo().getTicker().equals(ticker)).findFirst().orElseThrow();
    }
}
