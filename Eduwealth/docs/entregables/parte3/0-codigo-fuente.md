# 0. Código fuente actualizado

Repositorio: https://github.com/angelelbetico24/Eduwealth. Punto de partida de esta entrega: commit `053e4db`, el último de la entrega II.

## 0.1 Cambios en el código

| Archivo | Cambio | Motivo |
|---|---|---|
| `pom.xml` | Mockito 5.25, JaCoCo 0.8.16, SpotBugs 4.10.5 y protobuf-java 4.37.0 forzado | Configuración para ejecutar las pruebas, la cobertura y el análisis estático; S-02 |
| `spotbugs-exclude.xml` (nuevo) | Excluye los 47 falsos positivos revisados | H1 |
| `service/SimuladorService` | RN-01 en un único método, `saldoSuficiente`, que usan la compra y la vista previa | Error controlado del apartado 3.1 |
| `controller/MainController` | `toUpperCase(Locale.ROOT)` en las iniciales | SpotBugs H2 |
| `model/Broker` | `setTiposActivo` es `final` | SpotBugs H4 |
| `service/ResumenCartera`, `ResumenPresupuestos`, `ResultadoTest` | Guardan una copia inmutable de sus listas (`List.copyOf`) | SpotBugs H3 |
| `service/Validaciones` | La contraseña no puede superar los 72 bytes | Auditoría S-01 |

## 0.2 Clases de prueba nuevas

| Clase | Tipo | Pruebas |
|---|---|---|
| `CasosPruebaSimuladorTest` | JUnit 5 (parametrizadas) | 19 |
| `CasosPruebaPresupuestosTest` | JUnit 5 (parametrizadas) | 16 |
| `CasosPruebaCarteraTest` | JUnit 5, añadidas tras JaCoCo | 6 |
| `SeguridadPasswordTest` | JUnit 5, auditoría S-01 | 3 |
| `InicialesTest` | JUnit 5, SpotBugs H2 | 2 |
| `SimuladorServiceMockitoTest` | Mockito | 3 |
| `PresupuestoServiceMockitoTest` | Mockito | 3 |
| `AutenticacionServiceMockitoTest` | Mockito | 4 |
| `SimuladorIntegracionTest` | Integración (JDBC + MariaDB) | 2 |

## 0.3 Historial de Git de la entrega

Un commit por paso, en el orden en que se hicieron:

| Commit | Descripción |
|---|---|
| `2512fc1` | build: añadir Mockito, JaCoCo y SpotBugs |
| `19ade43` | test: casos de prueba del Simulador y de Presupuestos (bloque 2A) |
| `d7b9e37` | test: pruebas con Mockito (bloque 2B) |
| `40da109` | test: cartera, historial y vista previa tras el análisis de JaCoCo (bloque 2C) |
| `2d262c2` | test(error-controlado): introducir un error de frontera en RN-01 |
| `7c1792c` | fix(simulador): RN-01 permite comprar por el saldo exacto |
| `b09000a` | Merge: error controlado detectado por CP02 y corregido (bloque 3A) |
| `d2c0f1a` | fix(menu): iniciales independientes del idioma del sistema (SpotBugs) |
| `81306a6` | build: filtro de SpotBugs para los manejadores @FXML |
| `80522e8` | fix: hallazgos de SpotBugs en Broker y en los resultados con listas |
| `b56e832` | fix(seguridad): limitar la contraseña a 72 bytes (BCrypt) |
| `f684adf` | build(seguridad): forzar protobuf-java 4.37.0 (CVE-2024-7254) |
| `5f167c4` | docs: informes del Proyecto III |
| `a616113` | docs: documento Word del Proyecto III |
| `70b05e5` | test(integracion): CP19 con cuenta temporal dentro de la transacción |
| `bc0f6e9` | docs: resultado de la prueba de integración CP19 contra MariaDB |
| `cc58578` | docs: documento Word con la plantilla del documento v2 |
