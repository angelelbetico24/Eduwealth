package com.eduwealth.service;

import com.eduwealth.model.Divisa;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proyecto III, bloque 4D (hallazgo de la auditoría): BCrypt solo tiene en cuenta los primeros
 * 72 bytes de la contraseña. Sin un máximo, dos contraseñas largas con el mismo principio serían
 * intercambiables y el usuario creería tener una contraseña más fuerte de la que tiene.
 */
class SeguridadPasswordTest {

    private static final Divisa EUR = new Divisa(1, "EUR", "Euro", "€", BigDecimal.ONE, null);
    private static final String PRINCIPIO = "a".repeat(72);

    private final DaosEnMemoria.Usuarios usuarios = new DaosEnMemoria.Usuarios();
    private final AutenticacionService servicio = new AutenticacionService(usuarios);

    @Test
    @DisplayName("Se rechaza una contraseña de más de 72 bytes, que BCrypt truncaría")
    void contrasenaDemasiadoLarga() {
        String larga = PRINCIPIO + "1";

        ValidacionException e = assertThrows(ValidacionException.class,
                () -> servicio.registrar("Ana", "ana@correo.com", larga, larga, EUR));

        assertEquals("password", e.getCampo());
        assertTrue(usuarios.porId.isEmpty());
    }

    @Test
    @DisplayName("Los caracteres con acento cuentan como 2 bytes: 37 «ñ» (74 bytes) ya no caben")
    void cuentaBytesNoCaracteres() {
        String enes = "ñ".repeat(37);
        assertThrows(ValidacionException.class,
                () -> servicio.registrar("Ana", "ana@correo.com", enes, enes, EUR));
    }

    @Test
    @DisplayName("Exactamente 72 bytes sigue siendo válido y permite iniciar sesión")
    void setentaYDosBytesEsValido() {
        assertDoesNotThrow(() -> servicio.registrar("Ana", "ana@correo.com", PRINCIPIO, PRINCIPIO, EUR));
        assertDoesNotThrow(() -> servicio.iniciarSesion("ana@correo.com", PRINCIPIO));
    }
}
