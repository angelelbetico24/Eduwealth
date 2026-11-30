package com.eduwealth.controller;

import com.eduwealth.model.EstadoPresupuesto;
import com.eduwealth.service.ValidacionException;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Operaciones de interfaz que repiten los controladores: mensajes, campos con error, estilos y diálogos. */
final class Vistas {

    static final String EXITO = "mensaje-exito";
    static final String ERROR = "mensaje-error";
    static final String AVISO = "mensaje-aviso";

    private static final String CAMPO_ERROR = "campo-error";

    private Vistas() {
    }

    // ------------------------------------------------------------------ visibilidad y mensajes

    /** Muestra u oculta el nodo; oculto tampoco ocupa espacio. */
    static void visible(Node nodo, boolean visible) {
        nodo.setVisible(visible);
        nodo.setManaged(visible);
    }

    /** Muestra el texto con el estilo que ya tiene la etiqueta. */
    static void mostrar(Label etiqueta, String texto) {
        etiqueta.setText(texto);
        visible(etiqueta, true);
    }

    /** Muestra el texto con uno de los estilos {@link #EXITO}, {@link #ERROR} o {@link #AVISO}. */
    static void mostrar(Label etiqueta, String texto, String estilo) {
        cambiarEstilo(etiqueta, estilo, EXITO, ERROR, AVISO);
        mostrar(etiqueta, texto);
    }

    static void ocultar(Node nodo) {
        visible(nodo, false);
    }

    /** Sustituye en el nodo las clases de estilo indicadas por {@code nueva}. */
    static void cambiarEstilo(Node nodo, String nueva, String... posibles) {
        nodo.getStyleClass().removeAll(posibles);
        nodo.getStyleClass().add(nueva);
    }

    // ------------------------------------------------------------------ campos con error

    static void marcarError(Node campo) {
        if (!campo.getStyleClass().contains(CAMPO_ERROR)) {
            campo.getStyleClass().add(CAMPO_ERROR);
        }
    }

    /** Marca y enfoca el control del campo que indica la excepción, si lo hay. */
    static void marcarError(ValidacionException e, Map<String, ? extends Node> controles) {
        Node control = e.getCampo() == null ? null : controles.get(e.getCampo());
        if (control != null) {
            marcarError(control);
            control.requestFocus();
        }
    }

    static void quitarErrores(Node... campos) {
        quitarErrores(List.of(campos));
    }

    static void quitarErrores(Collection<? extends Node> campos) {
        campos.forEach(c -> c.getStyleClass().remove(CAMPO_ERROR));
    }

    // ------------------------------------------------------------------ diálogos

    /** Pide confirmación en la ventana de {@code origen}; devuelve si se ha aceptado. */
    static boolean confirmar(Node origen, String titulo, String cabecera, String texto, String accion) {
        return confirmar(origen, Alert.AlertType.CONFIRMATION, titulo, cabecera, texto, accion, "Cancelar");
    }

    static boolean confirmar(Node origen, Alert.AlertType tipo, String titulo, String cabecera, String texto,
                             String accion, String cancelar) {
        ButtonType aceptar = new ButtonType(accion, ButtonBar.ButtonData.OK_DONE);
        Alert alerta = alerta(origen, tipo, titulo, cabecera, texto);
        alerta.getButtonTypes().setAll(aceptar, new ButtonType(cancelar, ButtonBar.ButtonData.CANCEL_CLOSE));
        return alerta.showAndWait().orElse(null) == aceptar;
    }

    /** Aviso con un único botón. */
    static void avisar(Node origen, String titulo, String cabecera, String texto, String boton) {
        Alert alerta = alerta(origen, Alert.AlertType.WARNING, titulo, cabecera, texto);
        alerta.getButtonTypes().setAll(new ButtonType(boton, ButtonBar.ButtonData.OK_DONE));
        alerta.showAndWait();
    }

    private static Alert alerta(Node origen, Alert.AlertType tipo, String titulo, String cabecera, String texto) {
        Alert alerta = new Alert(tipo);
        alerta.setTitle(titulo);
        alerta.setHeaderText(cabecera);
        alerta.setContentText(texto);
        alerta.initOwner(origen.getScene().getWindow());
        alerta.getDialogPane().getStylesheets().addAll(origen.getScene().getStylesheets());
        return alerta;
    }

    // ------------------------------------------------------------------ textos y colores

    static String capitalizar(String texto) {
        return texto.isEmpty() ? texto : Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }

    /** Color de un estado de RN-03; azul si no hay presupuesto. */
    static String colorEstado(EstadoPresupuesto estado) {
        if (estado == null) {
            return "azul";
        }
        return switch (estado) {
            case DENTRO_LIMITE -> "verde";
            case EN_ALERTA -> "ambar";
            case EXCEDIDO -> "rojo";
        };
    }
}
