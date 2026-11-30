# Refactorizaciones

Punto de partida (código «antes»): commit `f3918af`. Una refactorización no cambia lo que hace la aplicación; si cambia algún caso, se indica.

| # | Refactorización | Estado |
|---|---|---|
| R1 | Clase base para los 12 `*DAOJdbc` | Hecha |
| R2 | Validaciones comunes de los servicios | Pendiente |
| R3 | Utilidades comunes de los controladores | Pendiente |

---

## R1 · Clase base `BaseDAOJdbc`

### Código inicial

Cada método de los 12 DAO repetía el mismo bloque. Por ejemplo, en `PosicionCarteraDAOJdbc`:

```java
public List<PosicionCartera> listarPorUsuario(int idUsuario) {
    try (Connection con = ConexionBD.obtenerConexion();
         PreparedStatement ps = con.prepareStatement(SELECT_BASE + " WHERE id_usuario = ? ORDER BY id_posicion")) {
        ps.setInt(1, idUsuario);
        try (ResultSet rs = ps.executeQuery()) {
            List<PosicionCartera> posiciones = new ArrayList<>();
            while (rs.next()) {
                posiciones.add(mapear(rs));
            }
            return posiciones;
        }
    } catch (SQLException e) {
        throw new DataAccessException("Error al consultar la cartera.", e);
    }
}
```

### Problema

- **Código duplicado:** abrir la conexión, asignar parámetros, recorrer el resultado y convertir `SQLException` se repetía en cada método (50 bloques `catch`). `buscarUno` estaba copiado en los DAO de usuarios, activos y divisas (`buscarUna`).
- **Poca legibilidad:** de unas 14 líneas por método, solo el SQL, los parámetros y el mensaje eran propios.
- **Inconsistencias:** al no obtener la clave generada, unos DAO lanzaban una excepción, otros no comprobaban el resultado y otros lo ignoraban.
- **Mantenimiento:** cambiar cómo se obtienen las conexiones o se tratan los errores obligaba a tocar 12 clases.

### Propuesta de la IA

Una clase abstracta en `dao.jdbc` con `listar`, `buscarUno`, `actualizarFilas` e `insertarFila`, cada una en dos versiones (con conexión propia o dentro de una `Transaccion`). Cada DAO aporta el SQL, los parámetros y un `Mapeador` que convierte una fila en un objeto.

**Alternativa descartada:** Spring JDBC o un ORM como Hibernate resuelven lo mismo, pero añaden un framework pesado que el autor había descartado.

### Cambios aplicados

El mismo método queda así:

```java
public List<PosicionCartera> listarPorUsuario(int idUsuario) {
    return listar("Error al consultar la cartera.",
            SELECT_BASE + " WHERE id_usuario = ? ORDER BY id_posicion", this::mapear, idUsuario);
}
```

| | Antes | Después |
|---|---|---|
| Líneas de los DAO | 1.235 | 724 + 162 de la clase base = 886 (−28 %) |
| Bloques `catch (SQLException …)` | 50 | 2 |

Las interfaces DAO, los servicios y las consultas SQL no cambian.

### Justificación

- El acceso a JDBC está en un solo sitio, así que la optimización O1 (conexiones) se podrá hacer sin tocar los DAO.
- Los parámetros siguen enviándose con `PreparedStatement`. Las fechas se convierten en `Timestamp` y `Date` como antes, para no alterar el tratamiento de la zona horaria.
- **Únicas diferencias:** si una inserción no devuelve su clave, ahora siempre se lanza `DataAccessException`; y `buscarUno` recorre todas las filas antes de quedarse con la primera, lo que no influye porque sus consultas buscan por clave o por un valor único, o devuelven un solo `COUNT`.

### Comprobación

Las pruebas unitarias usan DAO en memoria y no ejecutan este código. Por eso se escribió un programa temporal que llama a todos los métodos de los 12 DAO contra MySQL, con una cuenta que se borra al final: consultas, altas, cambios, bajas, transacciones confirmadas y deshechas, fechas, valores nulos y errores (correo repetido, CHECK, claves foráneas). Ejecutado antes y después, **sus 150 líneas de salida son idénticas**. Las 71 pruebas unitarias también pasan.

---

## Notas para las siguientes

**R2:** la regla del nombre está escrita igual en `AutenticacionService.validarNombre` y `PerfilService.cambiarNombre`; la longitud y la confirmación de la contraseña, en `validarPassword` y `cambiarPassword`; y el mismo esquema de lectura de un número (vacío, formato, positivo, decimales, máximo) en `SimuladorService.validarCantidad`, `PresupuestoService.validarImporte` y `AdminService.numero`. Hay que conservar los mensajes y los nombres de campo, que usa la interfaz.

**R3:** `capitalizar` y `estiloEstado` en `InicioController` y `PresupuestosController`; `estilo` en `SimuladorController` y `PresupuestosController`; variantes de `mostrarError`/`mostrarMensaje` en casi todos los controladores. Comprobar cuáles son de verdad iguales antes de unificarlas.
