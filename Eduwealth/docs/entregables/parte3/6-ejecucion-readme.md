# 6. README actualizado

El `README.md` de la raíz del repositorio explica cómo instalar y ejecutar la aplicación (JDK 21, MySQL 8.0.16+ o MariaDB 10.2+, script SQL, `db.properties` y usuarios de prueba) y, en su apartado «Pruebas», cómo lanzar las pruebas automatizadas. Resumen:

## 6.1 Ejecutar la aplicación

```bash
cd Eduwealth
./mvnw javafx:run          # Linux / macOS / Git Bash
mvnw.cmd javafx:run        # Windows (CMD o PowerShell)
```

## 6.2 Lanzar las pruebas y los informes

```bash
./mvnw test                                  # todas las pruebas + informe de cobertura
./mvnw test -DexcludedGroups=integracion     # sin la prueba que necesita la base de datos
./mvnw test -Dtest='CasosPrueba*'            # solo algunas clases
./mvnw compile spotbugs:spotbugs             # análisis estático
./mvnw spotbugs:gui                          # ver el resultado de SpotBugs en una ventana
```

| Informe | Dónde |
|---|---|
| Resultados de las pruebas | `target/surefire-reports/` |
| Cobertura (JaCoCo) | `target/site/jacoco/index.html` |
| Análisis estático (SpotBugs) | `target/spotbugsXml.xml`; falsos positivos revisados en `spotbugs-exclude.xml` |

La prueba de integración necesita la base de datos en marcha. Si no lo está, aparece como *omitida* y el resto de pruebas se ejecuta igual.
