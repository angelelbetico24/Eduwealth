# 1. Estrategia y casos de prueba (bloques 1 y 2)

## 1.1 Funcionalidades elegidas

| Funcionalidad | Por qué | Reglas que se comprueban |
|---|---|---|
| **Simulador de inversiones** (CU-04 compra, CU-05 venta, CU-06 cartera, CU-07 historial) | Es el núcleo de la aplicación y mueve dinero: un error deja mal el saldo o la cartera | RN-01 (compra ≤ saldo), RN-02 (venta ≤ títulos), RN-04 (conversión a la divisa base), importe mínimo 0,01, C-05 (vender todo borra la posición), transacción atómica (6.9.5) |
| **Presupuestos** (CU-10 definir límite, CU-11 registrar gasto) | Tiene umbrales con fronteras exactas (80 % y 100 %), justo donde suelen esconderse los errores | RN-03 (dentro / en alerta / excedido), C-09 (sin presupuesto no hay gasto), C-27 (no quitar un límite con gastos), validación de importe, fecha y concepto |

Se añade el **inicio de sesión** (CU-02) para las pruebas con Mockito, porque permite aislar el repositorio de usuarios.

## 1.2 Casos de prueba

Columna «Origen»: **Base** son los casos sacados directamente de las reglas de negocio. **IA** son los casos adicionales que propuso la IA por si se habían pasado por alto; el autor los revisó y **los aceptó todos**. **JaCoCo** son los que se añadieron después de analizar la cobertura (apartado 2).

| ID | Funcionalidad | Tipo | Entrada / situación | Resultado esperado | Origen | Prueba |
|---|---|---|---|---|---|---|
| CP01 | Compra | Positiva | 10 AAPL (USD) con saldo suficiente | Saldo − coste convertido a € (RN-04), posición creada, operación registrada | Base | `SimuladorServiceTest.comprarConvierte…` (existente) |
| CP02 | Compra | Límite | Coste **igual** al saldo (39,80 € con 39,80 €) | Se permite; saldo 0,00. La vista previa también lo permite | Base | `CasosPruebaSimuladorTest.compraPorElSaldoExacto` |
| CP03 | Compra | Negativa | Falta **un céntimo** (39,80 € con 39,79 €) | Rechazo por RN-01; no cambia saldo, cartera ni historial | Base | `CasosPruebaSimuladorTest.compraQueSuperaElSaldoEnUnCentimo` |
| CP04 | Compra | Límite | Cantidad vacía, «abc», 0, −3, 5 decimales, 100.000.000 · y los válidos 0,0001 y 99.999.999 | Se rechazan marcando el campo `cantidad` · los válidos se aceptan | Base | `CasosPruebaSimuladorTest.cantidadesNoValidas` / `…EnLosLimitesValidos` (13 casos parametrizados) |
| CP05 | Venta | Positiva | Venta parcial con beneficio | P&L realizado correcto; el precio medio no cambia | Base | `SimuladorServiceTest.ventaParcial…` (existente) |
| CP06 | Venta | Límite | Vender exactamente todos los títulos | Se borra la posición (C-05) | Base | `SimuladorServiceTest.venderTodos…` (existente) |
| CP07 | Venta | Negativa | Vender más títulos de los que se tienen | Rechazo por RN-02 | Base | `SimuladorServiceTest.noSePuedenVenderMas…` (existente) |
| CP08 | Compra | Negativa | Activo que ya no existe en el catálogo | «Ya no existe en el catálogo»; nada cambia | Base | `CasosPruebaSimuladorTest.compraDeUnActivoInexistente` |
| CP09 | Gasto | Límite | 79,99 % · 80 % · 99,99 % · 100 % · 100,002 % de 500 € | Dentro · En alerta · En alerta · Excedido · Excedido | Base | `CasosPruebaPresupuestosTest.fronterasDeLosUmbrales` (5 casos) |
| CP10 | Gasto | Negativa | Categoría sin presupuesto ese mes | Rechazo; el gasto no se guarda (C-09) | Base | `PresupuestoServiceTest.noSeAnotanGastos…` (existente) |
| CP11 | Presupuesto | Duplicado | Definir dos veces el límite de la misma categoría y mes | Se actualiza el límite, sin duplicar | Base | `PresupuestoServiceTest.definirDosVeces…` (existente) |
| CP12 | Presupuesto | Límite | Límite vacío, «cien», 0, −1, 3 decimales, 10.000.000.000 · sin categoría o sin mes · y los válidos 0,01 y 9.999.999.999,99 | Rechazo (campo `limite`, `categoria` o `mes`) · los válidos se guardan | Base | `CasosPruebaPresupuestosTest.limitesNoValidos` y otros 2 |
| CP13 | Gasto | Límite | Concepto de 150 / 151 caracteres; fecha de hoy / de mañana | 150 y hoy se aceptan; 151 y mañana se rechazan | Base | `CasosPruebaPresupuestosTest.conceptoYFecha…` (2 pruebas) |
| CP14 | Presupuesto | Negativa | Quitar el límite de una categoría con gastos | Rechazo (C-27) | Base | `PresupuestoServiceTest.noSeQuitaElLimite…` (existente) |
| CP15 | Compra | Excepcional | La BD falla a mitad de la compra (al registrar la operación o al actualizar el saldo) | No se confirma la transacción ni se toca el saldo; el error llega intacto (E-02) | IA | `SimuladorServiceMockitoTest` (3 pruebas, **Mockito**) |
| CP16 | Gasto | Excepcional | El DAO de presupuestos devuelve una lista vacía o lanza una excepción | Rechazo sin insertar; la excepción se propaga sin calcular un estado falso | IA | `PresupuestoServiceMockitoTest` (3 pruebas, **Mockito**) |
| CP17 | Venta | Negativa | Cantidad −5 o 0 llamando directamente al servicio, sin pasar por la interfaz (dato manipulado) | Rechazo; saldo y cartera sin cambios | IA | `CasosPruebaSimuladorTest.ventaConCantidadNoPositiva` |
| CP18 | Compra | Límite | 0,0001 títulos de 3,98 € (importe < 0,01) | «El importe mínimo de una operación es 0,01» | IA | `CasosPruebaSimuladorTest.compraPorDebajoDelImporteMinimo` |
| CP19 | Compra y venta | Integración | Compra y venta reales contra MariaDB con la cuenta de pruebas | Saldo, cartera e historial coherentes en la BD; la compra sin saldo no deja rastro | IA | `SimuladorIntegracionTest` (2 pruebas) |
| CP20 | Login y registro | Negativa | Contraseña errónea, correo inexistente, campos vacíos, correo duplicado | Mismo mensaje en los dos primeros casos (no revela qué cuentas existen); sin consultar la BD si hay campos vacíos; sin insertar si el correo está duplicado | IA | `AutenticacionServiceMockitoTest` (4 pruebas, **Mockito**) |
| CP21 | Cartera | Positiva / límite | Posiciones en € y en $ con ganancias y con pérdidas; tipo de cambio de hace 8 días; posición con coste 0 | P&L por posición y totales en € correctos; aviso C-08 solo con posiciones en esa divisa; sin división entre cero | JaCoCo | `CasosPruebaCarteraTest` (4 pruebas) |
| CP22 | Historial | Positiva | Una compra y una venta | Ticker, símbolo y P&L realizado solo en la venta | JaCoCo | `CasosPruebaCarteraTest.historialDeOperaciones` |
| CP23 | Vista previa | Límite | Vender de más; comprar menos de 0,01; vender un resto < 0,01 | Aviso; aviso; permitido (C-24) | JaCoCo | `CasosPruebaCarteraTest.cotizacionDeVentas` |

Las situaciones que pide el enunciado quedan cubiertas así: entradas válidas e inválidas (CP04, CP12), campos vacíos o nulos (CP04, CP12, CP20), mínimos y máximos (CP02-CP04, CP09, CP12, CP13, CP18), datos duplicados (CP11, CP20), operaciones no permitidas (CP03, CP07, CP08, CP10, CP14, CP17) y situaciones excepcionales (CP15, CP16).

## 1.3 Pruebas implementadas

| Tipo | Clases nuevas | Pruebas |
|---|---|---|
| Unitarias con JUnit 5 (DAO falsos en memoria) | `CasosPruebaSimuladorTest`, `CasosPruebaPresupuestosTest`, `CasosPruebaCarteraTest`, `SeguridadPasswordTest`, `InicialesTest` | 46 (muchas parametrizadas) |
| Con Mockito | `SimuladorServiceMockitoTest`, `PresupuestoServiceMockitoTest`, `AutenticacionServiceMockitoTest` | 10 |
| Integración (JDBC real + MariaDB) | `SimuladorIntegracionTest` | 2 |
| Ya existentes (entrega II) | 14 clases | 86 |
| **Total** | | **144** |

### Uso de Mockito: cuándo sí y cuándo no

- **Sí**, para provocar un fallo en un paso concreto de una transacción y comprobar las **interacciones**: que `confirmar()` no se llama, que `close()` sí, que el saldo no se actualiza y el orden de las escrituras (`InOrder`). Con DAO en memoria esto no se puede forzar con naturalidad.
- **Sí**, para comprobar que el servicio no llega a consultar el DAO (`verifyNoInteractions`) o qué le envía (`ArgumentCaptor`: el gasto llega con el importe y el concepto normalizados).
- **No** se simulan `DivisaService` ni las reglas de cálculo: con un DAO en memoria la prueba es más sencilla y comprueba el comportamiento real. Por la misma razón, las 86 pruebas existentes siguen usando DAO en memoria.

### Prueba de integración (CP19)

Usa los **DAO JDBC reales**, el `SimuladorService` y la base de datos, así que comprueba lo que las demás pruebas no ven: el SQL, los bloqueos `SELECT … FOR UPDATE`, los tipos `DECIMAL` y la transacción JDBC.

**No es destructiva**, como exige el enunciado. Trabaja con la cuenta de pruebas `angel@eduwealth.com`, que se usa solo para capturas, sobre una única conexión envuelta en un `Proxy` en el que `commit()` no hace nada. El servicio «confirma» como siempre, pero al terminar cada prueba se hace `rollback()` y **se comprueba que el saldo guardado no ha cambiado**. Si la base de datos no está en marcha, la prueba aparece como **omitida** en lugar de fallar. Se puede excluir con `mvnw test -DexcludedGroups=integracion`.

## 1.4 Cómo se ejecutan

```bash
cd Eduwealth
./mvnw test                                   # todas las pruebas + informe de JaCoCo
./mvnw test -Dtest='CasosPrueba*'             # solo una parte
./mvnw test -DexcludedGroups=integracion      # sin la prueba que necesita MariaDB
```

Configuración añadida al `pom.xml` (commit `2512fc1`): `mockito-junit-jupiter` 5.25.0, cargado como agente de la JVM en Surefire (en JDK 21+ ya no puede adjuntarse solo), y `jacoco-maven-plugin` 0.8.16, que genera el informe en la fase `test`.
