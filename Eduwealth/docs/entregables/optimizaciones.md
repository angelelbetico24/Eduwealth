# Optimizaciones

Punto de partida (código «antes»): commit `f3918af`. Cada una se mide antes y después; si una no mejora, se documenta como descartada y se sustituye.

| # | Optimización | Estado |
|---|---|---|
| O1 | Reutilizar conexiones MySQL | Hecha (`96340f2`) |
| O2 | Resumen de presupuestos por rango de fechas | Hecha (`2deebb3`) |
| O3 | Corrección del test con menos consultas | Hecha (`979d8fc`) |

## O1 · Reutilizar las conexiones con MySQL (`PoolConexiones`)

### Código inicial

`ConexionBD` abría una conexión física en cada consulta, y se cerraba al terminar:

```java
public static Connection obtenerConexion() {
    Properties props = cargarConfig();
    try {
        return DriverManager.getConnection(
                props.getProperty("db.url"), props.getProperty("db.user"), props.getProperty("db.password"));
    } catch (SQLException e) { … }
}
```

### Problema

Abrir una conexión exige conectar por red, negociar el cifrado y autenticarse, y cuesta mucho más que las consultas de la aplicación, que son pequeñas. Solo el Panel Principal abría **8 conexiones** cada vez que se mostraba. Como las consultas se hacen en el hilo de la interfaz, ese tiempo se nota.

### Propuesta de la IA

Guardar las conexiones libres y reutilizarlas. `obtenerConexion()` presta una conexión cuyo `close()` la devuelve, así que los DAO y las transacciones no cambian. Gracias a R1 solo se tocan `ConexionBD` y el cierre de la aplicación en `MainApp`.

**Alternativas descartadas:**
- **HikariCP:** es la opción habitual en un servidor, pero añade dependencias y aquí la interfaz usa una o dos conexiones a la vez.
- **Una única conexión compartida:** una consulta suelta hecha con una transacción abierta (por ejemplo, al cambiar de divisa) entraría en esa misma transacción.
- **No comprobar la conexión al prestarla:** ahorra una ida y vuelta, pero tras un reinicio de MySQL el usuario vería un error.

### Cambios aplicados

- Se conservan como máximo 2 conexiones libres; las demás se cierran al devolverlas.
- Al **prestar** una conexión se comprueba que sigue viva (`isValid`); si no, se descarta y se abre otra.
- Al **devolverla** se deshace lo no confirmado y se restaura el autocommit. Si eso falla, se descarta.
- Cerrarla dos veces no la devuelve dos veces, y usarla después de cerrarla da error.
- Al salir de la aplicación se cierran las libres.

### Resultado

Mediana de 200 repeticiones tras calentamiento, en el equipo de desarrollo con MySQL local. Se ejecutó 3 veces; se muestra la mediana de las 3 ejecuciones y, entre paréntesis, el rango. Solo se miden las consultas, no el dibujo de la pantalla.

| Carga de datos | Conexiones antes | Conexiones después | Tiempo antes | Tiempo después | Mejora |
|---|---|---|---|---|---|
| Una consulta | 1 | 0 | 8,4 ms (6,3-8,9) | 0,65 ms (0,64-0,65) | ×13 |
| Panel Principal | 8 | 0 | 46,9 ms (34,7-49,7) | 3,1 ms (3,1-3,2) | ×15 |
| Simulador | 5 | 0 | 25,2 ms (20,2-26,3) | 1,4 ms (1,3-1,5) | ×19 |
| Educación | 6 | 0 | 28,6 ms (25,7-30,5) | 1,5 ms (1,4-1,6) | ×19 |
| Presupuestos | 3 | 0 | 15,1 ms (14,4-15,8) | 1,0 ms (1,0-1,1) | ×15 |

La **primera consulta** al arrancar no mejora (entre 0,4 y 0,55 s en ambos casos): hay que cargar el conector y abrir la primera conexión. Con un MySQL remoto las cifras serían distintas.

### Por qué es mejor

Desaparece el coste dominante de cada consulta, MySQL recibe muchas menos conexiones y el resto del código no cambia. El precio es una clase más y tener hasta 2 conexiones abiertas mientras la aplicación está en marcha.

### Comprobación

- 7 pruebas unitarias con conexiones falsas (reutilización, transacción sin confirmar, conexiones rotas, doble cierre, límite, errores originales).
- Contra MySQL: una conexión cortada por el servidor, libre o en uso, no impide la siguiente consulta; una transacción sin confirmar no deja filas bloqueadas; y el autocommit se restaura.
- El programa de R1 (todos los métodos de los DAO) y el de R3 (pantallas, incluida la caída de MySQL) dan una salida idéntica a la anterior.

---

## O2 · Resumen de presupuestos por rango de fechas

### Código inicial

La consulta de `PresupuestoDAOJdbc` que suma los gastos de cada presupuesto del mes:

```sql
LEFT JOIN gastos g ON g.id_usuario = p.id_usuario
                  AND g.id_categoria = p.id_categoria
                  AND MONTH(g.fecha) = p.mes AND YEAR(g.fecha) = p.anio
WHERE p.id_usuario = ? AND p.mes = ? AND p.anio = ?
```

### Problema

Al aplicar `MONTH()` y `YEAR()` a la columna, MySQL no puede acotar por fecha con el índice `idx_gastos_usuario_fecha (id_usuario, fecha)`. Elegía el índice de `id_categoria` y, para cada categoría, leía **todos los gastos de todos los usuarios y de todos los años**, y después descartaba casi todos. El tiempo crecía con el historial, aunque el mes tuviera pocos gastos. Es una consulta frecuente: se ejecuta en el Panel Principal, al mostrar los presupuestos y al registrar un gasto.

### Propuesta de la IA

Comparar la fecha con un rango, «desde el día 1, hasta antes del día 1 del mes siguiente», como ya hacía `GastoDAOJdbc.listarDelMes`.

**Alternativas descartadas:**
- **Índice (usuario, categoría, fecha):** se probó. Con 30.000 gastos y estadísticas actualizadas, MySQL dejaba de usar el rango de fechas y la consulta tardaba unos 4,0 ms, peor que los 0,8 ms del rango con el índice actual. Además, obliga a cambiar el esquema y cada gasto tiene que actualizar un índice más.
- **Guardar el total gastado en `presupuestos`:** lectura inmediata, pero duplica un dato que habría que mantener al añadir y borrar gastos o cambiar de divisa.
- **`BETWEEN` con el último día del mes:** equivale mientras `fecha` sea `DATE`, pero fallaría si pasara a tener hora.

### Cambios aplicados

```sql
                  AND g.fecha >= ? AND g.fecha < ?
```

```java
LocalDate inicio = LocalDate.of(anio, mes, 1);
return listar("Error al consultar los presupuestos.", SQL_RESUMEN_MES, …,
        inicio, inicio.plusMonths(1), idUsuario, mes, anio);
```

No cambian la tabla, los índices ni la interfaz del DAO.

### Resultado

`EXPLAIN` de la tabla `gastos`, con 30.000 gastos:

| | Antes | Después |
|---|---|---|
| Tipo de acceso (`type`) | `ref` | `range` |
| Índice (`key`) | `id_categoria` | `idx_gastos_usuario_fecha` |
| Filas estimadas (`rows`) | 6.080 **por categoría** | 378 en total |
| Filas leídas (`EXPLAIN ANALYZE`) | unas 30.000 (4.286 × 7 categorías) | 378 |

Tiempo de la consulta, mediana de 200 repeticiones tras calentamiento (3 ejecuciones; se muestra la mediana):

| Gastos en la tabla | Antes | Después | Mejora |
|---|---|---|---|
| 60 | 0,61 ms | 0,63 ms | ninguna |
| 1.200 | 1,12 ms | 0,44 ms | ×2,5 |
| 6.000 | 4,19 ms | 0,39 ms | ×11 |
| 30.000 | 20,0 ms | 0,83 ms | ×24 |

Datos de prueba: gastos repartidos en 5 años, el 80 % de un mismo usuario, 7 categorías con presupuesto. **Con los pocos gastos que hay hoy no se nota**; la mejora es que el tiempo deja de depender del historial de todos los usuarios.

### Por qué es mejor

El coste depende de los gastos del mes consultado, y no de todos los guardados, sin índices nuevos ni cambios de diseño.

### Comprobación

- Las mediciones se hicieron sobre **tablas temporales** de la sesión, copia de la estructura y los índices reales, sin escribir en los datos de la aplicación.
- Las dos consultas dan el mismo resultado en **62 meses** seguidos (incluidos cambios de año y febreros) con cada volumen de datos.
- El programa de R1, que incluye gastos del primer y del último día del mes, y el de R3 (pantallas) dan una salida idéntica. Pasan las 85 pruebas unitarias que había entonces.

---

## O3 · Corregir un test con menos consultas

### Código inicial

En `EducacionService`:

```java
public ResultadoTest corregirTest(…) {
    Leccion leccion = abrirLeccion(idUsuario, idLeccion);                      // lecciones y progreso
    List<Pregunta> preguntas = preguntasDelTest(idUsuario, idLeccion);         // llama otra vez a abrirLeccion
    …
    List<Leccion> lecciones = listarLecciones();                               // lecciones, tercera vez
    Set<Integer> aprobadasAntes = leccionesAprobadas(idUsuario);               // progreso, tercera vez
```

### Problema

Al enviar un test se cargaban **3 veces todas las lecciones**, con su contenido completo, y **3 veces el progreso** del usuario, antes de guardar. Los métodos eran correctos por separado, pero cada uno volvía a pedir lo que ya se había consultado.

### Propuesta de la IA

Que la comprobación de acceso (RN-08) devuelva también los datos que ha consultado, en un *record* privado, y reutilizarlos en la corrección.

**Alternativas descartadas:**
- **Una caché de lecciones en el servicio:** evitaría más consultas, pero habría que invalidarla cuando el administrador las edita, y el progreso podría quedar anticuado.
- **Quitar la segunda comprobación sin reutilizar los datos:** solo ahorra una de las dos repeticiones.
- **Consultar solo la lección abierta:** RN-08 necesita todas para saber qué niveles están completos.

### Cambios aplicados

```java
private record Acceso(Leccion leccion, List<Leccion> lecciones, Set<Integer> aprobadas) { }

public ResultadoTest corregirTest(…) {
    Acceso acceso = comprobarAcceso(idUsuario, idLeccion);   // lecciones y progreso, una vez
    List<Pregunta> preguntas = cargarPreguntas(idLeccion);
```

`abrirLeccion` y `preguntasDelTest` conservan su firma y **siguen comprobando el acceso** cuando los llama la pantalla.

### Resultado

| Consultas antes de guardar | Antes | Después |
|---|---|---|
| Lecciones | 3 | 1 |
| Progreso | 3 | 1 |
| Preguntas | 1 | 1 |
| **Total** | **7** | **3** |

Tiempo de `corregirTest` contra MySQL local: de **2,4 ms** (6 ejecuciones, entre 2,2 y 2,6) a **1,6 ms** (3 ejecuciones, entre 1,5 y 1,6): un **34 % menos**. Cada ejecución es la mediana de 300 repeticiones tras calentamiento, con O1 y O2 ya aplicadas en ambos casos. Se repite el mismo test aprobado, así que no incluye la escritura de una nota nueva.

Para el usuario la diferencia es imperceptible. Antes de O1, cada consulta evitada suponía además abrir una conexión. La ventaja crece con el número y el tamaño de las lecciones, o con un servidor remoto.

### Por qué es mejor

Menos de la mitad de las consultas, y toda la corrección se hace con los mismos datos: antes, si el administrador cambiaba una lección a mitad, cada paso podía ver una versión distinta. El nivel desbloqueado se sigue calculando con el progreso leído antes de guardar.

### Comprobación

- Prueba nueva que cuenta las consultas: con el código anterior fallaba (`[3, 3, 1]`) y ahora da `[1, 1, 1]`. Son 86 pruebas y todas pasan.
- 14 casos contra MySQL con una cuenta temporal (suspenso, aprobado, mejor nota, nivel bloqueado, niveles desbloqueados, lección inexistente, respuestas sin contestar): resultado idéntico antes y después.
- El programa de R3 (pantallas) da una salida idéntica.

---

## Otras decisiones de rendimiento

- `PanelService` ya cargaba divisas y activos una sola vez, y el resumen de presupuestos ya usaba una consulta en lugar de una por categoría. Son decisiones iniciales, sin un antes y un después.
