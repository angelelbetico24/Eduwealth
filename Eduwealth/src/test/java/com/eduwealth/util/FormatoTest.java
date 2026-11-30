package com.eduwealth.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Números para campos editables: lo que se muestra debe poder volver a leerse igual. */
class FormatoTest {

    @Test
    void numeroSinCerosSobrantesYConComaDecimal() {
        assertEquals("0,5", Formato.numero(new BigDecimal("0.5000")));
        assertEquals("1000", Formato.numero(new BigDecimal("1000.0000")));
        assertEquals("0", Formato.numero(new BigDecimal("0.00")));
    }

    @Test
    void loQueSeMuestraSeVuelveALeerIgual() {
        for (String valor : new String[]{"0.5", "1000", "1.2345", "62500.1", "0.0001", "1.085"}) {
            BigDecimal n = new BigDecimal(valor);
            assertEquals(0, n.compareTo(Numeros.leer(Formato.numero(n))), valor);
        }
    }
}
