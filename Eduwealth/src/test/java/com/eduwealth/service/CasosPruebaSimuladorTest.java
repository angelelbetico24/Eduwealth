package com.eduwealth.service;

import com.eduwealth.model.Activo;
import com.eduwealth.model.Divisa;
import com.eduwealth.model.Rol;
import com.eduwealth.model.TipoActivo;
import com.eduwealth.model.TipoOperacion;
import com.eduwealth.model.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proyecto III, bloque 2A: casos de prueba del Simulador (RN-01, RN-02) que no cubría
 * {@link SimuladorServiceTest}. Los identificadores CPxx son los de la tabla de casos de prueba
 * ({@code docs/entregables/parte3/casos-prueba.md}).
 */
class CasosPruebaSimuladorTest {

    private static final Divisa EUR = new Divisa(1, "EUR", "Euro", "€", new BigDecimal("1.0000"), null);
    private static final int SAN = 1;
    private static final int ACTIVO_INEXISTENTE = 999;
    private static final BigDecimal PRECIO_SAN = new BigDecimal("3.9800");

    private DaosEnMemoria.Usuarios usuarios;
    private DaosEnMemoria.Activos activos;
    private DaosEnMemoria.Posiciones posiciones;
    private DaosEnMemoria.Operaciones operaciones;
    private DaosEnMemoria.Transacciones transacciones;
    private SimuladorService simulador;

    @BeforeEach
    void preparar() {
        usuarios = new DaosEnMemoria.Usuarios();
        activos = new DaosEnMemoria.Activos()
                .con(new Activo(SAN, "SAN", "Banco Santander", TipoActivo.ACCION, PRECIO_SAN, EUR.getIdDivisa()));
        posiciones = new DaosEnMemoria.Posiciones();
        operaciones = new DaosEnMemoria.Operaciones();
        transacciones = new DaosEnMemoria.Transacciones();
        DivisaService divisas = new DivisaService(new DaosEnMemoria.Divisas().con(EUR));
        simulador = new SimuladorService(usuarios, activos, posiciones, operaciones, transacciones, divisas);
    }

    @Test
    @DisplayName("CP02 · Límite RN-01: una compra que cuesta exactamente el saldo se permite y lo deja a 0,00")
    void compraPorElSaldoExacto() {
        int id = usuarioConSaldo("39.80"); // 10 × 3,98 € = 39,80 €
        // La vista previa y la compra aplican la misma regla (bloque 3A: antes podían divergir)
        assertTrue(simulador.cotizar(TipoOperacion.COMPRA, activo(), EUR, EUR, new BigDecimal("10"),
                new BigDecimal("39.80"), BigDecimal.ZERO).permitida());

        ResultadoOperacion r = simulador.comprar(id, SAN, new BigDecimal("10"));

        assertEquals(new BigDecimal("39.80"), r.importeBase());
        assertEquals(new BigDecimal("0.00"), saldo(id));
        assertEquals(1, posiciones.listarPorUsuario(id).size());
        assertEquals(1, transacciones.confirmadas);
    }

    @Test
    @DisplayName("CP03 · Negativa RN-01: si falta un solo céntimo la compra se rechaza y no cambia nada")
    void compraQueSuperaElSaldoEnUnCentimo() {
        int id = usuarioConSaldo("39.79");

        ValidacionException e = assertThrows(ValidacionException.class,
                () -> simulador.comprar(id, SAN, new BigDecimal("10")));

        assertEquals("cantidad", e.getCampo());
        assertTrue(e.getMessage().startsWith("Saldo virtual insuficiente"));
        assertEquals(new BigDecimal("39.79"), saldo(id));
        assertTrue(posiciones.listarPorUsuario(id).isEmpty());
        assertTrue(operaciones.todas.isEmpty());
        assertEquals(0, transacciones.confirmadas);
    }

    @ParameterizedTest(name = "«{0}» se rechaza")
    @ValueSource(strings = {"", "   ", "abc", "0", "-3", "0,00001", "1,12345", "100000000", "100.000.000"})
    @DisplayName("CP04 · Límite: cantidades vacías, no numéricas, no positivas, con 5 decimales o por encima del máximo")
    void cantidadesNoValidas(String texto) {
        ValidacionException e = assertThrows(ValidacionException.class, () -> simulador.validarCantidad(texto));
        assertEquals("cantidad", e.getCampo());
    }

    @ParameterizedTest(name = "«{0}» se acepta")
    @ValueSource(strings = {"0,0001", "1", "99999999", "99.999.999"})
    @DisplayName("CP04 · Límite: el mínimo (4 decimales) y el máximo admitidos sí son válidos")
    void cantidadesEnLosLimitesValidos(String texto) {
        BigDecimal cantidad = simulador.validarCantidad(texto);
        assertTrue(cantidad.signum() > 0);
        assertTrue(cantidad.compareTo(SimuladorService.CANTIDAD_MAXIMA) <= 0);
    }

    @Test
    @DisplayName("CP08 · Negativa: comprar un activo que ya no está en el catálogo")
    void compraDeUnActivoInexistente() {
        int id = usuarioConSaldo("10000.00");

        ValidacionException e = assertThrows(ValidacionException.class,
                () -> simulador.comprar(id, ACTIVO_INEXISTENTE, BigDecimal.ONE));

        assertTrue(e.getMessage().contains("ya no existe en el catálogo"));
        assertEquals(new BigDecimal("10000.00"), saldo(id));
        assertTrue(operaciones.todas.isEmpty());
        assertEquals(0, transacciones.confirmadas);
    }

    @ParameterizedTest(name = "vender {0} títulos")
    @ValueSource(strings = {"-5", "0"})
    @DisplayName("CP17 · Datos manipulados: el servicio rechaza ventas con cantidad negativa o cero aunque no pasen por la UI")
    void ventaConCantidadNoPositiva(String cantidad) {
        int id = usuarioConSaldo("10000.00");
        simulador.comprar(id, SAN, new BigDecimal("10"));
        BigDecimal saldoTrasCompra = saldo(id);

        assertThrows(ValidacionException.class, () -> simulador.vender(id, SAN, new BigDecimal(cantidad)));

        assertEquals(saldoTrasCompra, saldo(id));
        assertEquals(0, new BigDecimal("10").compareTo(
                posiciones.listarPorUsuario(id).get(0).getCantidadTitulos()));
        assertEquals(1, operaciones.todas.size()); // solo la compra
    }

    @Test
    @DisplayName("CP18 · Límite: una compra de importe inferior a 0,01 se rechaza (importe mínimo)")
    void compraPorDebajoDelImporteMinimo() {
        int id = usuarioConSaldo("10000.00");

        // 0,0001 × 3,98 € = 0,000398 € → 0,00 € al redondear a céntimos
        ValidacionException e = assertThrows(ValidacionException.class,
                () -> simulador.comprar(id, SAN, new BigDecimal("0.0001")));

        assertEquals("El importe mínimo de una operación es 0,01.", e.getMessage());
        assertTrue(operaciones.todas.isEmpty());
    }

    private int usuarioConSaldo(String saldo) {
        return usuarios.insertar(new Usuario(0, "Ana", "ana@correo.com", "hash", Rol.USUARIO,
                new BigDecimal(saldo), EUR.getIdDivisa(), null));
    }

    private Activo activo() {
        return activos.porId.get(SAN);
    }

    private BigDecimal saldo(int id) {
        return usuarios.buscarPorId(id).orElseThrow().getSaldoFicticio();
    }
}
