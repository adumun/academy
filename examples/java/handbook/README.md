# Ejemplos ejecutables del Handbook

Lote fundamentos: métodos, variables, tipos, expresiones, control de flujo y referencias. Cada concepto tiene fuentes y pruebas; no un repositorio por cápsula. JDK 21 y Node.js. `npm run sync:snippets` regenera los bloques registrados; `npm run validate:snippets` detecta divergencias; `npm run test:java-sources` compila y ejecuta las clases y pruebas reales. La suite histórica de 34 ejemplos sigue disponible mediante `npm run test:java-examples`. `test-suites.json` registra ejecuciones por concepto; las clases de fragmentos ejecutan las regiones mostradas y verifican resultados o salidas. No se ha migrado el resto del Handbook. Los proyectos integradores permanecen en `examples/java/projects/`.

Los archivos de `negative/` son deliberadamente inválidos; no forman parte de las suites positivas. `negative-cases.json` vincula cada caso con la ficha y el diagnóstico esperado de javac 21. El runner exige código de salida 1 y exactamente el diagnóstico esperado; un fallo arbitrario de compilación no cuenta como prueba exitosa.

Lote POO: clases/objetos/encapsulamiento, constructores, colaboración/composición, herencia, clases abstractas e interfaces. Las pruebas adicionales comprueban invariantes, alias, límites, despacho y sustitución. El método amplitud devuelve long para preservar el rango completo de int.

Lote Java intermedio: arrays, colecciones, genéricos, lambdas, streams y Optional. Los fragmentos son regiones de clases compilables; las suites ejercitan contratos y casos de frontera.

Excepciones, fechas y archivos incluyen pruebas de límites de aplicación con DAO/JDBC simulados y recursos temporales reales. Los dobles de prueba no equivalen a integración con base de datos.

Módulos Maven: `maven-snippets.json` registra fichas con dependencias externas para el mismo gate de sincronización. `test-java-sources.mjs` conserva su alcance JDK puro; el job `maven-json-junit` ejecuta pruebas de bibliotecas reales y una regresión deliberada en copia temporal. Comando: `mvn -B -ntp -f examples/java/handbook/maven/json-junit/pom.xml clean test`.

ADU-224: módulo Maven `maven/javafx/`, fuentes Java y FXML canónicas y job Xvfb separado. No equivale a revisión visual ni integración MariaDB.

## Cierre de ejemplos Java autónomos (ADU-236)

Cinco fichas nuevas sincronizadas con fuentes ejecutables: programación (Hola), igualdad y hash, Scanner (incluido reintento ante entrada inválida), paquetes/imports (ejecución por nombre cualificado app.PaquetesDemo) y Observer (publicación, retiro y snapshot de suscriptores). El índice JDBC referencia la misma región listarTodos ya ejecutada en el módulo MariaDB; no duplica implementación. Se añaden ocho ejecuciones JDK con salidas exactas; igualdad y Observer incluyen comprobaciones de contrato. No se declara cobertura de concurrencia en Observer ni validación interactiva de terminal real en Scanner. Resultados pendientes del gate CI.

## Inventario de verificación del Handbook (ADU-236)

El inventario se deriva de snippets.json, maven-snippets.json y verification-inventory.json. `node scripts/check-handbook-java-inventory.mjs` exige una clasificación única para cada ficha Markdown/MDX y que los bloques Java/XML exteriores estén registrados; ignora fences literales anidados en ejemplos Markdown. Un PASS de inventario indica clasificación, no calidad pedagógica ni ejecución de todo el contenido. Las fichas restantes tienen estrategia y estado pending-review, no un PASS artificial. Las fichas canónicas deben superar además los gates de sincronización y ejecución correspondientes.

Se incorporan Java/POO aplicado a persistencia (mismo Libro y LibroDao, tres pruebas adicionales de colección, consulta real y fallo de lectura inyectado), Main del experimento de entorno (salida 10, no depurador interactivo) y el POM real del módulo JDBC/JavaFX (sin plugin javafx:run). El POM se sincroniza como XML y se construye con el gate JDBC. El resto requiere revisión de contenido, SQL real, JSON, procedimientos de herramientas o navegación. No se certifica revisión visual o entorno Windows. CI pendiente para el incremento.

## SQL publicado (ADU-236)

Cinco fichas y 14 bloques se registran en sql-snippets.json con archivos SQL canónicos. `python3 scripts/test-handbook-sql.py --sync-only` compara cada bloque y marcador. Sin opción, el script crea exclusivamente su propio contenedor MariaDB 11.4 con red desactivada y sin puertos publicados, prueba los cinco grupos, usa una base de práctica reinicializada entre grupos y elimina el contenedor al salir. Se comparan filas exactas y códigos de error de MariaDB (duplicados, CHECK, NOT NULL, claves foráneas, permisos y credenciales). La ficha setup usa el marcador de contraseña sustituido por un valor aleatorio; conecta con la cuenta localhost mediante el cliente interno sin prompt interactivo. El gate no certifica instalación local, IDE, Windows ni otros motores. El inventario diferencia 54 fichas Java/XML, 5 SQL y 22 pendientes; CI debe confirmar los resultados de ejecución.

## JSON y herramientas (ADU-236)

Cinco fichas y diez bloques en `tool-snippets.json`; `python3 scripts/test-handbook-tools.py --sync-only` verifica coincidencia exacta. Para ejecución completa: Python 3 con Mistune 3.2.1 (`python -m pip install mistune==3.2.1` en entorno virtual), Git, JDK 21, Bash y PowerShell (`pwsh`). Se contrasta JSON con tipos exactos y rechazos de sintaxis/política; comandos Git publicados en repo temporal sin remoto, historia divergente y merge de dos padres; Markdown con HTML y listas de tareas sin ejecutar bloques internos; Bash y PowerShell Linux con rutas con espacios. No certifica Windows, GitHub remoto, perfil interactivo, enlaces externos ni visualización Starlight. Inventario previsto: 54 Java/XML + 5 SQL + 5 JSON/herramientas + 17 pendientes = 81. CI pendiente.

## Revisión conceptual y navegación (ADU-236)

`editorial-review.json` registra la revisión semántica de 16 fichas conceptuales y una de navegación: observación, mejora, caso razonado, resultado esperado y limitación por recurso. `editorial-reviewed` expresa una revisión editorial del contenido, no ejecución ni aceptación del propietario. Se mantiene separado de los manifests ejecutables. El inventario clasifica 54 Java/XML, 5 SQL, 5 JSON/herramientas y 17 revisadas editorialmente, sin pendientes del inventario actual; el gate comprueba que la sección razonada coincide con su registro. `npm run validate:handbook-navigation` exige rutas alcanzables desde el índice por enlaces internos (excluye fences y recursos gráficos), sin destinos inexistentes y con taxonomía válida. CI ejecuta también los validadores existentes de contenido y taxonomía. No certifica enlaces externos, navegación manual, render visual ni calidad semántica automáticamente. La revisión de las otras clases de recursos de ADU-236 queda fuera de este lote.
