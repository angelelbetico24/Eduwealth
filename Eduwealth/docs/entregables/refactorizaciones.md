# Refactorizaciones

Punto de partida (código «antes»): commit `f3918af`. Una refactorización no cambia lo que hace la aplicación; si cambia algún caso, se indica.

| # | Refactorización | Estado |
|---|---|---|
| R1 | Clase base para los 12 `*DAOJdbc` | Hecha (`1207d91`) |
| R2 | Validaciones comunes de los servicios | Hecha (`f35ab8d`) |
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

## R2 · Validaciones comunes (`Validaciones`)

### Código inicial

La misma regla estaba escrita en varios servicios. El nombre del usuario, en `AutenticacionService.validarNombre` y otra vez en `PerfilService.cambiarNombre`:

```java
if (nombre == null || nombre.isBlank()) {
    throw new ValidacionException("nombre", "Introduce tu nombre.");
}
String limpio = nombre.trim();
if (limpio.length() > LONGITUD_MAXIMA_NOMBRE) {
    throw new ValidacionException("nombre", "El nombre no puede superar los 100 caracteres.");
}
```

Y la lectura de un número, en `SimuladorService.validarCantidad`, `PresupuestoService.validarImporte` y `AdminService.numero`; solo cambiaban los textos y los límites:

```java
if (texto == null || texto.isBlank()) {
    throw new ValidacionException(campo, "Introduce un importe.");
}
BigDecimal importe;
try {
    importe = Numeros.leer(texto);
} catch (NumberFormatException e) {
    throw new ValidacionException(campo, "El importe debe ser un número (por ejemplo 25, 12,50 o 1.000).");
}
if (importe.signum() <= 0) {
    throw new ValidacionException(campo, "El importe debe ser mayor que cero.");
}
if (importe.stripTrailingZeros().scale() > 2) {
    throw new ValidacionException(campo, "El importe admite como máximo 2 decimales.");
}
if (importe.compareTo(IMPORTE_MAXIMO) > 0) {
    throw new ValidacionException(campo, "El importe es demasiado grande.");
}
```

### Problema

- **Código duplicado** en cinco servicios: nombre, contraseña, textos con longitud máxima y números.
- **Riesgo de que las reglas diverjan.** Ya había pasado algo parecido: el error de `1.000` leído como 1 (commit `5d8844e`) hubo que corregirlo en tres servicios. También había dos constantes distintas para el máximo de 100 caracteres del nombre.
- **Dependencia innecesaria:** `PerfilService` usaba la longitud mínima de contraseña de `AutenticacionService`.

### Propuesta de la IA

Una clase de apoyo `Validaciones`, interna del paquete `service`, con los textos, los datos de la cuenta y un *record* `ReglaNumero` que describe cada número (nombre, mensajes, decimales y máximo).

**Alternativas descartadas:**
- Bean Validation (anotaciones): añade una dependencia y no encaja con números escritos en formato español.
- Un método con siete parámetros en lugar de `ReglaNumero`: las llamadas serían difíciles de leer.
- Llevar también aquí las reglas propias de un módulo (correo, fecha del gasto, saldo): no están repetidas y se entienden mejor en su servicio.

### Cambios aplicados

```java
private static final Validaciones.ReglaNumero REGLA_IMPORTE = new Validaciones.ReglaNumero("El importe",
        "Introduce un importe.", " (por ejemplo 25, 12,50 o 1.000)", 2, IMPORTE_MAXIMO);

public BigDecimal validarImporte(String texto, String campo) {
    return REGLA_IMPORTE.leer(texto, campo).setScale(2, RoundingMode.UNNECESSARY);
}
```

| | Antes | Después |
|---|---|---|
| Líneas de validación en los 5 servicios | 132 eliminadas | 24 nuevas + 100 de `Validaciones` (con comentarios) |
| Copias de la lectura de un número | 3 | 1 |
| Copias de la regla del nombre, de la longitud y de la confirmación de contraseña | 2 de cada | 1 de cada |

El total de líneas apenas baja (−8): la mejora es que cada regla está en un único sitio. Las firmas públicas `validarCantidad` y `validarImporte`, que usan los controladores y los tests, no cambian. Desaparece la constante pública `AutenticacionService.LONGITUD_MINIMA_PASSWORD`, que solo usaban los dos servicios.

### Justificación

- Cambiar una regla común (por ejemplo, la longitud mínima de contraseña) se hace en un solo sitio.
- Las reglas se pueden probar por separado (`ValidacionesTest`, 3 pruebas que comprueban campo y mensaje exactos).
- **Única diferencia:** el nombre y el concepto se recortan con `strip()` en lugar de `trim()`, como ya hacía el panel de administración. Solo se nota con espacios Unicode especiales o caracteres de control al principio o al final.

### Comprobación

Un programa temporal ejecutó los cinco servicios con DAO en memoria y entradas límite (vacías, longitudes exactas y superadas, ceros, negativos, decimales, puntos de miles, máximos), anotando el valor o el campo y el mensaje. **Las 561 líneas son idénticas antes y después.** Pasan las 74 pruebas unitarias.

### Detectado al refactorizar (corregido después, en un commit aparte)

- El panel de administración mostraba «La opción A **es obligatorio**» (concordancia). Ahora: «no puede estar en blanco».
- Con una comisión negativa decía «debe ser mayor que cero», aunque 0 sí se admite. Ahora: «no puede ser negativa».

---

## Notas para la siguiente

**R3:** `capitalizar` y `estiloEstado` en `InicioController` y `PresupuestosController`; `estilo` en `SimuladorController` y `PresupuestosController`; variantes de `mostrarError`/`mostrarMensaje` en casi todos los controladores. Comprobar cuáles son de verdad iguales antes de unificarlas.
