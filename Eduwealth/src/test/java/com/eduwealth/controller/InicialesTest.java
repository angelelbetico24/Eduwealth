package com.eduwealth.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Proyecto III, bloque 3B (SpotBugs DM_CONVERT_CASE): las iniciales del menú lateral no deben
 * depender del idioma configurado en el sistema operativo.
 */
class InicialesTest {

    private final Locale original = Locale.getDefault();

    @AfterEach
    void restaurar() {
        Locale.setDefault(original);
    }

    @Test
    @DisplayName("Iniciales de nombre y primer apellido, con acentos")
    void inicialesEnEspanol() {
        assertEquals("ÁM", MainController.calcularIniciales("  ángel muñoz López "));
        assertEquals("D", MainController.calcularIniciales("demo"));
    }

    @Test
    @DisplayName("Con el sistema en turco, «isabel» sigue dando «I» y no «İ» (I con punto)")
    void noDependeDelIdiomaDelSistema() {
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
        assertEquals("IM", MainController.calcularIniciales("isabel martín"));
    }
}
