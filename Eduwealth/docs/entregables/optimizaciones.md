# Optimizaciones

Punto de partida (código «antes»): commit `f3918af`. Cada una se mide antes y después; si una no mejora, se documenta como descartada y se sustituye.

| # | Optimización | Estado |
|---|---|---|
| O1 | Reutilizar conexiones MySQL | Hecha |
| O2 | Resumen de presupuestos por rango de fechas | Pendiente |
| O3 | Corrección del test con menos consultas | Pendiente |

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

| Carga de datos | Conexiones nuevas antes | después | Tiempo antes | Tiempo después | Mejora |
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

## Notas para las siguientes

**O2:** `PresupuestoDAOJdbc.SQL_RESUMEN_MES` filtra con `MONTH(g.fecha)` y `YEAR(g.fecha)`, lo que impide acotar por fecha con `idx_gastos_usuario_fecha`. Usar `fecha >= inicio AND fecha < inicio + 1 mes`, como `GastoDAOJdbc.listarDelMes`. Comparar con `EXPLAIN` y con volumen de datos (en una transacción que se deshace): con pocos gastos puede no notarse.

**O3:** `EducacionService.corregirTest` llama a `abrirLeccion` dos veces (la segunda dentro de `preguntasDelTest`) y vuelve a cargar lecciones y progreso: 3 cargas de cada uno antes de la transacción. Contar las consultas con los DAO en memoria.

**Alternativas:** cargas repetidas de divisas y activos (ya se cargan una vez en `PanelService`). El resumen de presupuestos ya usaba una sola consulta en lugar de una por categoría: es una buena decisión inicial, pero no hay un antes y un después.
