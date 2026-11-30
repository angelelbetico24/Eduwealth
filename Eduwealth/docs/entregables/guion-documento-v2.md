# Guion del documento de análisis y diseño v2

Base: PDF v1.0 (no está en el repositorio) y `docs/cambios/cambios-v1.1.md`.

| Contenido de la v2 | Fuente (dentro de `docs/`) | Estado |
|---|---|---|
| Cambios C-01…C-29 con problema, solución y secciones afectadas | `cambios/cambios-v1.1.md` | Escrito |
| Requisitos, reglas de negocio y trazabilidad | `requisitos.md` | Escrito |
| Casos de uso CU-01…CU-13 | `casos-uso.md` | Escrito |
| Modelo de datos (12 tablas) | `modelo-datos/` | Script al día; **comprobar `esquema-er.png`** |
| Diagrama de clases (C-18) | `arquitectura-clases/UML-Clases.jpg` | **Comprobar y rehacer** con las clases reales |
| Arquitectura en 3 capas y transacciones | `analisis-diseno.md`, C-25 | Escrito |
| Tecnologías | C-21 y README | Escrito |
| Pruebas (unitarias y en pantalla) | `src/test` | Por redactar |
| Refactorizaciones | `entregables/refactorizaciones.md` | R1 escrita; faltan R2 y R3 |
| Optimizaciones | `entregables/optimizaciones.md` | Pendiente |
| Registro de uso de IA | `entregables/registro-ia.md` | Filas 1-23; faltan R2, R3 y O1-O3 |
| Capturas, portada y valoración personal | Autor | Pendiente |

**Limitación conocida:** el precio de una orden se lee al confirmarla; si entre la vista previa y la confirmación se mueve el mercado, se aplica el nuevo (coherente con C-15).

**Por verificar:** instalación del README desde cero (`CREATE USER`/`GRANT`, `mvnw.cmd`, `DiagnosticoBD`).
