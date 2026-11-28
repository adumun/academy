# JDBC — conexión y permisos reales

ADU-225, primer incremento. JDK 21, MariaDB Connector/J 3.5.11 y JUnit Jupiter 5.11.4.

En un entorno Linux aislado con Docker, Maven, Python 3, Xvfb, Xauth y GTK 3, desde la raíz de Academy:

```bash
xvfb-run -a bash scripts/test-jdbc-mariadb.sh
```

El script crea una instancia desechable de MariaDB 11.4, enlazada exclusivamente a 127.0.0.1:3306, con credenciales aleatorias no persistidas. La cuenta de aplicación tiene únicamente SELECT, INSERT, UPDATE y DELETE en el esquema de práctica. El host % se usa exclusivamente dentro del contenedor efímero para admitir el acceso desde el puente Docker; no es una configuración recomendada para un servidor compartido. No se monta un volumen de datos. La imagen se registra por digest y el servidor registra su versión. No usar contra una instancia existente ni ejecutar con el puerto ocupado.

Los cinco casos previstos comprueban sesión/esquema, salida de la ficha, rechazo de credenciales, permisos y lectura/cierre de recursos. No certifican CRUD, transacciones, conversiones ni integración JavaFX–DAO; esos son incrementos posteriores de ADU-225. El resultado se verifica en CI, no se presume.

## Segundo incremento — sentencias y resultados

Las fichas PreparedStatement y ResultSet añaden nueve fragmentos canónicos, incluido CursorDemo desconectado. Los ejemplos de sentencias y mapeo comparten un modelo Libro mínimo. El harness añade la tabla de práctica detalle_libro para probar NULL, DATE y DECIMAL, sin modificar el contrato de libro. Cada caso de JdbcStatementsTest abre una sesión exclusiva, desactiva auto-commit y revierte sus datos al terminar; no presupone IDs consecutivos ni orden de ejecución de JUnit. La lectura del fragmento que consulta ID 7 usa una fila explícita de prueba.

Se esperan doce casos adicionales: búsqueda presente/ausente, actualización, apóstrofos como datos, clave generada, fecha nula/válida, lectura de ID fijo, cero/una/múltiples filas, mapeo separado, NULL/cero y tipos, parámetros inválidos, alias/etiqueta inexistente, y cursor en memoria. El rollback del fixture es aislamiento de pruebas, no certificación de la ficha de transacciones. La evidencia de persistencia tras commit y de integración JavaFX–DAO sigue pendiente.

## Tercer incremento — CRUD, DAO y persistencia

Las fichas CRUD y MVC/DAO comparten la implementación canónica LibroDaoMySql y su contrato de conteos y SQLException. LibroDaoMemoria es un ejemplo deliberadamente parcial con IDs únicos asignados por el llamador; no se declara equivalente a la generación de identidad en MariaDB. El bloque de consumo JavaFX reutiliza la región del controlador TableView existente, todavía con contrato de lectura y sin integración JDBC.

Se esperan ocho casos de JdbcCrudDaoTest: listado vacío, inserción confirmada desde SQL independiente, identidad con títulos repetidos, actualización y eliminación presente/ausente, rechazo de NULL sin ocultar SQLException, contrato parcial en memoria, y persistencia entre procesos JVM distintos. Se usa el mismo servidor efímero y se limpian solo las filas con el prefijo exclusivo de cada caso; las demás pruebas conservan su aislamiento. No equivale a reiniciar el servidor MariaDB, probar durabilidad ante caída ni certificar transacciones de negocio. El flujo JavaFX–DAO–MariaDB queda pendiente.

## Cuarto incremento — transacciones

La ficha Transacciones JDBC se vincula al método canónico TransaccionesDemo.actualizarPar. Se explicita el contrato de dos IDs distintos, títulos suministrados y conteo de una fila por sentencia; se intenta rollback ante SQLException o RuntimeException y se conservan errores suprimidos. Un conteo inesperado no prueba necesariamente inexistencia. La conexión es exclusiva y la sentencia se cierra antes de commit. No se promete conocer el resultado de un commit cuya respuesta se pierde.

JdbcTransactionsTest propone ocho casos: commit de la unidad canónica, rollback ante restricción NOT NULL en segunda sentencia, rollback ante conteo inesperado en segunda sentencia, rechazo de identidad duplicada, visibilidad antes/después de commit desde un observador READ_COMMITTED, rollback explícito, savepoint/rollback parcial y auto-commit. Las filas de preparación se confirman y se limpian por sus IDs generados, independientemente de sus títulos. No se cambia el esquema ni se agregan privilegios. El gate requiere los ocho casos exactos y conserva los 25 anteriores. No certifica crash recovery, aislamiento exhaustivo, pool ni integración JavaFX–DAO–MariaDB.

## Quinto incremento — JavaFX y persistencia integrada

CatalogoJdbcApp carga catalogo-jdbc.fxml e inyecta el mismo LibroDaoMySql en CatalogoJdbcController. El módulo JDBC incorpora JavaFX 21.0.6; no se duplican el modelo ni el DAO JDBC. La aplicación educativa opera de forma síncrona y elimina por selección explícita, sin confirmación modal. La ficha javafx-integration contiene las fuentes canónicas y el arranque manual.

El gate completo requiere pantalla (en CI se usa Xvfb). El script genera además una cuenta efímera academy_readonly con SELECT únicamente y credenciales aleatorias enmascaradas. Ocho pruebas FxJdbcIntegrationTest cubren controles CRUD, refresco y cambios externos, validación, conteo cero, fallo controlado de lectura, escritura real con refresco fallido, rechazo real por permisos y reinicio de aplicación en JVM independientes. Los casos de lectura fallida usan un decorador explícito; las escrituras normales delegan al DAO real. Se valida SQL independiente y se limpian registros por prefijo de prueba. No se certifica reinicio del servidor, evaluación visual ni distribución modular.
