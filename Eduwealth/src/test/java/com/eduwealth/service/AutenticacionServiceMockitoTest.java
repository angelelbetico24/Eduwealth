package com.eduwealth.service;

import com.eduwealth.dao.UsuarioDAO;
import com.eduwealth.model.Divisa;
import com.eduwealth.model.Rol;
import com.eduwealth.model.Usuario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mindrot.jbcrypt.BCrypt;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Proyecto III, bloque 2B. CP20: inicio de sesión (CU-02) con el repositorio de usuarios simulado.
 * Se comprueba que el error no revela si el correo existe (enumeración de cuentas).
 */
@ExtendWith(MockitoExtension.class)
class AutenticacionServiceMockitoTest {

    private static final String CREDENCIALES_INCORRECTAS = "Correo electrónico o contraseña incorrectos.";

    @Mock private UsuarioDAO usuarioDAO;
    @InjectMocks private AutenticacionService servicio;

    private static Usuario ana() {
        return new Usuario(1, "Ana", "ana@correo.com", BCrypt.hashpw("secreta123", BCrypt.gensalt(4)),
                Rol.USUARIO, new BigDecimal("10000.00"), 1, null);
    }

    @Test
    @DisplayName("CP20 · Con la contraseña correcta devuelve el usuario y busca el correo normalizado")
    void loginCorrecto() {
        Usuario ana = ana();
        when(usuarioDAO.buscarPorEmail("ana@correo.com")).thenReturn(Optional.of(ana));

        assertSame(ana, servicio.iniciarSesion("  ANA@Correo.com ", "secreta123"));
        verify(usuarioDAO).buscarPorEmail("ana@correo.com");
    }

    @Test
    @DisplayName("CP20 · Contraseña incorrecta y correo inexistente dan exactamente el mismo mensaje")
    void mismoMensajeEnAmbosErrores() {
        when(usuarioDAO.buscarPorEmail("ana@correo.com")).thenReturn(Optional.of(ana()));
        when(usuarioDAO.buscarPorEmail("nadie@correo.com")).thenReturn(Optional.empty());

        String passwordMal = assertThrows(ValidacionException.class,
                () -> servicio.iniciarSesion("ana@correo.com", "otra")).getMessage();
        String correoNoExiste = assertThrows(ValidacionException.class,
                () -> servicio.iniciarSesion("nadie@correo.com", "secreta123")).getMessage();

        assertEquals(CREDENCIALES_INCORRECTAS, passwordMal);
        assertEquals(passwordMal, correoNoExiste);
    }

    @Test
    @DisplayName("CP20 · Con campos vacíos no se consulta la base de datos")
    void camposVaciosNoConsultanLaBD() {
        assertThrows(ValidacionException.class, () -> servicio.iniciarSesion("", "x"));
        assertThrows(ValidacionException.class, () -> servicio.iniciarSesion("ana@correo.com", "   "));
        assertThrows(ValidacionException.class, () -> servicio.iniciarSesion(null, null));
        verifyNoInteractions(usuarioDAO);
    }

    @Test
    @DisplayName("CP20 · El registro rechaza un correo duplicado sin llegar a insertar")
    void registroConCorreoDuplicado() {
        when(usuarioDAO.existeEmail(anyString())).thenReturn(true);

        ValidacionException e = assertThrows(ValidacionException.class, () -> servicio.registrar("Ana",
                "ana@correo.com", "secreta123", "secreta123",
                new Divisa(1, "EUR", "Euro", "€", BigDecimal.ONE, null)));

        assertEquals("email", e.getCampo());
        verify(usuarioDAO).existeEmail("ana@correo.com");
        verify(usuarioDAO, never()).insertar(any());
    }
}
