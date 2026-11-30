# Optimizaciones

Punto de partida (código «antes»): commit `f3918af`. Cada una se mide antes y después. **Todavía no hay ninguna medición**: si una no mejora, se documenta como descartada y se sustituye.

| # | Optimización | Estado |
|---|---|---|
| O1 | Reutilizar conexiones MySQL | Pendiente |
| O2 | Resumen de presupuestos por rango de fechas | Pendiente |
| O3 | Corrección del test con menos consultas | Pendiente |

## Notas

**O1:** `ConexionBD.obtenerConexion` abre una conexión física por consulta. Medir la carga del panel (`PanelService`). Al devolver una conexión hay que restaurar `autocommit`, deshacer lo pendiente y descartar las rotas.

**O2:** `PresupuestoDAOJdbc.SQL_RESUMEN_MES` filtra con `MONTH(g.fecha)` y `YEAR(g.fecha)`, lo que impide acotar por fecha con `idx_gastos_usuario_fecha`. Usar `fecha >= inicio AND fecha < inicio + 1 mes`, como `GastoDAOJdbc.listarDelMes`. Comparar con `EXPLAIN` y con volumen de datos (en una transacción que se deshace): con pocos gastos puede no notarse.

**O3:** `EducacionService.corregirTest` llama a `abrirLeccion` dos veces (la segunda dentro de `preguntasDelTest`) y vuelve a cargar lecciones y progreso: 3 cargas de cada uno antes de la transacción. Contar las consultas con los DAO en memoria.

**Alternativas:** cargas repetidas de divisas y activos (ya se cargan una vez en `PanelService`). El resumen de presupuestos ya usaba una sola consulta en lugar de una por categoría: es una buena decisión inicial, pero no hay un antes y un después.
