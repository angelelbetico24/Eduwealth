# Refactorizaciones

Punto de partida (código «antes»): commit `f3918af`. Una refactorización no cambia lo que hace la aplicación; si cambia algún caso, se indica.

| # | Refactorización | Estado |
|---|---|---|
| R1 | Clase base para los 12 `*DAOJdbc` | Pendiente |
| R2 | Validaciones comunes de los servicios | Pendiente |
| R3 | Utilidades comunes de los controladores | Pendiente |

## Notas

**R2:** la regla del nombre está escrita igual en `AutenticacionService.validarNombre` y `PerfilService.cambiarNombre`; la longitud y la confirmación de la contraseña, en `validarPassword` y `cambiarPassword`; y el mismo esquema de lectura de un número (vacío, formato, positivo, decimales, máximo) en `SimuladorService.validarCantidad`, `PresupuestoService.validarImporte` y `AdminService.numero`. Hay que conservar los mensajes y los nombres de campo, que usa la interfaz.

**R3:** `capitalizar` y `estiloEstado` en `InicioController` y `PresupuestosController`; `estilo` en `SimuladorController` y `PresupuestosController`; variantes de `mostrarError`/`mostrarMensaje` en casi todos los controladores. Comprobar cuáles son de verdad iguales antes de unificarlas.

**Alternativa descartada:** un ORM (Hibernate) o Spring JDBC eliminarían el código repetido de los DAO, pero el autor descartó los frameworks pesados.
