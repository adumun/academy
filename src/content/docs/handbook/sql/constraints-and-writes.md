---
title: "Restricciones y modificaciones SQL"
description: "Integridad, INSERT, UPDATE, DELETE, claves y verificación de cambios."
---

**Tipo:** explicación y guía práctica. **Nivel:** esencial a complementario.

## Conocimientos previos recomendados

- [SQL y CRUD](/handbook/sql/)
- [Consultas SQL](/handbook/sql/queries/)

## Integridad relacional

La integridad significa que los datos respetan las reglas y relaciones del esquema. Una [clave primaria](/handbook/sql/relational-model/) identifica un registro; una clave foránea vincula un registro con otro existente. Una restricción es una regla declarada en la base. Un predicado es una condición lógica que se evalúa sobre valores (consulta [expresiones y condiciones](/handbook/java/expressions/)).

| Restricción | Qué protege |
| --- | --- |
| PRIMARY KEY | Identidad única y no nula de una fila |
| FOREIGN KEY | Existencia de una referencia válida |
| UNIQUE | Unicidad según las reglas del motor |
| NOT NULL | Ausencia prohibida |
| CHECK | Predicado sobre los datos |
| DEFAULT | Valor predeterminado cuando se omite la columna |

Una validación en JavaFX mejora la interacción, pero el motor debe proteger las reglas que deben cumplirse aunque otro cliente escriba. Un CHECK de longitud, por ejemplo, no reemplaza las reglas de negocio sobre contenido.

## Escrituras seguras

Ejecuta únicamente sobre preparacion_db desechable. Usa un motor transaccional como InnoDB, encargado del almacenamiento y de las garantías de [transacción](/handbook/java/jdbc/transactions/), para poder confirmar o revertir cambios.

<!-- sql-example:sql-write-insert -->
```sql
INSERT INTO libro (titulo)
VALUES ('Manual de Java');

SELECT id, titulo
FROM libro
WHERE titulo = 'Manual de Java';
```

Comprueba qué ID generó la base. En Java, la ficha [PreparedStatement](/handbook/java/jdbc/prepared-statement/) explica la recuperación de claves. Si el título no es único, no lo uses como identificador.

## Actualizar y eliminar

Antes de modificar, ejecuta un SELECT con exactamente el mismo WHERE. El ID 1 es ilustrativo: sustitúyelo por el registro de prueba que elegiste.

<!-- sql-example:sql-write-rollback -->
```sql
START TRANSACTION;

SELECT id, titulo FROM libro WHERE id = 1;

UPDATE libro
SET titulo = 'Java actualizado'
WHERE id = 1;

SELECT ROW_COUNT() AS filas_afectadas;
SELECT id, titulo FROM libro WHERE id = 1;

ROLLBACK;
```

Comprueba que la modificación se revierte. ROW_COUNT debe consultarse inmediatamente después de la escritura. En un flujo real, el usuario autorizado decide si confirma con COMMIT.

DELETE elimina filas, DROP elimina objetos del esquema y TRUNCATE vacía una tabla con semántica particular del motor. No los intercambies.

## Claves y relaciones

Una clave foránea puede impedir eliminar un libro con préstamos. ON DELETE CASCADE o SET NULL tienen consecuencias de negocio diferentes; no las actives solo para evitar un error de integridad. Revisa el contrato y el ciclo de vida de los registros.

## Diagnóstico

| Síntoma | Qué revisar |
| --- | --- |
| Duplicate entry | Clave primaria o única existente |
| Column cannot be null | Restricción NOT NULL y valor enviado |
| Cannot delete or update a parent row | Referencias dependientes |
| Cero filas afectadas | WHERE, identidad y semántica de conteo |
| Varias filas inesperadas | Detener operación, revisar condición y transacción |

La aplicación debe conservar la diferencia entre ausencia, rechazo de integridad y error de acceso. Consulta [CRUD JDBC](/handbook/java/jdbc/crud/) y [transacciones JDBC](/handbook/java/jdbc/transactions/).

## Qué protege cada regla y dónde se verifica

Una restricción declarada en el esquema pertenece al contrato de almacenamiento y se aplica incluso cuando la escritura no procede de la aplicación habitual. DEFAULT no es una comprobación de validez: proporciona un valor cuando corresponde según la sentencia y el motor. UNIQUE no equivale necesariamente a NOT NULL; el tratamiento de NULL depende del motor. CHECK evalúa una condición; si necesitas rechazar ausencia, declara además NOT NULL.

### Ejemplo de integridad sin GUI

<!-- sql-example:sql-constraint-schema -->
```sql
CREATE TABLE nivel_demo (
    id INT PRIMARY KEY,
    etiqueta VARCHAR(30) NOT NULL UNIQUE,
    valor INT NOT NULL CHECK (valor BETWEEN 0 AND 100)
);
INSERT INTO nivel_demo VALUES (1, 'A', 30);
```

En una versión de MariaDB que aplique CHECK y un esquema desechable, prueba las siguientes sentencias por separado (cada una debe fallar):

<!-- sql-example:sql-constraint-rejections -->
```sql
INSERT INTO nivel_demo VALUES (1, 'B', 20);
INSERT INTO nivel_demo VALUES (2, 'A', 20);
INSERT INTO nivel_demo VALUES (3, 'C', -1);
INSERT INTO nivel_demo VALUES (4, 'D', NULL);
```

La primera viola identidad, la segunda unicidad de etiqueta, la tercera rango y la cuarta presencia obligatoria. Consulta después SELECT para confirmar que solo permanece la fila válida. No reemplaces esta comprobación con un mensaje de éxito de la aplicación. En cambios múltiples, define una unidad transaccional y evita DDL que pueda producir commit implícito.

## Documentación oficial

- [Constraints](https://mariadb.com/kb/en/constraint/)
- [UPDATE](https://mariadb.com/kb/en/update/)
- [DELETE](https://mariadb.com/kb/en/delete/)
- [START TRANSACTION](https://mariadb.com/kb/en/start-transaction/)

## Verificación reproducible de los ejemplos SQL

Los bloques SQL de esta ficha están registrados en `examples/java/handbook/sql-snippets.json` y sincronizados con archivos SQL. El gate `python3 scripts/test-handbook-sql.py` arranca un contenedor MariaDB desechable sin publicar puertos y compara resultados y errores del cliente real. Ejecuta desde la raíz del repositorio con Python 3 y Docker; nunca sobre un servidor existente. Consulta los resultados de CI del commit para confirmar el PASS. Los datos de preparación y las consultas de comprobación complementan los bloques publicados; no constituyen ejemplos alternativos.
