package com.eduwealth.controller;

import com.eduwealth.dao.DataAccessException;
import com.eduwealth.model.Divisa;
import com.eduwealth.model.Usuario;
import com.eduwealth.service.AutenticacionService;
import com.eduwealth.service.FabricaServicios;
import com.eduwealth.service.ValidacionException;
import com.eduwealth.util.Navegador;
import com.eduwealth.util.Sesion;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

import java.util.List;
import java.util.Map;

/**
 * Pantalla de registro de usuario (CU-01). Tras registrarse, el usuario entra directamente.
 */
public class RegistroController {

    private final AutenticacionService autenticacion = FabricaServicios.autenticacion();

    @FXML
    private TextField campoNombre;
    @FXML
    private TextField campoEmail;
    @FXML
    private ComboBox<Divisa> comboDivisa;
    @FXML
    private PasswordField campoPassword;
    @FXML
    private PasswordField campoConfirmacion;
    @FXML
    private Label mensajeError;

    /** Relaciona el nombre de campo de {@link ValidacionException} con su control. */
    private Map<String, Node> controlesPorCampo;

    @FXML
    private void initialize() {
        controlesPorCampo = Map.of(
                "nombre", campoNombre,
                "email", campoEmail,
                "divisa", comboDivisa,
                "password", campoPassword,
                "confirmacion", campoConfirmacion);
        try {
            List<Divisa> divisas = FabricaServicios.divisas().listarDivisas();
            comboDivisa.getItems().setAll(divisas);
            divisas.stream().filter(d -> "EUR".equals(d.getCodigo())).findFirst()
                    .ifPresent(comboDivisa::setValue);
        } catch (DataAccessException e) {
            Vistas.mostrar(mensajeError, e.getMessage());
        }
    }

    @FXML
    private void registrar() {
        limpiarErrores();
        try {
            Usuario usuario = autenticacion.registrar(
                    campoNombre.getText(),
                    campoEmail.getText(),
                    campoPassword.getText(),
                    campoConfirmacion.getText(),
                    comboDivisa.getValue());
            Sesion.iniciar(usuario);
            Navegador.ir("main");
        } catch (ValidacionException e) {
            Vistas.mostrar(mensajeError, e.getMessage());
            Vistas.marcarError(e, controlesPorCampo);
        } catch (DataAccessException e) {
            Vistas.mostrar(mensajeError, e.getMessage());
        }
    }

    @FXML
    private void irALogin() {
        Navegador.ir("login");
    }

    private void limpiarErrores() {
        Vistas.ocultar(mensajeError);
        Vistas.quitarErrores(controlesPorCampo.values());
    }
}
