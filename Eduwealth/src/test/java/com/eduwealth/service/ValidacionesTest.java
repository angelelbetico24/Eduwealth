package com.eduwealth.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Reglas compartidas por los servicios: valor aceptado, campo y mensaje exacto de cada error. */
class ValidacionesTest {

    private static final Validaciones.ReglaNumero REGLA = new Validaciones.ReglaNumero("El importe",
            "Introduce un importe.", " (por ejemplo 25)", 2, new BigDecimal("1000"));

    @Test
    void textos() {
        assertEquals("Ana", Validaciones.textoObligatorio("  Ana ", "c", "El dato", 3, "Vacío."));
        assertEquals("c | Vacío.", error(() -> Validaciones.textoObligatorio(" ", "c", "El dato", 3, "Vacío.")));
        assertEquals("c | El dato no puede superar los 3 caracteres.",
                error(() -> Validaciones.textoObligatorio("Anas", "c", "El dato", 3, "Vacío.")));
        assertNull(Validaciones.textoOpcional("  ", "c", "El dato", 3));
        assertNull(Validaciones.textoOpcional(null, "c", "El dato", 3));
        assertEquals("c | El dato no puede superar los 3 caracteres.",
                error(() -> Validaciones.textoOpcional("Anas", "c", "El dato", 3)));
    }

    @Test
    void datosDeLaCuenta() {
        assertEquals("nombre | Introduce tu nombre.", error(() -> Validaciones.nombreUsuario(null)));
        assertEquals("nombre | El nombre no puede superar los 100 caracteres.",
                error(() -> Validaciones.nombreUsuario("x".repeat(101))));
        assertEquals("nueva | La nueva contraseña debe tener al menos 8 caracteres.",
                error(() -> Validaciones.longitudPassword("1234567", "nueva", "La nueva contraseña")));
        assertDoesNotThrow(() -> Validaciones.longitudPassword("12345678", "nueva", "La nueva contraseña"));
        assertEquals("confirmacion | Las contraseñas no coinciden.",
                error(() -> Validaciones.confirmacionPassword("12345678", null)));
    }

    @Test
    void numeros() {
        assertEquals(new BigDecimal("12.5"), REGLA.leer(" 12,5 ", "c"));
        assertEquals(new BigDecimal("1000"), REGLA.leer("1.000", "c"));
        assertEquals("c | Introduce un importe.", error(() -> REGLA.leer("", "c")));
        assertEquals("c | El importe debe ser un número (por ejemplo 25).", error(() -> REGLA.leer("doce", "c")));
        assertEquals("c | El importe debe ser mayor que cero.", error(() -> REGLA.leer("0", "c")));
        assertEquals("c | El importe admite como máximo 2 decimales.", error(() -> REGLA.leer("1,999", "c")));
        assertEquals("c | El importe es demasiado grande.", error(() -> REGLA.leer("1.000,01", "c")));
    }

    private static String error(org.junit.jupiter.api.function.Executable accion) {
        ValidacionException e = assertThrows(ValidacionException.class, accion);
        return e.getCampo() + " | " + e.getMessage();
    }
}
