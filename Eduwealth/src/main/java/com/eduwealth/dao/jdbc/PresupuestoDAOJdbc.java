package com.eduwealth.dao.jdbc;

import com.eduwealth.dao.PresupuestoDAO;
import com.eduwealth.dao.Transaccion;
import com.eduwealth.model.Presupuesto;
import com.eduwealth.model.ResumenCategoria;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class PresupuestoDAOJdbc extends BaseDAOJdbc implements PresupuestoDAO {

    /**
     * Una sola consulta: cada presupuesto del mes con la suma de sus gastos del mismo mes
     * (LEFT JOIN para incluir categorías sin gastos todavía). Los gastos se acotan por rango de fechas,
     * [día 1, día 1 del mes siguiente), para aprovechar el índice (id_usuario, fecha).
     */
    private static final String SQL_RESUMEN_MES = """
            SELECT p.id_categoria, c.nombre, p.monto_limite, COALESCE(SUM(g.monto), 0) AS gastado
            FROM presupuestos p
            JOIN categorias_gastos c ON c.id_categoria = p.id_categoria
            LEFT JOIN gastos g ON g.id_usuario = p.id_usuario
                              AND g.id_categoria = p.id_categoria
                              AND g.fecha >= ? AND g.fecha < ?
            WHERE p.id_usuario = ? AND p.mes = ? AND p.anio = ?
            GROUP BY p.id_presupuesto, p.id_categoria, c.nombre, p.monto_limite
            ORDER BY c.nombre
            """;

    @Override
    public List<ResumenCategoria> listarResumenMes(int idUsuario, int mes, int anio) {
        LocalDate inicio = LocalDate.of(anio, mes, 1);
        return listar("Error al consultar los presupuestos.", SQL_RESUMEN_MES,
                rs -> new ResumenCategoria(
                        rs.getInt("id_categoria"),
                        rs.getString("nombre"),
                        rs.getBigDecimal("monto_limite"),
                        rs.getBigDecimal("gastado")),
                inicio, inicio.plusMonths(1), idUsuario, mes, anio);
    }

    @Override
    public void guardar(Transaccion tx, Presupuesto presupuesto) {
        // Una sola sentencia atómica: inserta o, si ya existe el UNIQUE (usuario, categoría, mes, año), actualiza.
        // VALUES(col) funciona en MySQL 8 y en MariaDB (XAMPP); el alias «AS nuevo» solo en MySQL 8.0.19+ (C-31).
        actualizarFilas(tx, "Error al guardar el presupuesto.",
                "INSERT INTO presupuestos (id_usuario, id_categoria, monto_limite, mes, anio) "
                        + "VALUES (?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE monto_limite = VALUES(monto_limite)",
                presupuesto.getIdUsuario(), presupuesto.getIdCategoria(), presupuesto.getMontoLimite(),
                presupuesto.getMes(), presupuesto.getAnio());
    }

    @Override
    public boolean eliminar(Transaccion tx, int idUsuario, int idCategoria, int mes, int anio) {
        return actualizarFilas(tx, "Error al eliminar el presupuesto.",
                "DELETE FROM presupuestos WHERE id_usuario = ? AND id_categoria = ? AND mes = ? AND anio = ?",
                idUsuario, idCategoria, mes, anio) > 0;
    }

    @Override
    public void convertirImportes(Transaccion tx, int idUsuario, BigDecimal factor) {
        // Mínimo 0,01: un importe muy pequeño no debe redondearse a 0 (lo impediría el CHECK > 0)
        actualizarFilas(tx, "Error al convertir los importes a la nueva divisa.",
                "UPDATE presupuestos SET monto_limite = GREATEST(ROUND(monto_limite * ?, 2), 0.01) "
                        + "WHERE id_usuario = ?",
                factor, idUsuario);
    }
}
