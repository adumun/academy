---
title: "Transacciones JDBC"
description: "Auto-commit, commit, rollback y límites de una unidad de trabajo."
---

## Qué problema resuelven

Una transacción agrupa operaciones relacionadas que deben confirmarse juntas o revertirse. Confirmar (commit) aplica los cambios pendientes según las garantías del motor; revertir (rollback) descarta los cambios no confirmados de esa unidad. Una unidad de trabajo representa una operación completa del negocio, que puede requerir varias sentencias SQL. El motor es el componente que administra almacenamiento e integridad de los datos (consulta [modelo relacional](/handbook/sql/relational-model/)). Ejemplo: crear un préstamo y marcar un libro como no disponible; no conviene confirmar solo una de las dos operaciones.

## API

| Método | Efecto |
| --- | --- |
| getAutoCommit() | Consulta modo automático |
| setAutoCommit(false) | Inicia control explícito de confirmación |
| commit() | Confirma cambios pendientes |
| rollback() | Revierte cambios pendientes |

En modo auto-commit, cada sentencia se confirma cuando se completa según el contrato JDBC. No confundas ejecutar una sentencia con completar una unidad de negocio.

## Ejemplo focalizado

La clase canónica TransaccionesDemo usa una conexión exclusiva para la unidad de trabajo, con dos identificadores distintos y títulos suministrados por el llamador. Actualiza ambos títulos o intenta revertir los cambios pendientes ante un fallo. El laboratorio utiliza una tabla InnoDB de práctica; para el camino exitoso usa títulos nuevos, distintos de los valores anteriores.

<!-- example:jdbc-transaction-pair -->
```java
public void actualizarPar(int idA, String tituloA,
        int idB, String tituloB) throws SQLException {

    if (idA == idB) {
        throw new IllegalArgumentException("Se requieren dos libros distintos");
    }

    String sql = "UPDATE libro SET titulo = ? WHERE id = ?";

    try (Connection con = DatabaseConnection.getConnection()) {
        con.setAutoCommit(false);

        try {
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, tituloA);
                ps.setInt(2, idA);
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Primera actualización no confirmada");
                }

                ps.setString(1, tituloB);
                ps.setInt(2, idB);
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Segunda actualización no confirmada");
                }
            }

            con.commit();
        } catch (SQLException | RuntimeException e) {
            try {
                con.rollback();
            } catch (SQLException rollbackError) {
                e.addSuppressed(rollbackError);
            }
            throw e;
        }
    }
}
```

El ejemplo exige un conteo de uno por cada UPDATE antes del commit: si una operación no satisface ese contrato, se revierte la unidad. Un conteo distinto de uno es un fallo del contrato, no necesariamente prueba de inexistencia del ID: el significado del conteo depende de si el driver informa filas coincidentes o modificadas. Se rechazan IDs iguales y se permite que una restricción NOT NULL del motor provoque el fallo controlado en la segunda sentencia. En un servicio real valida además las entradas según las reglas de negocio. Algunas sentencias DDL (instrucciones que definen estructuras, como CREATE o ALTER) generan commits implícitos según el motor. Consulta [SQL y CRUD](/handbook/sql/).

## ACID y límites · complementario

Atomicidad: confirmar o revertir la unidad. Consistencia: preservar reglas de integridad. Aislamiento: controlar interferencias entre transacciones concurrentes. Durabilidad: conservar cambios confirmados según garantías del motor y configuración. JDBC configura la sesión, pero el motor aplica estas garantías.

| API de Connection | Propósito |
| --- | --- |
| getTransactionIsolation() | Nivel de aislamiento actual |
| setTransactionIsolation(int) | Solicitar otro nivel soportado |
| setSavepoint() | Punto intermedio para rollback parcial |
| rollback(Savepoint) | Revertir hasta el punto indicado |
| releaseSavepoint(Savepoint) | Liberar el punto |

Evita cambiar el nivel de aislamiento durante una transacción activa: el resultado puede depender del driver. Una sentencia sin coincidencias puede retornar cero sin lanzar excepción: por eso el ejemplo verifica el conteo y convierte una respuesta distinta de uno en un fallo de la unidad de trabajo. Si necesitas distinguir un registro ausente de una actualización sin cambios, define una consulta de existencia y la estrategia de concurrencia correspondiente. Un error durante el commit o su respuesta de red puede dejar incertidumbre sobre el resultado; no reintentes escrituras automáticamente sin una estrategia de reconciliación (comprobar qué ocurrió antes de decidir) o idempotencia (repetir la misma operación lógica sin duplicar su efecto).

Una transacción no debe permanecer abierta mientras el usuario piensa en un diálogo. Primero recoge y valida entradas, luego ejecuta una unidad de trabajo breve. Los [recursos y excepciones](/handbook/java/exceptions/) ayudan a delimitar la propiedad de conexión y rollback.

## Prueba y advertencias

En un esquema desechable, provoca un fallo controlado en la segunda modificación y verifica que la primera tampoco quede confirmada. No mezcles conexiones independientes esperando que formen una única transacción. En aplicaciones con pool, el ciclo de vida y el restablecimiento de estado dependen de su configuración.

Esta ficha es ampliación: no exige incorporar transacciones al laboratorio CRUD simple si no forman parte del enunciado.

## Confirmación explícita y trayectoria de error

![Con auto-commit desactivado, dos cambios forman una unidad. Si ambos completan correctamente se confirma; si falla una operación, se revierte lo pendiente.](/diagrams/jdbc-transaction.svg)

| Momento | Sesión propia | Otras sesiones |
|---|---|---|
| Antes de los cambios | Estado original | Estado original |
| Cambios ejecutados sin commit | Puede leer sus propios cambios | Visibilidad según aislamiento y motor |
| Commit exitoso | Estado confirmado | Visible según aislamiento y momento de lectura |
| Rollback exitoso antes de commit | Cambios pendientes revertidos | No se consolidan esos cambios |

La tabla supone un motor transaccional y operaciones DML. El aislamiento regula interacciones con otras transacciones; no significa que todos los motores tengan idénticas garantías. Commit puede fallar o perderse la respuesta: un error de comunicación no siempre permite saber si el motor confirmó. No prometas rollback sobre una transacción que ya se confirmó.

## Prueba de integración independiente

Crea dos registros desechables con valores iniciales conocidos. En una misma conexión desactiva auto-commit, ejecuta la primera modificación y provoca una violación de restricción en la segunda. Captura el fallo, revierte y verifica ambos valores usando otra conexión después del rollback. Repite con dos modificaciones válidas y commit. No utilices CREATE/ALTER para simular un fallo dentro de esa unidad: algunos motores confirman implícitamente el DDL.

El ejemplo intenta rollback ante SQLException o RuntimeException producidas durante la unidad y conserva cualquier SQLException de rollback como excepción suprimida. Cierra la sentencia antes de confirmar y utiliza una conexión propia, no un pool. Un fallo al confirmar o cerrar la conexión puede ser compatible con cambios ya confirmados; no debe anunciarse que todo fue revertido sin comprobar el resultado. Si se utiliza un pool, verifica además el restablecimiento del estado de sesión según su contrato.

El harness utiliza observadores independientes con READ_COMMITTED para comprobar que los cambios no confirmados no sean visibles y que los cambios confirmados sí lo sean. También verifica rollback explícito, rollback parcial mediante savepoint, el modo auto-commit y los caminos de éxito, restricción NOT NULL y conteo inesperado de actualizarPar. Estas pruebas cubren atomicidad y visibilidad bajo el aislamiento indicado; no demuestran durabilidad ante una caída del servidor ni todos los niveles de aislamiento.

## Conceptos relacionados

- [Connection](/handbook/java/jdbc/connection/)
- [CRUD](/handbook/java/jdbc/crud/)

## Documentación oficial

- [Connection, Java 21](https://docs.oracle.com/en/java/javase/21/docs/api/java.sql/java/sql/Connection.html)
