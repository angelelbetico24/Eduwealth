# Guion del documento de análisis y diseño v2

Base: PDF v1.0 de 27 páginas (no está en el repositorio) y `docs/cambios/cambios-v1.1.md`.

El Word v2 se ha generado a partir del PDF v1.0 y de `docs/`: 6.1-6.16 actualizados, 6.17 cambios, 6.18 pruebas, 6.19 refactorizaciones y 6.20 optimizaciones. Está en Descargas del autor, fuera del repositorio: «Documento de Análisis y Diseño v2 - Ángel Muñoz López.docx».

| Contenido de la v2 | Fuente (dentro de `docs/`) | Estado |
|---|---|---|
| Cambios C-01…C-31 con problema, solución y secciones afectadas | `cambios/cambios-v1.1.md` | Escrito |
| Requisitos, reglas de negocio y trazabilidad | `requisitos.md` | Escrito |
| Casos de uso CU-01…CU-13 | `casos-uso.md` | Escrito |
| Modelo de datos (12 tablas) | `modelo-datos/` (script y `esquema-er.png`) | Hecho |
| Diagramas de clases (C-18, C-30) | `arquitectura-clases/uml-modelo.png`, `uml-servicios.png`, `uml-dao.png` | Hechos |
| Casos de uso y arquitectura | `diagramas/casos-uso.png`, `arquitectura.png` | Hechos |
| Arquitectura en 3 capas y transacciones | `analisis-diseno.md`, C-25 | Escrito |
| Tecnologías | C-21 y README | Escrito |
| Pruebas (unitarias y en pantalla) | `src/test` | Redactado en 6.18 |
| Refactorizaciones | `entregables/refactorizaciones.md` | R1, R2 y R3 escritas |
| Optimizaciones | `entregables/optimizaciones.md` | O1, O2 y O3 escritas |
| Registro de uso de IA | `entregables/registro-ia.md` | Filas 1-33 |
| Capturas y portada | — | Hechas en el Word (12 capturas reales con la cuenta `angel@eduwealth.com`) |
| Evaluación crítica (6.16) | Autor | Redactada en primera persona a partir del registro; **la revisa el autor** |

## Datos para redactar

**Pruebas:** 86 unitarias con JUnit 5 y DAO en memoria (servicios, reglas de negocio, lectura de números y validaciones). No cubren los `*DAOJdbc`, que se compararon aparte contra MySQL en R1, ni las pantallas, que se probaron a mano abriendo la aplicación y con el comparador de R3.

**Cambios del diagrama de clases por las refactorizaciones:** `BaseDAOJdbc` (abstracta, en `dao.jdbc`), de la que heredan los 12 `*DAOJdbc`; `Validaciones` y `ReglaNumero` (en `service`), que usan Autenticacion, Perfil, Simulador, Presupuesto y Admin. `Vistas` (en `controller`), que usan los controladores; `PoolConexiones` (en `util`), que usa `ConexionBD` (O1). No cambian los requisitos, las tablas ni las interfaces DAO.

**Limitación conocida:** el precio de una orden se lee al confirmarla; si entre la vista previa y la confirmación se mueve el mercado, se aplica el nuevo (coherente con C-15).

**Por verificar:** instalación del README desde cero (`CREATE USER`/`GRANT`, `mvnw.cmd`, `DiagnosticoBD`).
