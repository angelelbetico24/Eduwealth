# EduWealth — guía para Claude

Aplicación de escritorio (Java + JavaFX + MySQL) de educación financiera: simulador de inversiones con dinero ficticio, presupuestos, lecciones con test y directorio de brokers. Trabajo académico (DAIA 2026/27, Proyecto Integral II). Autor: Ángel Muñoz López. **Idioma: español** en la interfaz, el código de dominio, los commits y la documentación.

## Estructura del repositorio

```
Eduwealth/                  <- raíz del repo (git)
├── README.md, LICENSE.md
└── Eduwealth/              <- el proyecto Maven (pom.xml, mvnw, src, docs)
    ├── docs/               analisis-diseno.md, requisitos.md, casos-uso.md,
    │                       cambios/cambios-v1.1.md (revisión del diseño), modelo-datos/script-base-datos.sql
    └── src/main/java/com/eduwealth/{model,dao,dao/jdbc,service,controller,util}
        src/main/resources/{fxml,css}, src/test/java
```

La **fuente de verdad del diseño** es el PDF «Documento de Análisis y Diseño v1.0» (el usuario lo tiene; no está en el repo) más `docs/cambios/cambios-v1.1.md`, que lo corrige. Si hay conflicto, manda `cambios-v1.1.md`.

## Comandos (ejecutar dentro de `Eduwealth/Eduwealth/`)

| Qué | Comando |
|---|---|
| Compilar | `./mvnw -q -B compile` |
| Tests | `./mvnw -q -B test` (informes en `target/surefire-reports/`) |
| Ejecutar la app | `./mvnw javafx:run` |
| Diagnóstico por consola de la BD | `./mvnw -q compile exec:java -Dexec.mainClass=com.eduwealth.util.DiagnosticoBD` |

- Maven no está instalado en el equipo: usar siempre el wrapper `mvnw`.
- Java 21 (`release 21`); el equipo tiene JDK 27. JavaFX 21.0.6, jBCrypt, mysql-connector-j, JUnit 5.
- Se arranca con `Launcher` (no con `MainApp`) para no necesitar module-path.
- La consola de Windows muestra mal los acentos: es solo visual; los datos están bien en UTF-8.
- Para ver la UI: lanzar la app en segundo plano, hacer captura con PowerShell (`CopyFromScreen`) y guardarla en el scratchpad; cerrar el proceso al terminar.

## Base de datos

- Desde el 02/12/2026 el equipo usa el **MySQL de XAMPP (MariaDB 10.4)**, sin servicio de Windows: se arranca desde el panel de XAMPP o con `mysqld.exe --defaults-file=my.ini --standalone` en `C:/xampp/mysql/bin`. Base `eduwealth_db`, usuario `root` sin contraseña (lo indicó el usuario). Antes era MySQL 8.0.46 (servicio `MySQL80`, usuario `eduwealth`).
- La app debe funcionar en MySQL 8 y en MariaDB 10.2+ (C-31): no usar sintaxis exclusiva de MySQL 8 (por ejemplo `INSERT … AS alias`).
- Cuenta solo para capturas: `angel@eduwealth.com` / `angel1234` (operaciones, presupuestos y 2 lecciones). Desaparece al reejecutar el script.
- Credenciales en `src/main/resources/db.properties` (**ignorado por git**). Plantilla: `db.properties.example`.
- **NO abrir, leer ni mostrar `db.properties`** (el usuario lo pidió expresamente). `ConexionBD` lo lee por código. Si hay que comprobar la BD, usar la app o `DiagnosticoBD`, que no imprimen la contraseña. Nunca poner contraseñas reales en la plantilla, en commits ni en la conversación.
- El script `docs/modelo-datos/script-base-datos.sql` recrea todo (DROP + CREATE + datos de prueba). Lo ejecuta el usuario desde Workbench como `root`.
- Cambios de esquema sobre una base ya creada: script en `docs/modelo-datos/migraciones/NNN_C-XX_descripcion.sql` (sin perder datos) **y** el mismo cambio en el script completo. Se pueden aplicar desde código con un programa temporal en el scratchpad que use `ConexionBD` (classpath `target/classes;<ruta Windows del mysql-connector-j>`; usar `cygpath -w`), sin mostrar credenciales.
- Usuarios de prueba: `demo@eduwealth.com` / `demo1234` (USUARIO) y `admin@eduwealth.com` / `admin1234` (ADMIN). Están documentados a propósito (el profesor debe poder probar la app).

## Arquitectura (3 capas, apartado 6.11 del diseño)

`controller` (JavaFX) → `service` (reglas de negocio) → `dao` (interfaz) / `dao.jdbc` (JDBC) → MySQL.

- Los controladores **solo hablan con servicios**, obtenidos de `FabricaServicios` (inyección manual). Nunca crean DAO ni ejecutan SQL.
- Los servicios no dependen de JavaFX. Reciben DAO por constructor, así se prueban con DAO falsos en memoria (ver `AutenticacionServiceTest`).
- Errores: `DataAccessException` envuelve `SQLException`; `ValidacionException(campo, mensaje)` para datos inválidos (el controlador marca el campo con la clase CSS `campo-error`).
- Dinero y cantidades: **siempre `BigDecimal`** (C-11). Los números escritos por el usuario se leen con `util/Numeros.leer` (coma decimal y punto de miles: «1.000» = mil). Formato en pantalla con `util/Formato` (`10.000,00 €`).
- Navegación: `Navegador.ir("vista")` cambia la pantalla completa; `Navegador.cargar("vista")` carga una vista dentro del área de contenido de `MainController`. Las secciones del menú están en el enum `Seccion` (`vista == null` → muestra «Próximamente»). Para activar un módulo: crear su FXML + controlador y asignar su vista en `Seccion`.
- Estilos: una sola hoja `css/eduwealth.css` con las variables de color del prototipo (azul noche `#0f172a`, primario `#2563eb`, verde `#22c55e`).
- `Sesion` guarda el usuario autenticado (estático).

## Reglas de negocio (RN) y decisiones de la revisión v1.1

**Mercado simulado (C-26):** `MercadoService.actualizarPrecios` se llama en `MainController` al entrar; mueve cada precio por días naturales transcurridos (normal por tipo de activo, máx. 30 días, idempotente en el día). El usuario no puede forzarlo; `simularUnDia` es solo para el panel de administración.

RN-01 compra ≤ saldo · RN-02 venta ≤ títulos poseídos · RN-03 presupuesto: <80 % dentro del límite, ≥80 % y <100 % «En Alerta», ≥100 % «Presupuesto Excedido» · RN-04 convertir a la divisa base del usuario · RN-05 test aprobado con ≥70 % · RN-06 sin datos bancarios reales, derivar al broker con enlace externo · **RN-07** preparación = 70·(aprobadas/totales) + 30·min(operaciones/10, 1), «Listo» desde 75 % · **RN-08** lecciones de un nivel se desbloquean al aprobar todas las del anterior.

Decisiones clave (detalle en `docs/cambios/cambios-v1.1.md`, C-01…C-30): EUR es la divisa pivote y `tipo_cambio_base` = unidades por 1 EUR · el saldo está en la divisa base del usuario · el precio de compra/venta siempre es `activos.precio_actual` (el usuario solo elige activo y cantidad) · al vender todo se borra la posición · `pnl_realizado` solo en ventas, en divisa del activo · el test guarda la **mejor nota** · categorías de gasto globales · RF-16 es solo «Registro de gastos» (sin ingresos) · RF-19/CU-13 reiniciar simulador (borra posiciones y operaciones, no progreso ni presupuestos) · tabla `preguntas` (A–D) · `usuarios.rol` · `UNIQUE(usuario, categoría, mes, año)` en presupuestos · CHECK de integridad.

Las operaciones que tocan varias tablas (compra, venta, reinicio, test) deben ir en **una transacción** con rollback (caso límite 6.9.5).

## Estado actual (actualizar al avanzar)

Hecho: estructura Maven/VS Code · script SQL v1.1 con datos · 12 entidades · registro y login (CU-01, CU-02) · menú lateral + Panel Principal con datos reales · **Simulador completo** (CU-03…CU-07: catálogo con búsqueda/filtros, compra RN-01, venta RN-02 con P&L realizado, cartera, historial, cotización en vivo) · transacciones (`Transaccion`/`GestorTransacciones`, C-25) · mercado simulado (C-26, `MercadoService`) · `SimuladorService`, `DivisaService` (RN-04), `PresupuestoService` (RN-03), `EducacionService` (RN-05, RN-07, RN-08, C-10), `PanelService` · 86 tests unitarios (todos pasan; DAO falsos compartidos en `src/test/.../DaosEnMemoria.java`).

El usuario demo tiene operaciones y precios que han cambiado con el uso (pruebas propias y del usuario): no dar por supuesto su saldo ni su cartera, consultarlos. Reejecutar el script SQL lo deja como al principio.

**Presupuestos — completo (CU-10, CU-11)**: DAO (`PresupuestoDAO.guardar` con upsert, `GastoDAO`, `CategoriaGastoDAO`), `PresupuestoService` (definir/eliminar presupuesto, registrar/eliminar gasto con validaciones y estado antes/después, `resumenDelMes`) y pantalla `presupuestos.fxml` / `PresupuestosController` (selector de mes −12/+3, tarjetas, barras por categoría con estado RN-03, formulario de gasto con aviso ámbar FA-01 y diálogo de alerta FA-02 al cruzar el 100 %, últimos gastos con borrado confirmado) · ventana `DialogoLimites` «Gestionar límites» (todas las categorías del mes, vacío = sin límite, copiar mes anterior, guardado en una transacción, no se elimina un límite con gastos; C-27). 40 tests.

**Educación — paso 1 hecho**: `PreguntaDAO` (preguntas por lección, recuento en una consulta), `ProgresoLeccionDAO` con bloquear/insertar/actualizar en transacción y `EducacionService` (ruta con SUPERADA/DISPONIBLE/BLOQUEADA por RN-08, `abrirLeccion`, `preguntasDelTest`, `corregirTest` con RN-05, mejor nota C-10 y nivel desbloqueado; `resumen` con medidor RN-07, nota media /10 y `nivelActual`). El Panel Principal usa `EducacionService.resumen`. **Paso 2 hecho**: pantalla `educacion.fxml` / `EducacionController` (anillo de preparación dibujado con `Arc`, lecciones superadas y nota media, ruta en rejilla de 3 columnas con filtros por nivel, tarjeta «siguiente paso» resaltada, bloqueadas desactivadas). **Paso 3 hecho**: `leccion.fxml` / `LeccionController` con fases lectura (conceptos en mayúsculas en negrita) → test (RadioButton A-D, contador, exige todas) → resultado (nota, felicitación o aviso E-01, mejor nota, nivel desbloqueado, corrección por pregunta); `MainController.mostrarLeccion` la abre desde `EducacionController.setAbrirLeccion` y al volver recarga la ruta. **Educación completa (CU-08)**. 49 tests.

**Brokers completo (CU-09)**: `BrokerService` (filtros del prototipo + criptomonedas, bajas comisiones = comisión mínima ≤ 1 €, recomendado si `nivelRecomendado` = nivel actual del usuario, `enlaceOficial` valida http/https con dominio → E-01), pantalla `brokers.fxml` / `BrokersController` con aviso RN-06 antes de abrir el navegador (`util/Navegadores` con `HostServices`). En las pruebas de UI **no confirmar** «Ir a la web oficial» (abre el navegador del usuario).

**Configuración completa (RF-03, RF-19/CU-13)**: `PerfilService` (nombre, contraseña con BCrypt comprobando la actual, cambio de divisa en transacción convirtiendo saldo + capital inicial + presupuestos + gastos, reinicio del simulador) y `configuracion.fxml` / `ConfiguracionController` (refresca el menú lateral vía `setAlCambiarPerfil`). Nueva columna `usuarios.capital_inicial` (C-28, migración 002 ya aplicada); la rentabilidad usa `ResumenCartera.capitalInicial`. Probar cambios de divisa/reinicio con la cuenta **admin** (no tiene datos del usuario).

**Administración completa (CU-12, C-29)**: `AdminService` (todo comprueba `comprobarAdmin`; tipos de cambio con EUR fijo, precio de activos, `simularDiaDeMercado`, CRUD de brokers con la misma validación de URL que `BrokerService`, CRUD de lecciones y preguntas; borrar una lección borra en cascada sus preguntas y el progreso) y métodos de escritura en `DivisaDAO`, `BrokerDAO`, `LeccionDAO`, `PreguntaDAO`. Pantalla `admin.fxml` / `AdminController` con pestañas Mercado y divisas / Brokers / Lecciones; botón «Panel de administración» del menú (`navAdmin`) visible solo para ADMIN. 65 tests.

**Todos los módulos funcionales están hechos.** El script SQL completo se ha verificado en una base limpia (esquema idéntico a la base con migraciones) y `docs/requisitos.md`, `casos-uso.md`, `analisis-diseno.md` y `prototipos-figma/enlace-figma.md` están actualizados a v1.0 + v1.1 (con matriz de trazabilidad RF → CU → RN → clase). README de la raíz hecho (funcionalidades, tecnologías, instalación paso a paso con `CREATE USER`/`GRANT`, usuarios de prueba, tests, estructura). **R1 hecha**: los DAO heredan de `BaseDAOJdbc` (`listar`, `buscarUno`, `actualizarFilas`, `insertarFila`, con o sin `Transaccion`); para comprobar cambios en DAO hay que usar MySQL real (los tests usan DAO en memoria). **R2 hecha**: reglas comunes en `service/Validaciones` (textos, nombre, contraseña, `ReglaNumero`); no repetirlas en los servicios. **R3 hecha**: mensajes, campos con error, estilos y diálogos con `controller/Vistas`; números editables con `Formato.numero`. En pruebas automáticas, **conexión de solo lectura** para todo lo que no sea de una cuenta temporal (en R3 se modificaron por error datos compartidos y hubo que restaurarlos). **O1 hecha**: `ConexionBD` reutiliza conexiones con `util/PoolConexiones` (si una prueba cambia la URL, llamar antes a `ConexionBD.cerrarLibres()`). **O2 hecha**: `SQL_RESUMEN_MES` filtra por rango de fechas. **O3 hecha**: `corregirTest` reutiliza los datos de `comprobarAcceso`. **R1-R3 y O1-O3 terminadas y documentadas.** **Diagramas rehechos (C-30)** con `docs/diagramas/generar_diagramas.py` (SVG desde el SQL y el código; PNG con Edge en modo headless); regenerarlos si cambian tablas o clases. **Documento v2 generado en Word** sobre una copia del v1.0 (Descargas del usuario; fuera del repo). Pendiente: que el usuario redacte la 6.16 (borrador en amarillo) y lo revise. Nota anterior: documento v2 (en Markdown en `docs/`; si el usuario pasa el v1.0 en .docx, generar la v2 en Word).

**Proyecto III (pruebas y detección de errores), 14/12/2026 — completo (revisado el 17/12):** Mockito 5.25 (cargado como agente en surefire), JaCoCo 0.8.16 (`target/site/jacoco`) y SpotBugs 4.10.5 (`clean compile spotbugs:spotbugs`; 99 avisos al principio y 44 al final, medidos con compilación limpia; falsos positivos en `spotbugs-exclude.xml`) en el `pom.xml`. 144 pruebas: casos CP01-CP23 (`CasosPrueba*Test`), Mockito (`*MockitoTest`), integración `dao/jdbc/SimuladorIntegracionTest` (tag `integracion`, cuenta `angel@…`, conexión con `commit()` anulado y `rollback()` al final; se omite si no hay BD). Error controlado de RN-01 en la rama `error-controlado` (fusionada); prueba de mutaciones con 6/6 detectadas. Correcciones: `saldoSuficiente` (RN-01 unificada), `toUpperCase(Locale.ROOT)`, `List.copyOf` en records, contraseña ≤ 72 bytes (BCrypt), protobuf-java 4.37.0 forzado. Informes en `docs/entregables/parte3/` (1 a 5) y Word `Proyecto Integral III - Ángel Muñoz López.docx` (copia también en Descargas) generado con `generar_word.py <v2.docx> <salida>`: usa como plantilla el Word del documento v2 del usuario (portada con logo, encabezado, pie, estilos) y numera los apartados como los entregables 1-7; después actualizar el índice con Word por COM (`TablesOfContents.Update()`). Medir la cobertura siempre con `clean` (hay clases antiguas en `target/`). CP19 verificada contra MariaDB (2/2 pasan, 0 omitidas; crea una cuenta temporal dentro de la transacción y usa savepoints; detecta mutaciones del SQL que las pruebas en memoria no ven). **El servicio MySQL80 (MySQL 8 antiguo) ocupaba el 3306** e impedía arrancar XAMPP: el usuario lo detuvo y lo dejó en inicio manual (14/12/2026). Si vuelve «Port 3306 in use» o «Access denied… using password: NO», comprobar `Get-CimInstance Win32_Service` (MySQL80).

Si un `python - <<'EOF'` con mucho código falla con «unexpected EOF», escribir el script en un archivo del scratchpad y ejecutarlo.

Pruebas de UI: script de ayuda en el scratchpad (`ui.ps1`: foco, clic relativo a la ventana, teclas con SendKeys, captura, cerrar). Para diálogos modales (Alert) enviar `{ENTER}` con la acción `teclas` del script; `CopyFromScreen` también los captura. Si no existe, recrearlo con `user32` (`SetForegroundWindow`, `SetCursorPos`, `mouse_event`) y `System.Drawing`.

## Entregables del enunciado (Proyecto Integral II) — lo que se evalúa

- App funcional y ejecutable; README con instrucciones; documento de análisis y diseño **versión 2** (cambios justificados).
- **Registro de uso de IA** (tabla: Nº | Tarea | Herramienta IA | Objetivo | Resultado y decisión) con las intervenciones relevantes.
- **3 refactorizaciones** documentadas (código inicial, problema, propuesta de la IA, cambios aplicados, justificación) y **3 optimizaciones** (problema, propuesta, por qué es mejor). Se pueden descartar propuestas de la IA explicándolo.
- Historial de Git progresivo: commits pequeños y descriptivos, no un único volcado final.

**Las notas están en `docs/entregables/`** (`registro-ia.md`, `refactorizaciones.md`, `optimizaciones.md`, `guion-documento-v2.md`): completarlas en el mismo commit de cada cambio. Código «antes»: `f3918af`.

Candidatas ya detectadas (dejar el «antes» en un commit propio para que el historial lo muestre; no corregirlas antes de documentarlas):
- Refactor: código repetido `buscarUno` / listados en todos los `*DAOJdbc` → clase base con mapeador de filas · los controladores/Fábrica instancian DAO concretos · validaciones de nombre y contraseña duplicadas entre `AutenticacionService` y `PerfilService` (y de importes entre `SimuladorService.validarCantidad` y `PresupuestoService.validarImporte`) → clase `Validaciones` común · métodos auxiliares repetidos en controladores (`mostrarMensaje`/`estilo`/`capitalizar`).
- Optimización: `ConexionBD` abre una conexión nueva por consulta (sin pool) · cargas repetidas de divisas/activos (ya se cargan una vez en `PanelService`; hay que medir y documentar) · resumen de presupuestos con una sola consulta (`LEFT JOIN` + `SUM`) frente a una por categoría · `PresupuestoDAOJdbc.SQL_RESUMEN_MES` filtra con `MONTH(g.fecha)`/`YEAR(g.fecha)`, que impide usar el índice `idx_gastos_usuario_fecha` → cambiar a rango `fecha >= inicio AND fecha < inicio+1 mes` (como ya hace `GastoDAOJdbc.listarDelMes`); comprobar con `EXPLAIN`. · `EducacionService.corregirTest` llama a `abrirLeccion` dos veces (también vía `preguntasDelTest`) y consulta lecciones 3 veces y progreso 2 veces por envío → cargar una vez y reutilizar.

## Forma de trabajar

- Cambios pequeños y verificables: compilar, ejecutar los tests y, si toca la UI, abrir la app y comprobarla antes de dar algo por hecho.
- Un commit por funcionalidad con mensaje descriptivo (`feat(…)`, `docs: …`, `db: …`, `build: …`), en español. Terminar el mensaje con la línea `Co-Authored-By` que indique el entorno. Hacer `git push origin main` tras cada commit que el usuario pida subir.
- Cualquier cambio de diseño, requisitos, modelo de datos o tecnología se **documenta en `docs/cambios/cambios-v1.1.md`** (o en el apartado de la v2) con problema, solución y secciones afectadas. El usuario copiará ese contenido a su documento.
- Validaciones en la UI (campo en rojo) **y** en el servicio **y** como CHECK en la BD.
- No añadir frameworks pesados (Spring, Hibernate) ni tablas extra: el usuario rechazó expresamente la complejidad innecesaria.
- Al terminar un bloque, informar del porcentaje aproximado de avance del proyecto (el usuario lo pregunta con frecuencia).
- Notas de refactorización/optimización/IA: apuntar en el momento lo relevante (qué propuso la IA, qué se aceptó o descartó) para alimentar el registro final.
