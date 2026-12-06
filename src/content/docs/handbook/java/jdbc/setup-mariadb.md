---
title: "Preparar MariaDB para JDBC"
description: "Configurar esquema desechable, permisos mínimos, credenciales y prueba de conexión."
---

**Tipo:** guía práctica. **Nivel:** esencial. **Motor:** MariaDB local.

## Conocimientos previos recomendados

- [Maven y entorno Java](/handbook/tools/maven/)
- [SQL y CRUD](/handbook/sql/)
- [Connection](/handbook/java/jdbc/connection/)

## Objetivo y requisitos

Preparar un esquema de práctica y una cuenta de aplicación sin permisos administrativos. Un [esquema](/handbook/sql/relational-model/) organiza tablas y otros objetos de la base de datos. Una cuenta permite identificar al cliente; los privilegios determinan qué acciones puede ejecutar. El principio de mínimo privilegio consiste en conceder solo los permisos necesarios. Una instancia local es un servidor en ejecución en el entorno de desarrollo, no necesariamente un servidor de producción. Se presupone MariaDB instalado y en ejecución; no es una guía de instalación para todos los sistemas operativos. Trabaja en una instancia local de desarrollo que administras. No reutilices las credenciales ni los datos de producción.

## Crear esquema y cuenta

Con una cuenta administradora autorizada, ejecuta el siguiente ejemplo. Sustituye el marcador de contraseña por una contraseña local propia antes de ejecutar. Evita guardar ese valor en Git.

<!-- sql-example:sql-setup-schema-account -->
```sql
CREATE DATABASE IF NOT EXISTS preparacion_db;

CREATE USER 'academy_lab'@'localhost'
IDENTIFIED BY 'REEMPLAZAR_CON_CONTRASENA_LOCAL';

GRANT SELECT, INSERT, UPDATE, DELETE
ON preparacion_db.*
TO 'academy_lab'@'localhost';

USE preparacion_db;

CREATE TABLE IF NOT EXISTS libro (
    id INT AUTO_INCREMENT PRIMARY KEY,
    titulo VARCHAR(120) NOT NULL
);
```

Si la cuenta ya existe, revisa su configuración y permisos en vez de crear otra o modificar credenciales sin entender el estado. El host de la cuenta debe coincidir con la conexión permitida por el servidor; una aplicación en Docker puede requerir una configuración distinta. No otorgues permisos a cualquier host por defecto.

## Verificar desde el cliente

Conecta utilizando la cuenta de aplicación. El cliente solicitará la contraseña sin incluirla en el comando.

```bash
mariadb -h localhost -P 3306 -u academy_lab -p preparacion_db
```

<!-- sql-example:sql-setup-inspect -->
```sql
SELECT DATABASE();
SELECT CURRENT_USER();
SHOW GRANTS;
SELECT id, titulo FROM libro ORDER BY id;
```

Debe aparecer el esquema correcto, la cuenta efectiva y sus permisos. Una tabla vacía es un resultado válido. Un cliente es el programa que se conecta al servidor. PATH es una variable de entorno con ubicaciones donde el sistema busca comandos ejecutables. Si el cliente no está disponible en PATH, usa un cliente SQL configurado con los mismos valores.

## Configurar el proceso Java

Establece DB_USER y DB_PASSWORD como variables de entorno (valores que recibe el proceso al iniciarse) en la configuración de ejecución de tu IDE, el entorno integrado de desarrollo. En Bash puedes evitar que la contraseña quede en el historial:

```bash
export DB_USER=academy_lab
read -rs -p "Contraseña MariaDB: " DB_PASSWORD
echo
export DB_PASSWORD
```

La variable debe existir en el proceso que inicia Java. En PowerShell o el IDE, utiliza su propio mecanismo de configuración de entorno. No publiques el valor ni lo escribas en pom.xml. La URL del ejemplo es jdbc:mariadb://localhost:3306/preparacion_db.

## Checkpoint Java

Ejecuta TestConnection de la ficha [Connection](/handbook/java/jdbc/connection/) con la dependencia MariaDB Connector/J del [POM de referencia](/handbook/tools/maven/). El resultado esperado es Conexión válida: true. Después ejecuta un SELECT con el DAO antes de intentar JavaFX.

## Errores habituales

- Connection refused: confirma que el servidor escucha en el host y puerto configurados.
- Access denied: revisa contraseña, cuenta efectiva, host permitido y grants.
- Unknown database: verifica el esquema.
- No suitable driver: revisa classpath, dependencia y prefijo JDBC.
- Permission denied al crear tablas con academy_lab: la cuenta está deliberadamente limitada a CRUD; realiza cambios de esquema con la cuenta administradora.

No es necesario conceder ALL PRIVILEGES, usar root en Java ni desactivar controles de seguridad para completar el laboratorio.

## Documentación oficial

- [CREATE USER](https://mariadb.com/kb/en/create-user/)
- [GRANT](https://mariadb.com/kb/en/grant/)
- [MariaDB Connector/J](https://mariadb.com/docs/connectors/mariadb-connector-j)

## Verificar cada frontera por separado

El servidor escucha solicitudes en un host y puerto. El driver es parte de la aplicación, no del servidor. Instalar el conector Maven no inicia MariaDB; arrancar MariaDB no añade automáticamente la biblioteca al proyecto.

```text
Proceso Java → Connector/J → localhost:3306
                                  │
                           autenticación
                                  │
                           permisos de cuenta
                                  │
                           preparacion_db
```

| Prueba | Resultado esperado | Si falla |
|---|---|---|
| Conectar mediante cliente SQL | Sesión autenticada | Motor, host, puerto o credenciales |
| SELECT DATABASE() | preparacion_db | URL o esquema elegido |
| SHOW GRANTS | Permisos CRUD previstos | Cuenta efectiva y privilegios |
| TestConnection | Conexión válida | Classpath, URL JDBC o entorno |
| SELECT con DAO | Lista de datos o lista vacía | SQL, mapeo o tabla |

## Comprobación controlada de escritura

Solo en el esquema desechable recién preparado, conecta con academy_lab y ejecuta:

<!-- sql-example:sql-setup-rollback -->
```sql
START TRANSACTION;
INSERT INTO libro (titulo) VALUES ('Prueba local');
SELECT id, titulo FROM libro WHERE titulo = 'Prueba local';
ROLLBACK;
```

Con un motor transaccional como InnoDB, la fila de esta transacción no debe quedar persistida tras rollback; el contador autoincremental puede dejar un salto. Verifica desde una sesión independiente si necesitas confirmar la ausencia. No utilices datos reales para probar permisos y no concedas privilegios administrativos para corregir un fallo de conexión.

## Conceptos relacionados

- [Connection](/handbook/java/jdbc/connection/)
- [Restricciones y escrituras SQL](/handbook/sql/constraints-and-writes/)
- [Diagnóstico](/handbook/troubleshooting/)

## Verificación reproducible de los ejemplos SQL

Los bloques SQL de esta ficha están registrados en `examples/java/handbook/sql-snippets.json` y sincronizados con archivos SQL. El gate `python3 scripts/test-handbook-sql.py` arranca un contenedor MariaDB desechable sin publicar puertos y compara resultados y errores del cliente real. Ejecuta desde la raíz del repositorio con Python 3 y Docker; nunca sobre un servidor existente. Consulta los resultados de CI del commit para confirmar el PASS. Se sustituye únicamente el marcador de contraseña por un valor efímero. Se usa el cliente local dentro del contenedor, con un archivo privado y efímero (modo 0600) que contiene exclusivamente una credencial sintética de prueba. El proceso interno lee ese valor, desactiva opciones implícitas y selecciona explícitamente el socket y plugin de autenticación; la contraseña puede estar transitoriamente en los argumentos del proceso dentro del contenedor aislado, no en los argumentos del host ni en los logs. No extrapolar esta técnica de diagnóstico a credenciales reales. Se comprueba por separado la cuenta creada y la autenticación; no se verifica el prompt interactivo ni la configuración de IDE/Windows.
