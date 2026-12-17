# 4. Informe de auditoría de seguridad (bloque 4)

## 4.1 Preparación: contexto dado al agente

Agente: **Claude Code** (Anthropic), extensión de VS Code. Instrucciones del encargo:

> Realiza una auditoría de seguridad **sin modificar ningún archivo** y aporta, para cada problema, una **evidencia concreta** (archivo, línea, fragmento o salida de un comando). Marca lo que no puedas comprobar.
> - **Finalidad:** aplicación de escritorio de educación financiera. Simulador de bolsa con dinero ficticio, presupuestos, lecciones con test y directorio de brokers. No maneja dinero ni datos bancarios reales (RN-06).
> - **Arquitectura:** Java 21 + JavaFX 21, 3 capas (controlador → servicio → DAO). Maven con wrapper.
> - **Persistencia:** MySQL 8 / MariaDB 10.4 (XAMPP) mediante JDBC. Credenciales en `db.properties`, excluido de git. **No abras ese archivo.**
> - **Usuarios:** `USUARIO` (sus propios datos) y `ADMIN` (precios, tipos de cambio, brokers y lecciones). Contraseñas con BCrypt.
> - **Componentes a revisar:** `service` (validaciones y permisos), `dao.jdbc` (SQL), `util/ConexionBD`, controladores (mensajes de error), `pom.xml` (dependencias), `.gitignore`, plantilla de configuración y script SQL.

Como pide el enunciado, no se compartieron credenciales con el agente: `db.properties` no se abrió en ningún momento.

## 4.2 Aspectos revisados

| Aspecto | Qué se comprobó | Conclusión |
|---|---|---|
| **Validación de datos** | Vacíos, formato, rangos y datos manipulados en los servicios; CHECK en la BD | **Correcta.** Cada entrada se valida en la interfaz, en el servicio (`Validaciones`, `ReglaNumero` con máximo y nº de decimales) y con un CHECK en la BD (`chk_usuario_saldo`, `chk_operacion_cantidad`, `chk_presupuesto_limite`…). El servicio rechaza datos que no pasan por la interfaz (CP17: venta con cantidad negativa). Un hallazgo: falta un máximo de contraseña (S-01). |
| **Inyecciones** | Construcción de todas las consultas | **Sin problemas.** Todas pasan por `BaseDAOJdbc` con `PreparedStatement` y parámetros `?` (líneas 111, 124 y 131; son los 3 únicos `prepareStatement`). No hay `Statement`, ni SQL concatenado, ni `String.format` en `dao.jdbc` (búsqueda con grep vacía). Los enlaces externos se validan antes de abrirlos (solo `http`/`https` con dominio, `BrokerService.enlaceOficial`). |
| **Autenticación y autorización** | Hash, mensajes de login, permisos de administrador, datos de otros usuarios | **Correcta**, con matices. BCrypt (`gensalt()`, coste 10). El mismo mensaje si falla el correo o la contraseña (CP20). Las 14 operaciones de `AdminService` llaman a `comprobarAdmin`. Borrar un gasto filtra por `id_gasto` **y** `id_usuario`. Hallazgos: S-01, S-04 y S-05. |
| **Secretos y credenciales** | Contraseñas en el código, historial de git, plantilla | **Correcta.** `db.properties` está en `.gitignore` (`git check-ignore` lo confirma) y **nunca se ha subido** (`git log --all -- '*db.properties'` está vacío). La plantilla usa `CAMBIA_ESTA_CONTRASEÑA`. No hay claves API ni tokens. Hallazgo: S-06 (cuentas de prueba públicas). |
| **Manejo de errores** | Qué ve el usuario cuando falla la BD | **Correcto.** `BaseDAOJdbc` envuelve cada `SQLException` en `DataAccessException` con un mensaje para el usuario («No se pudo guardar la operación. No se ha realizado ningún cambio.»). Los controladores muestran solo ese mensaje, nunca la causa ni la pila. No hay `printStackTrace()`. El único `System.err` (`MainController:102`) escribe el mismo mensaje en la consola. |
| **Dependencias y configuración** | Vulnerabilidades conocidas (consulta a OSV.dev), versiones, configuración de MySQL | Un hallazgo en una dependencia transitiva (S-02) y uno de configuración del servidor (S-03). Las demás bibliotecas (mysql-connector-j 9.1.0, jBCrypt 0.4, JavaFX 21.0.6) no tienen vulnerabilidades conocidas. |

## 4.3 Hallazgos

### S-01 · La contraseña no tiene longitud máxima y BCrypt ignora lo que pasa de 72 bytes — **CONFIRMADO Y CORREGIDO**

| Campo | Descripción |
|---|---|
| **Problema** | BCrypt solo usa los primeros 72 bytes de la contraseña. Como no había un máximo, dos contraseñas largas con el mismo principio eran la misma, y el usuario creía tener una contraseña más fuerte de la que tenía. |
| **Ubicación** | `service/Validaciones.longitudPassword` (la usan el registro, `AutenticacionService.registrar`, y el cambio de contraseña, `PerfilService`) |
| **Evidencia** | Solo se comprobaba el mínimo: `if (password == null \|\| password.length() < LONGITUD_MINIMA_PASSWORD)`. Demostración con jBCrypt 0.4: con el hash de `"a"×72 + "MiSecreto1"`, `checkpw("a"×72 + "OtraCosta2")` → **true** y `checkpw("a"×72)` → **true**. |
| **Gravedad** | **Media** (debilita la contraseña sin que el usuario lo sepa; exige contraseñas de más de 72 bytes) |
| **Consecuencia** | Quien conozca o adivine los primeros 72 bytes entra con cualquier final. Con acentos o ñ (2 bytes cada uno) el límite real son menos de 72 caracteres. |
| **Solución** | Rechazar más de 72 bytes en UTF-8, con un mensaje que lo explique (commit `b56e832`). |
| **Verificación** | `SeguridadPasswordTest`: 2 de sus 3 pruebas **fallaban antes** de corregir; ahora pasan las 3 (73 bytes rechazado, 37 «ñ» = 74 bytes rechazado, 72 bytes aceptado e inicio de sesión correcto). Se ejecutó la batería completa: 144 pruebas, 0 fallos. |

### S-02 · Dependencia transitiva con una vulnerabilidad conocida (protobuf-java 4.26.1) — **CONFIRMADO, MITIGADO**

| Campo | Descripción |
|---|---|
| **Problema** | `mysql-connector-j` 9.1.0 trae `protobuf-java` 4.26.1, afectada por **CVE-2024-7254 / GHSA-735f-pc8j-v9w8**: denegación de servicio al leer mensajes protobuf maliciosos con grupos muy anidados. |
| **Ubicación** | `pom.xml` (dependencia transitiva) |
| **Evidencia** | `mvnw dependency:tree` → `com.google.protobuf:protobuf-java:jar:4.26.1`. OSV.dev: versiones afectadas «< 3.25.5, 4.0.0-RC1 a < 4.27.5, 4.28.0-RC1 a < 4.28.2». |
| **Gravedad** | **Baja** en esta aplicación. El conector solo usa protobuf con el protocolo X DevAPI (puerto 33060); EduWealth usa el JDBC clásico y se conecta a su propio servidor, que no envía datos de un atacante. |
| **Consecuencia** | Si se usara X DevAPI contra un servidor malicioso, la aplicación podría bloquearse. |
| **Solución** | Forzar una versión corregida en `<dependencyManagement>`: protobuf-java 4.37.0 (commit `f684adf`). No se sube el conector a la 26.x para no cambiar de versión mayor sin necesidad. |
| **Verificación** | `dependency:tree` muestra 4.37.0; OSV no devuelve vulnerabilidades para esa versión; el conector sigue conectando; las 144 pruebas pasan. |

### S-03 · El servidor MySQL de desarrollo escucha en todas las interfaces de red — **CONFIGURACIÓN DEL ENTORNO, RECOMENDACIÓN**

| Campo | Descripción |
|---|---|
| **Problema** | El servidor de base de datos acepta conexiones desde cualquier interfaz, no solo desde el propio equipo. |
| **Ubicación** | Configuración de MySQL, fuera del repositorio: el `my.ini` de XAMPP (`C:/xampp/mysql/bin/my.ini`) y el del servicio MySQL80 |
| **Evidencia** | `netstat -an` → `TCP 0.0.0.0:3306 LISTENING`. Al principio ese puerto lo ocupaba el servicio **MySQL80**, una instalación anterior de MySQL 8 que arrancaba sola con Windows e impedía iniciar el MariaDB de XAMPP («Port 3306 in use»); su `root` rechazaba la conexión sin contraseña. Tras detenerlo, el MariaDB de XAMPP escucha igual en `0.0.0.0:3306`, porque en su `my.ini` la línea `bind-address="127.0.0.1"` está comentada. **No se pudo comprobar** qué contraseñas tienen las cuentas: no se abrió `db.properties`, por petición del autor. |
| **Gravedad** | **Media** (sería **alta** si `root` no tuviera contraseña y el equipo estuviera en una red compartida) |
| **Consecuencia** | Otro equipo de la misma red podría intentar conectarse a la base de datos. Tener dos servidores en el mismo puerto también hace que la aplicación se conecte al que no toca. |
| **Solución** | Quitar el `#` de `bind-address="127.0.0.1"` en el `my.ini` de XAMPP. Dejar el servicio MySQL80 en inicio manual (ya hecho por el autor). Que la aplicación use el usuario con permisos mínimos que ya propone el README (`GRANT SELECT, INSERT, UPDATE, DELETE ON eduwealth_db.*`) en lugar de `root`, y que `root` tenga contraseña. No es un cambio de código: lo aplica el autor en su equipo. |
| **Verificación** | `netstat -an` debe mostrar `127.0.0.1:3306`; desde otro equipo la conexión debe rechazarse. |

### S-04 · Sin límite de intentos de inicio de sesión — **CONFIRMADO, ACEPTADO**

| Campo | Descripción |
|---|---|
| **Problema** | Se pueden probar contraseñas sin límite. |
| **Ubicación** | `AutenticacionService.iniciarSesion` |
| **Evidencia** | No hay contador de fallos ni espera entre intentos. Cada intento cuesta unos 50 ms por BCrypt (medido en este equipo). |
| **Gravedad** | **Baja** |
| **Consecuencia** | Ataque de fuerza bruta desde la propia aplicación. |
| **Solución** | Se acepta el riesgo. Es una aplicación de escritorio: quien puede usarla en ese equipo también puede conectarse directamente a la BD local, así que un límite en la interfaz no protegería nada. El coste de BCrypt y el mínimo de 8 caracteres ya frenan los intentos. Si la aplicación pasara a cliente-servidor, se añadiría un bloqueo temporal tras N fallos. |
| **Verificación** | No aplica (riesgo aceptado). |

### S-05 · El rol de administrador se lee una vez, al iniciar sesión — **DESCARTADO**

| Campo | Descripción |
|---|---|
| **Problema** | `AdminService.comprobarAdmin` usa el `Usuario` guardado en `Sesion`. Si se le quitara el rol en la BD, conservaría los permisos hasta cerrar sesión. |
| **Ubicación** | `service/AdminService.comprobarAdmin`, `util/Sesion` |
| **Evidencia** | `if (usuario == null \|\| !usuario.esAdmin())` sobre el objeto de la sesión. |
| **Gravedad** | **Baja** |
| **Consecuencia** | Un administrador degradado mantendría el acceso durante su sesión. |
| **Solución** | No se corrige. La aplicación no tiene ninguna pantalla para cambiar roles (solo se pueden cambiar en la BD) y es monousuario. Releer el rol en cada operación añadiría una consulta sin un caso real que lo justifique. |
| **Verificación** | No aplica. |

### S-06 · Cuentas de prueba con contraseñas publicadas, entre ellas una de administrador — **CONFIRMADO, ACEPTADO EN EL CONTEXTO ACADÉMICO**

| Campo | Descripción |
|---|---|
| **Problema** | El script SQL crea `admin@eduwealth.com` / `admin1234` y `demo@eduwealth.com` / `demo1234`, documentadas en el README. |
| **Ubicación** | `docs/modelo-datos/script-base-datos.sql` (líneas 236-240) y `README.md` |
| **Evidencia** | `-- admin@eduwealth.com / admin1234 -> rol ADMIN` |
| **Gravedad** | **Media** si se instalara en producción; **no aplica** a la entrega |
| **Consecuencia** | Cualquiera que lea el README entra como administrador. |
| **Solución** | Se mantienen a propósito: el profesor debe poder probar la aplicación. Medida preventiva documentada: en una instalación real, borrar las dos cuentas o cambiar sus contraseñas después de ejecutar el script. |
| **Verificación** | No aplica. |

## 4.4 Posibles falsos positivos revisados

| Propuesta | Por qué se descarta |
|---|---|
| SpotBugs `MS_EXPOSE_REP` / `EI_EXPOSE_STATIC_REP2` en `Sesion` («expone estado estático mutable») | No hay ningún límite de confianza dentro del proceso: los controladores modifican el usuario de la sesión a propósito, para actualizar el saldo. Detalle en 3.3, H6. |
| «Conexión JDBC sin TLS» (la URL de la plantilla no fija `sslMode`) | La BD está en `localhost`, así que no hay tráfico de red que proteger. Además, el conector 9.x usa por defecto `sslMode=PREFERRED`. Si la BD estuviera en otro equipo habría que poner `sslMode=VERIFY_IDENTITY`. |
| «`DiagnosticoBD` imprime datos de usuarios» | Es una herramienta de consola para el desarrollador, no forma parte de la aplicación. No imprime ni contraseñas ni hashes. |
| «El mensaje de error menciona `db.properties`» | Solo da el nombre del archivo de configuración y cómo arreglar el error, sin rutas, usuarios ni causas internas. Es útil para quien instala la aplicación. |

## 4.5 Resumen

| Hallazgo | Gravedad | Estado |
|---|---|---|
| S-01 Contraseña truncada por BCrypt | Media | **Corregido** y verificado con pruebas |
| S-02 protobuf-java vulnerable | Baja | **Mitigado** (versión forzada) |
| S-03 MySQL escuchando en todas las interfaces | Media | Recomendación al autor (configuración del entorno) |
| S-04 Sin límite de intentos | Baja | Aceptado y justificado |
| S-05 Rol leído al iniciar sesión | Baja | Descartado y justificado |
| S-06 Cuentas de prueba públicas | Media en producción | Aceptado en el contexto académico; medida documentada |
