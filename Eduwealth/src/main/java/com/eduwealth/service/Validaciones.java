package com.eduwealth.service;

import com.eduwealth.util.Numeros;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

/**
 * Reglas de validación compartidas por los servicios. Todas lanzan {@link ValidacionException}
 * con el campo que debe marcar la interfaz y el mensaje para el usuario.
 */
final class Validaciones {

    static final int LONGITUD_MINIMA_PASSWORD = 8;
    /** BCrypt solo usa los primeros 72 bytes: lo que pase de ahí se ignoraría sin avisar. */
    static final int BYTES_MAXIMOS_PASSWORD = 72;
    private static final int LONGITUD_MAXIMA_NOMBRE = 100;

    private Validaciones() {
    }

    // ------------------------------------------------------------------ textos

    static boolean estaVacio(String texto) {
        return texto == null || texto.isBlank();
    }

    /** Texto obligatorio sin espacios alrededor. */
    static String textoObligatorio(String valor, String campo, String nombre, int maximo, String mensajeVacio) {
        if (estaVacio(valor)) {
            throw new ValidacionException(campo, mensajeVacio);
        }
        return limitar(valor.strip(), campo, nombre, maximo);
    }

    /** Texto opcional sin espacios alrededor; {@code null} si está vacío. */
    static String textoOpcional(String valor, String campo, String nombre, int maximo) {
        return estaVacio(valor) ? null : limitar(valor.strip(), campo, nombre, maximo);
    }

    private static String limitar(String texto, String campo, String nombre, int maximo) {
        if (texto.length() > maximo) {
            throw new ValidacionException(campo, nombre + " no puede superar los " + maximo + " caracteres.");
        }
        return texto;
    }

    // ------------------------------------------------------------------ datos de la cuenta

    static String nombreUsuario(String valor) {
        return textoObligatorio(valor, "nombre", "El nombre", LONGITUD_MAXIMA_NOMBRE, "Introduce tu nombre.");
    }

    static void longitudPassword(String password, String campo, String nombre) {
        if (password == null || password.length() < LONGITUD_MINIMA_PASSWORD) {
            throw new ValidacionException(campo,
                    nombre + " debe tener al menos " + LONGITUD_MINIMA_PASSWORD + " caracteres.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > BYTES_MAXIMOS_PASSWORD) {
            throw new ValidacionException(campo, nombre + " no puede superar los " + BYTES_MAXIMOS_PASSWORD
                    + " caracteres (las letras con acento y la ñ cuentan doble).");
        }
    }

    static void confirmacionPassword(String password, String confirmacion) {
        if (!password.equals(confirmacion)) {
            throw new ValidacionException("confirmacion", "Las contraseñas no coinciden.");
        }
    }

    // ------------------------------------------------------------------ números

    /**
     * Regla para un número positivo escrito por el usuario.
     *
     * @param nombre         cómo se llama el dato en los mensajes («El importe»)
     * @param mensajeVacio   mensaje si no se escribe nada
     * @param ejemplos       aclaración que se añade al error de formato; puede estar vacía
     * @param decimales      máximo de decimales significativos
     * @param maximo         valor máximo admitido
     */
    record ReglaNumero(String nombre, String mensajeVacio, String ejemplos, int decimales, BigDecimal maximo) {

        /** Número con sus decimales tal como se han escrito («1.000» son mil: ver {@link Numeros}). */
        BigDecimal leer(String texto, String campo) {
            if (estaVacio(texto)) {
                throw new ValidacionException(campo, mensajeVacio);
            }
            BigDecimal valor;
            try {
                valor = Numeros.leer(texto);
            } catch (NumberFormatException e) {
                throw new ValidacionException(campo, nombre + " debe ser un número" + ejemplos + ".");
            }
            if (valor.signum() <= 0) {
                throw new ValidacionException(campo, nombre + " debe ser mayor que cero.");
            }
            if (valor.stripTrailingZeros().scale() > decimales) {
                throw new ValidacionException(campo, nombre + " admite como máximo " + decimales + " decimales.");
            }
            if (valor.compareTo(maximo) > 0) {
                throw new ValidacionException(campo, nombre + " es demasiado grande.");
            }
            return valor;
        }
    }
}
