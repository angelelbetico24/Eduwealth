# Registro de uso de IA en la implementación

Herramienta: **Claude Code** (Anthropic), extensión de VS Code.
El registro se ha reconstruido a partir del historial de Git, de `cambios-v1.1.md` y de las conversaciones. La columna «Commit» permite comprobar cada fila.

La IA ha escrito la mayor parte del código a petición del autor, módulo a módulo. El autor aportó el análisis y diseño v1.0 y los prototipos, fijó el orden y el alcance, configuró MySQL y decidió sobre las propuestas.

| Nº | Tarea | Herramienta IA | Objetivo | Resultado y decisión | Commit |
|---|---|---|---|---|---|
| 1 | Revisión del documento v1.0 | Claude Code | Encontrar huecos y contradicciones antes de programar | Lista de errores con solución propuesta. **Aceptada** tras revisarla el autor dos veces. El autor decidió recogerla en un apartado aparte (v1.1) en lugar de reescribir el documento | `79673d9` |
| 2 | Segunda revisión de la v1.1 | Claude Code | Comprobar la propia revisión, a petición del autor | La IA corrigió textos suyos (en C-18 hablaba de «cuatro capas», frente a las 3 del diseño) y encontró otra errata (RF-05 «ticket»). **Aceptada** | `79673d9` |
| 3 | RF-16 sin ingresos (C-17) | Claude Code | El requisito citaba ingresos y cuentas que no existen en el modelo | La IA planteó quitar los ingresos o ampliar el modelo de datos. **Se aceptó quitarlos** | `79673d9` |
| 4 | Estructura Maven y VS Code | Claude Code | Proyecto ejecutable sin instalar Maven | `pom.xml`, wrapper y `Launcher`. **Aceptada** (C-21) | `a2fc9d3` |
| 5 | Script SQL v1.1 | Claude Code | Aplicar la revisión del modelo y cargar datos de prueba | 12 tablas con CHECK y UNIQUE. **Aceptada**; el autor lo ejecutó en Workbench | `baecfa7` |
| 6 | Credenciales de MySQL | Claude Code | Que la contraseña no llegue a Git | Plantilla y `db.properties` ignorado. La contraseña real apareció una vez en la conversación, al escribirse en la plantilla; la IA la movió y avisó. **El autor la cambió y pidió que la IA no mirase ese archivo** | `95d9818` |
| 7 | Entidades y primeros DAO | Claude Code | Capa de datos según 6.11 y 6.12 | JDBC con `PreparedStatement`. **Aceptada**, dejando anotado el código repetido como candidato a refactorizar | `c6b1712`, `e2097d2` |
| 8 | Registro e inicio de sesión | Claude Code | CU-01 y CU-02 | BCrypt y el mismo mensaje si falla el correo o la contraseña. **Aceptada** | `3b367b0` |
| 9 | Panel principal | Claude Code | Pantalla del prototipo con datos reales | **Aceptada**; el autor limitó el alcance a ese panel | `6672fe4` |
| 10 | Transacciones sin acoplar los servicios a JDBC | Claude Code | Compra y venta atómicas (6.9.5) | Interfaces `Transaccion` y `GestorTransacciones`. **Aceptada** (C-25) | `276a748` |
| 11 | Simulador | Claude Code | CU-03 a CU-07 | **Aceptada**; reglas documentadas en C-24 | `ab63bbd` |
| 12 | Evolución de los precios | Claude Code | El diseño no decía si los precios cambian | La IA presentó opciones y **desaconsejó una API externa** (internet, claves, límites, fuera de alcance). El autor se inclinó por el mercado simulado con un botón; la IA propuso movimiento automático por días y botón solo para el administrador. **Se aceptó esa variante** (C-26) | `5b19d9d` |
| 13 | Ubicación del registro de cambios | Claude Code | Carpeta coherente | **Decisión del autor:** pasarlo a una carpeta de cambios. La IA lo movió con `git mv` | `16c6fae` |
| 14 | Presupuestos | Claude Code | CU-10 y CU-11 | Dividido en 3 pasos. La IA añadió reglas que CU-10 no daba (no quitar un límite con gastos, copiar el mes anterior). **Aceptada** (C-27) | `dbb7682`, `44b328f`, `720fbc8` |
| 15 | Educación | Claude Code | CU-08, RN-05, RN-07, RN-08 | Dividido en 3 pasos. **Aceptada** | `e4b4e9c`, `9e8e79b`, `e0e17d9` |
| 16 | Directorio de brokers | Claude Code | CU-09, RN-06 | Aviso antes de salir y validación de la URL. **Aceptada** | `c3dfc87` |
| 17 | Configuración | Claude Code | RF-03 y RF-19 | La IA detectó que convertir solo el saldo dejaba mal presupuestos, gastos y rentabilidad, y propuso `capital_inicial` (C-28). Hecha mientras el autor estaba ausente, tras pedir avanzar hasta el 85 %. **Aceptada** | `6adcf4e` |
| 18 | Panel de administración | Claude Code | CU-12 | Cada operación del servicio vuelve a comprobar el rol. **Aceptada** (C-29) | `d899143`, `213a095` |
| 19 | ¿Falta algo antes del README? | Claude Code | Pregunta del autor | La IA **desaconsejó añadir funcionalidades** y propuso documentar, probar y revisar. **Aceptada** | `eeccb6a` |
| 20 | Pruebas en la aplicación | Claude Code | Probar lo que solo cubrían los test | Dos fallos corregidos: mensaje de «mejor nota» al suspender y desplazamiento de la página. **Aceptada** | `facac43` |
| 21 | Revisión de errores | Claude Code | Corregir antes de refactorizar | Tres errores en código generado por la propia IA: `1.000` se leía como 1, restos de posición imposibles de vender y un `NullPointerException`. Corregidos con pruebas de regresión. **Aceptada** | `5d8844e` |
| 22 | README | Claude Code | Instrucciones para ejecutar | La primera versión afirmaba, sin comprobarlo, que el usuario demo traía operaciones y progreso. La IA lo detectó al contrastarlo con el script. **Corregida** | `eaa532f`, `f3918af` |
| 23 | Refactorización R1 | Claude Code | Eliminar el código JDBC repetido en los 12 DAO | Clase `BaseDAOJdbc`. La IA avisó de que las pruebas unitarias no cubrían ese código y lo comparó contra MySQL antes y después (salida idéntica). Se descartó usar un ORM. **Aplicada**; detalle en `refactorizaciones.md` | `1207d91` |
| 24 | Refactorización R2 | Claude Code | Eliminar las validaciones repetidas en los servicios | Clase `Validaciones` con `ReglaNumero`. Comparada antes y después con 561 comprobaciones idénticas y 3 pruebas nuevas. Se descartó Bean Validation y mover las reglas propias de cada módulo. La IA encontró dos mensajes mejorables y los dejó apuntados para no mezclar cambios. **Aplicada** | `f35ab8d` |
| 25 | Mensajes del panel de administración | Claude Code | Corregir los dos mensajes detectados en R2 | Textos nuevos y una prueba. El autor aprobó hacerlo en un commit aparte. **Aplicada** | `a2726c5` |
| 26 | Refactorización R3 | Claude Code | Eliminar el código de interfaz repetido en los controladores | Clase `Vistas` y `Formato.numero`. Se descartó un controlador base y se conservaron los métodos que aportan algo propio. Pantallas comparadas antes y después (12.655 líneas idénticas). **La IA cometió un error en la prueba** (modificó el título de una lección y la fecha de un tipo de cambio); lo detectó, lo restauró y pasó a usar solo lectura. **Aplicada** | `11b4847` |
| 27 | Dos fallos detectados en R3 | Claude Code | Campos que seguían en rojo en el panel de administración y decimales con punto | Corregidos en un commit aparte, aprobado por el autor, con una prueba. **Aplicada** | `040e3b6` |
| 28 | Optimización O1 | Claude Code | No abrir una conexión con MySQL en cada consulta | `PoolConexiones`, sin librerías nuevas. Panel Principal: de 8 conexiones y 46,9 ms a 0 nuevas y 3,1 ms. Se descartaron HikariCP, una única conexión compartida y no comprobar la conexión. La primera consulta no mejora. **Aplicada** | `96340f2` |
| 29 | Optimización O2 | Claude Code | Que el resumen de presupuestos use el índice de fechas | Rango de fechas en lugar de `MONTH()`/`YEAR()`. Con 30.000 gastos, de 20,0 a 0,83 ms; con 60 no mejora. La IA probó también un índice compuesto y **lo descartó porque daba peor resultado** (4,0 ms). **Aplicada** | `2deebb3` |
| 30 | Optimización O3 | Claude Code | No repetir consultas al corregir un test | De 7 consultas a 3 reutilizando los datos de la comprobación de acceso; de 2,4 a 1,6 ms. Se descartó una caché de lecciones. La IA escribió antes una prueba que fallaba con el código anterior. **Aplicada** | `979d8fc` |
| 31 | Diagramas de la v2 | Claude Code | Rehacer los diagramas con el código real | Seis diagramas generados desde el código y el script SQL (C-30). La primera versión omitía las claves primarias y tenía textos fuera de las cajas; la IA lo vio al revisar las imágenes, lo corrigió y añadió comprobaciones. No se usó PlantUML porque el entorno bloqueó su descarga. **Aplicada** | `e423f9a` |
| 32 | Documento v2 | Claude Code | Integrar los cambios y los apartados nuevos en el documento | Generado sobre una copia del Word de la v1.0, con capturas reales y contenido tomado del código y de `docs/`. La evaluación crítica (6.16) se entrega como borrador: **la redacta el autor** | — |

El registro continúa con la redacción del documento v2.
