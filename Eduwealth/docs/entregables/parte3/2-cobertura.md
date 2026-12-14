# 2. Informe de cobertura (JaCoCo)

Se genera con `./mvnw clean test`. El informe navegable queda en `Eduwealth/target/site/jacoco/index.html`.

## 2.1 Resultado global

![Resumen de JaCoCo por paquete](img/jacoco-resumen.png)

![Detalle del paquete service](img/jacoco-service.png)

| Paquete | Qué contiene | Líneas cubiertas | Ramas cubiertas |
|---|---|---|---|
| `service` | Reglas de negocio (RN-01…RN-08) | **711 / 779 (91,3 %)** | **290 / 339 (85,5 %)** |
| `model` | Entidades y cálculos de P&L | 266 / 407 (65,4 %) | 9 / 10 (90 %) |
| `util` | Formato, lectura de números, pool de conexiones | 73 / 151 (48,3 %) | 30 / 55 (54,5 %) |
| `dao.jdbc` | SQL contra MySQL/MariaDB | 109 / 316 (34,5 %) | 13 / 36 (36,1 %) |
| `controller` | Pantallas JavaFX | 4 / 1.769 (0,2 %) | 0 / 559 |
| **Total** | | 1.165 / 3.443 (33,8 %) | 342 / 999 (34,2 %) |

## 2.2 Interpretación

**El 34 % total no significa que la aplicación esté poco probada.** Casi dos tercios del código son pantallas JavaFX (`controller`, 1.769 líneas) y SQL (`dao.jdbc`), y su lógica está a propósito fuera de ellos: la arquitectura de 3 capas pone todas las reglas en `service`, que no depende de JavaFX ni de JDBC. Por eso la métrica que importa es la de `service`: **91 % de líneas y 85,5 % de ramas**.

Lo que queda sin cubrir, y por qué:

| Clase / zona | Cobertura | Valoración |
|---|---|---|
| `controller.*` | 0 % | Probarlas exigiría arrancar JavaFX (TestFX), fuera del alcance de la entrega. Se han probado a mano en la aplicación (entrega II) y contienen poca lógica: leen campos, llaman al servicio y muestran el resultado. |
| `dao.jdbc.*` | 34,5 % | Solo ejecutan SQL. La prueba de integración CP19 cubre los DAO del simulador (usuarios, activos, posiciones, operaciones y divisas). Los de presupuestos, educación, brokers y administración solo se han probado a mano en la aplicación: es la siguiente prueba de integración que convendría añadir. Si MariaDB no está en marcha, CP19 se omite y este paquete baja al 1 %. |
| `FabricaServicios`, `Navegador`, `Sesion`, `DiagnosticoBD` | 0 % | Montaje de objetos, navegación entre pantallas y una herramienta de consola. No tienen reglas de negocio. |
| `PanelService` | 0 % | Solo agrupa datos de otros servicios que ya están probados (simulador, presupuestos, educación). Riesgo bajo; candidato a una prueba futura. |
| Ramas de `BrokerService` (76 %) y `PerfilService` (75 %) | parcial | Son combinaciones de filtros y casos de error de la BD, con riesgo bajo. |

## 2.3 Pruebas añadidas por el análisis

El informe inicial (pruebas de la entrega II) mostraba que **`SimuladorService.resumenCartera` y `historial` (CU-06 y CU-07) solo se ejecutaban con la cartera vacía**: el bucle que calcula el P&L no realizado y convierte cada posición a la divisa base nunca se recorría. También faltaban ramas de `cotizar` y la división entre cero de `PosicionCartera.calcularPorcentajePnL`. Es código importante, porque de él salen las cifras que ve el usuario en el panel y en la cartera. Se añadieron CP21-CP23 (`CasosPruebaCarteraTest`, commit `40da109`).

| Clase | Antes (entrega II) | Después |
|---|---|---|
| `SimuladorService` | líneas 118/144 (81,9 %) · ramas 44/56 (78,6 %) | líneas 144/145 (99,3 %) · ramas 56/58 (96,6 %) |
| `AutenticacionService` | líneas 37/41 · ramas 12/16 (75 %) | líneas 38/41 · ramas 14/16 (87,5 %) |
| Paquete `service` | líneas 674/770 (87,5 %) · ramas 274/335 (81,8 %) | líneas 711/779 (91,3 %) · ramas 290/339 (85,5 %) |
| Paquete `model` | ramas 7/10 | ramas 9/10 |

## 2.4 Limitaciones: cobertura no es calidad

- Una línea cubierta solo significa que se ejecutó, no que se comprobara su resultado. Por eso, además de la cobertura, se hizo una **prueba de mutaciones** (apartado 3.2): se introdujeron 6 errores típicos y **las pruebas detectaron los 6**. Uno de ellos (porcentaje de P&L calculado sobre el valor en lugar de sobre el coste) **solo lo detectaron las pruebas añadidas por este análisis**, lo que demuestra que no se añadieron solo para subir el porcentaje.
- Al revés, el error controlado de RN-01 (apartado 3.1) estaba en una línea **ya cubierta al 100 %** por las pruebas antiguas, que no lo detectaban: faltaba el caso límite «coste igual al saldo». Una cobertura alta no sustituye al diseño de casos límite.
- JaCoCo no mide si las pruebas cubren los requisitos. Esa trazabilidad la da la tabla de casos (apartado 1.2).
