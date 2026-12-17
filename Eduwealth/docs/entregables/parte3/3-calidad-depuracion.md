# 3. Informe de calidad y depuración (bloque 3)

## 3.1 Detección y corrección de un error (bloque 3A)

Las pruebas no encontraron ningún defecto real en las reglas de negocio. Como permite el enunciado, se **introdujo un error de forma controlada** en una rama aparte (`error-controlado`), fusionada después con `--no-ff` para que el historial muestre el proceso completo:

```
*   b09000a Merge: error controlado de RN-01 detectado por CP02 y corregido (bloque 3A)
|\
| * 7c1792c fix(simulador): RN-01 permite comprar por el saldo exacto
| * 2d262c2 test(error-controlado): introducir un error de frontera en RN-01
|/
```

**Error introducido** (`SimuladorService.comprar`, un solo carácter): `>` pasa a ser `>=`. Es un error de frontera típico.

```java
// RN-01: el coste no puede superar el saldo disponible
if (coste.compareTo(usuario.getSaldoFicticio()) >= 0) {   // correcto: > 0
```

### 1. Reproducción

| Ejecución | Resultado |
|---|---|
| Pruebas antiguas del simulador (`SimuladorServiceTest`, 14) | **Todas pasan**: no lo detectan |
| Batería completa | **Falla CP02** `compraPorElSaldoExacto` |

### 2. Contexto y mensaje de error

```
[ERROR] CasosPruebaSimuladorTest.compraPorElSaldoExacto <<< ERROR!
com.eduwealth.service.ValidacionException: Saldo virtual insuficiente:
    la orden cuesta 39,80 € y dispones de 39,80 €.
    at com.eduwealth.service.SimuladorService.comprar(SimuladorService.java:192)
```

### 3. Análisis de la IA (sin modificar el código)

Se pidió a la IA que analizara las posibles causas antes de tocar nada. Planteó tres:

| Hipótesis | Comprobación | Resultado |
|---|---|---|
| El redondeo a céntimos (`aCentimos`, HALF_UP) deja el coste por encima del saldo | El mensaje muestra los dos importes iguales: 39,80 y 39,80 | Descartada |
| Diferencia de escala entre `39.80` y `39.8000` | `BigDecimal.compareTo` ignora la escala (`equals` no) | Descartada |
| El operador de la comparación de RN-01 | La pila apunta a la línea 192, el `throw` de esa rama; la condición usa `>=` | **Causa real** |

La IA señaló además un **efecto secundario**: la misma regla estaba **repetida** en `cotizar()`, la vista previa de la orden, con `>`. Con el error, la pantalla diría «operación permitida» y al pulsar Confirmar aparecería «saldo insuficiente».

### 4. Corrección propuesta y aplicada

Se restaura `>`. La IA propuso además dejar **la regla en un único método**, que usan la compra y la vista previa, para que no puedan volver a dar resultados distintos. Se aceptó.

```java
/** RN-01: el coste puede ser como mucho igual al saldo. La usan la vista previa y la compra. */
static boolean saldoSuficiente(BigDecimal coste, BigDecimal saldo) {
    return coste.compareTo(saldo) <= 0;
}
```

CP02 comprueba ahora también que la vista previa permite el saldo exacto.

### 5. Verificación

Se volvió a ejecutar la batería completa: 139 pruebas, 0 fallos (las 2 de integración, omitidas).

## 3.2 ¿Detectan errores las pruebas? Prueba de mutaciones

Para comprobar que las pruebas detectan comportamientos incorrectos, y no solo que pasan, se aplicaron **6 errores típicos más**, uno cada vez y sin hacer commit, con un script que restaura el archivo al terminar:

| Mutación | Pruebas que fallan | ¿Detectada? |
|---|---|---|
| M1 · RN-02: vender permite `>=` en lugar de `>` | `venderTodosLosTitulosEliminaLaPosicion`, `sePuedeVenderUnRestoDeValorInferiorAUnCentimo` | Sí |
| M2 · RN-03: alerta desde «más del 80 %» en lugar de «80 % o más» | `fronterasDeLosUmbrales` (CP09, nueva), `umbralesDePresupuestoSinHuecos` | Sí |
| M3 · CU-11: se aceptan gastos con fecha de mañana | `conceptoYFechaJustoFueraDelLimite` (CP13, nueva), `validaImporteFechaYConcepto` | Sí |
| M4 · RN-04: el coste no se convierte a la divisa base | `carteraConGananciasEnDosDivisas` (CP21, nueva), `comprarConvierte…` | Sí |
| M5 · C-05: al vender todo no se borra la posición | `venderTodosLosTitulosEliminaLaPosicion`, `sePuedeVenderUnResto…` | Sí |
| M6 · P&L %: se divide por el valor actual en lugar de por el coste | `carteraConGananciasEnDosDivisas`, `carteraConPerdidas` (CP21) | Sí, **solo con las pruebas nuevas** |

Resultado: **6 de 6 mutaciones detectadas**, sin contar la del apartado 3.1. M6 solo la detectan las pruebas añadidas tras el análisis de JaCoCo.

Con la base de datos en marcha se añadieron dos mutaciones en el **SQL** de los DAO, que las pruebas en memoria no pueden ver:

| Mutación | Pruebas unitarias del simulador | Prueba de integración CP19 |
|---|---|---|
| M7 · `UsuarioDAOJdbc.actualizarSaldo` no cambia el saldo | 14 de 14 pasan | **Falla**: «expected 9999.18 but was 10000.00» |
| M8 · `PosicionCarteraDAOJdbc.eliminar` no borra la posición | 14 de 14 pasan | **Falla**: «expected 0 but was -1» |

Las dos solo las detecta la prueba de integración, que es justo para lo que sirve.

## 3.3 Análisis estático con SpotBugs (bloque 3B)

Herramienta: **SpotBugs 4.10.5** (plugin de Maven), con esfuerzo máximo y umbral bajo para ver todos los avisos. Se ejecuta con `./mvnw compile spotbugs:spotbugs` (resultado en `target/spotbugsXml.xml`; `./mvnw spotbugs:gui` lo muestra en una ventana).

### Resultado inicial: 99 avisos

| Tipo | Nº | Categoría | Valoración |
|---|---|---|---|
| `UPM_UNCALLED_PRIVATE_METHOD` | 47 | Rendimiento | **Falso positivo** (ver H1) |
| `EI_EXPOSE_REP2` / `EI_EXPOSE_REP` | 33 + 14 | Código malicioso | Mayoría descartados; 3 corregidos (H3) |
| `EI_EXPOSE_STATIC_REP2` / `MS_EXPOSE_REP` | 2 + 1 | Código malicioso | Descartado (H6) |
| `DM_CONVERT_CASE` | 1 | Internacionalización | **Corregido** (H2) |
| `MC_OVERRIDABLE_METHOD_CALL_IN_CONSTRUCTOR` | 1 | Código malicioso | **Corregido** (H4) |

### Hallazgos analizados

**H1 · `UPM_UNCALLED_PRIVATE_METHOD` en los controladores (47): falso positivo.**
SpotBugs dice que hay métodos privados que nadie llama. Se comprobó uno a uno con un script: 38 son manejadores `@FXML` referenciados en los `.fxml` (`onAction="#confirmar"`) y 9 son `initialize()`. `FXMLLoader` los llama por reflexión, algo que el análisis del bytecode no puede ver. Si se borraran, la aplicación dejaría de funcionar. **Decisión:** se excluyen con un filtro limitado al paquete `controller` y a ese tipo de aviso (`spotbugs-exclude.xml`, commit `81306a6`), con la justificación escrita en el propio archivo.

**H2 · `DM_CONVERT_CASE` en `MainController.calcularIniciales`: problema real, corregido.**
`toUpperCase()` sin `Locale` usa el idioma del sistema operativo. Se **reprodujo con una prueba** antes de corregir: con el sistema en turco, las iniciales de «isabel martín» salían «İM» (I con punto) en lugar de «IM».
```java
.map(p -> p.substring(0, 1).toUpperCase())             // antes
.map(p -> p.substring(0, 1).toUpperCase(Locale.ROOT))  // después
```
Verificación: `InicialesTest` falla antes y pasa después (commit `d2c0f1a`).

**H3 · `EI_EXPOSE_REP2` en los records de resultados: real en 3 casos, corregido.**
`ResumenCartera` guardaba la lista de posiciones tal como la recibía, y `SimuladorService` le pasa un `ArrayList` **mutable**: quien recibiera el resumen podía alterar la cartera mostrada. Se aplicó lo mismo a `ResumenPresupuestos` y `ResultadoTest`. Corrección: copia inmutable en el constructor compacto (`posiciones = List.copyOf(posiciones)`).
Los otros avisos `EI_EXPOSE_*` se **descartan**:
- 18 son **DAO inyectados por constructor** en los servicios. Es la inyección de dependencias del diseño (apartado 6.11.2): el servicio debe compartir el DAO, no copiarlo.
- El resto son *records* de resultado que contienen entidades del modelo (`Activo`, `Divisa`, `Leccion`…). Copiarlas en cada consulta no aporta seguridad en una aplicación de escritorio de un solo proceso.

**H4 · `MC_OVERRIDABLE_METHOD_CALL_IN_CONSTRUCTOR` en `Broker`: corregido.**
El constructor llamaba a `setTiposActivo`, que una subclase podría redefinir y que se ejecutaría con el objeto a medio construir. Hoy nadie hereda de `Broker`, pero el arreglo es trivial: el método pasa a ser `final` (commit `80522e8`).

**H5 · Avisos que venían de clases compiladas antiguas.** La primera ejecución dio 104 avisos, entre ellos 5 `SIC_INNER_SHOULD_BE_STATIC_ANON` («clase anónima que podría ser estática»). Al repasar el informe con una compilación limpia (`mvnw clean`) esos 5 desaparecieron: correspondían a versiones antiguas de las celdas de JavaFX que seguían en `target/` aunque su código ya había cambiado. Las cifras de este apartado se han medido con compilación limpia. Es el mismo problema que alteraba la primera medición de JaCoCo. **Lección:** analizar siempre sobre una compilación limpia.

**H6 · `Sesion` y `Navegador` exponen objetos estáticos: descartado.** Es intencionado. `Sesion` guarda el usuario autenticado y los controladores actualizan su saldo después de comprar (`Sesion.getUsuario().setSaldoFicticio(…)`). Una copia defensiva rompería esa sincronización, y en una aplicación de escritorio de un único proceso no hay ningún límite de confianza que proteger.

### Resultado final

99 avisos → **44**: 47 falsos positivos excluidos con justificación, 2 tipos corregidos (H2 y H4) y 3 avisos menos por H3. Los 44 restantes son los descartados de H3 y H6, todos revisados. Tras las correcciones pasan las 144 pruebas.

## 3.4 Nota sobre el historial

El commit `7c1792c` (corrección del error controlado) incluyó por descuido también `SimuladorIntegracionTest.java`, la prueba de integración CP19, que no tiene relación con esa corrección. Se detectó después de fusionar la rama y no se reescribió el historial para no alterar el *merge*. La prueba en sí se describe en el apartado 1.3.
