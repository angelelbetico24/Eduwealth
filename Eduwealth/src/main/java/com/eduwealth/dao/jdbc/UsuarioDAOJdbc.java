package com.eduwealth.dao.jdbc;

import com.eduwealth.dao.DataAccessException;
import com.eduwealth.dao.RegistroDuplicadoException;
import com.eduwealth.dao.Transaccion;
import com.eduwealth.dao.UsuarioDAO;
import com.eduwealth.model.Rol;
import com.eduwealth.model.Usuario;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.Optional;

public class UsuarioDAOJdbc extends BaseDAOJdbc implements UsuarioDAO {

    private static final String SELECT_BASE =
            "SELECT id_usuario, nombre, email, password_hash, rol, saldo_ficticio, capital_inicial, id_divisa_base, "
                    + "fecha_registro FROM usuarios";
    private static final String ERROR_BUSCAR = "Error al buscar el usuario.";

    @Override
    public Optional<Usuario> buscarPorId(int idUsuario) {
        return buscarUno(ERROR_BUSCAR, SELECT_BASE + " WHERE id_usuario = ?", this::mapear, idUsuario);
    }

    @Override
    public Optional<Usuario> buscarPorEmail(String email) {
        return buscarUno(ERROR_BUSCAR, SELECT_BASE + " WHERE email = ?", this::mapear, email);
    }

    @Override
    public boolean existeEmail(String email) {
        return buscarUno("Error al comprobar el correo electrónico.", "SELECT 1 FROM usuarios WHERE email = ?",
                rs -> true, email).isPresent();
    }

    @Override
    public int insertar(Usuario usuario) {
        try {
            usuario.setIdUsuario(insertarFila("Error al registrar el usuario.",
                    "INSERT INTO usuarios (nombre, email, password_hash, rol, saldo_ficticio, capital_inicial, "
                            + "id_divisa_base) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    usuario.getNombre(), usuario.getEmail(), usuario.getPasswordHash(), usuario.getRol(),
                    usuario.getSaldoFicticio(), usuario.getCapitalInicial(), usuario.getIdDivisaBase()));
            return usuario.getIdUsuario();
        } catch (DataAccessException e) {
            // Índice UNIQUE de email (caso límite 6.9.6): cubre también el registro simultáneo.
            if (e.getCause() instanceof SQLIntegrityConstraintViolationException causa) {
                throw new RegistroDuplicadoException("Ya existe un usuario con ese correo electrónico.", causa);
            }
            throw e;
        }
    }

    @Override
    public Optional<Usuario> bloquearPorId(Transaccion tx, int idUsuario) {
        return buscarUno(tx, "Error al leer el saldo del usuario.",
                SELECT_BASE + " WHERE id_usuario = ? FOR UPDATE", this::mapear, idUsuario);
    }

    @Override
    public void actualizarSaldo(Transaccion tx, int idUsuario, BigDecimal saldo) {
        actualizarFilas(tx, "Error al actualizar el saldo.",
                "UPDATE usuarios SET saldo_ficticio = ? WHERE id_usuario = ?", saldo, idUsuario);
    }

    @Override
    public void actualizarNombre(int idUsuario, String nombre) {
        actualizarFilas("Error al guardar el nombre.",
                "UPDATE usuarios SET nombre = ? WHERE id_usuario = ?", nombre, idUsuario);
    }

    @Override
    public void actualizarPassword(int idUsuario, String passwordHash) {
        actualizarFilas("Error al cambiar la contraseña.",
                "UPDATE usuarios SET password_hash = ? WHERE id_usuario = ?", passwordHash, idUsuario);
    }

    @Override
    public void actualizarCuenta(Transaccion tx, int idUsuario, int idDivisaBase, BigDecimal saldo,
                                 BigDecimal capitalInicial) {
        actualizarFilas(tx, "Error al actualizar la cuenta del simulador.",
                "UPDATE usuarios SET id_divisa_base = ?, saldo_ficticio = ?, capital_inicial = ? WHERE id_usuario = ?",
                idDivisaBase, saldo, capitalInicial, idUsuario);
    }

    private Usuario mapear(ResultSet rs) throws SQLException {
        return new Usuario(
                rs.getInt("id_usuario"),
                rs.getString("nombre"),
                rs.getString("email"),
                rs.getString("password_hash"),
                Rol.valueOf(rs.getString("rol")),
                rs.getBigDecimal("saldo_ficticio"),
                rs.getBigDecimal("capital_inicial"),
                rs.getInt("id_divisa_base"),
                fechaHora(rs, "fecha_registro"));
    }
}
