---
title: "Java y POO para persistencia"
description: "Clases, encapsulamiento, constructores, colecciones, interfaces y excepciones."
---

**Alcance:** guía de aplicación de Java y POO al contexto de persistencia. No es la definición canónica de los fundamentos de programación.

## Antes de comenzar

Si estás iniciándote en Java, comprende primero qué es un [programa](/handbook/java/programming/), cómo las [variables](/handbook/java/variables/) almacenan valores de un [tipo](/handbook/java/types/), cómo se ejecutan [expresiones](/handbook/java/expressions/) y [decisiones y bucles](/handbook/java/control-flow/), y cómo se invocan [métodos](/handbook/java/methods/). La persistencia conserva datos después de terminar un proceso; consulta el [modelo relacional](/handbook/sql/relational-model/).

## Índice de conocimientos canónicos

- [Clases, objetos y encapsulamiento](/handbook/java/classes-and-objects/)
- [Genéricos](/handbook/java/generics/)
- [Colecciones y List](/handbook/java/collections/)
- [Interfaces y polimorfismo](/handbook/java/interfaces/)
- [Excepciones y try-with-resources](/handbook/java/exceptions/)
- [Lambdas e interfaces funcionales](/handbook/java/lambdas/)

Las siguientes secciones presentan una síntesis en el contexto de persistencia. Consulta las fichas independientes para profundizar.

### Conocimientos complementarios

- [Optional y ausencia de valores](/handbook/java/optional/)
- [Fechas con LocalDate y JDBC](/handbook/java/dates/)

## Modelo orientado a objetos

Una clase define estructura y comportamiento; una instancia representa un objeto concreto. Para mapear una tabla, el modelo debe representar sus atributos y proteger su estado.

<!-- example:persistence-fundamentals-model -->
```java
public final class Libro {
    private final int id;
    private final String titulo;

    public Libro(int id, String titulo) {
        this.id = id;
        this.titulo = titulo;
    }

    public int getId() { return id; }
    public String getTitulo() { return titulo; }
}
```

El ID identifica el registro, no su posición en una lista. final impide reasignar los atributos una vez construido el objeto; para editar, podemos crear otra instancia con el mismo ID y nuevos datos.

## Colecciones y genéricos

El fragmento pertenece a un método que recibe un PrintStream llamado salida; en una ejecución de consola puede usarse System.out. Importa java.util.List y java.util.ArrayList.

<!-- example:persistence-fundamentals-collection -->
```java
List<Libro> libros = new ArrayList<>();
libros.add(new Libro(1, "Java"));
libros.add(new Libro(2, "SQL"));

for (Libro libro : libros) {
    salida.println(libro.getTitulo());
}
```

`List<Libro>` expresa qué objetos se esperan. List es un contrato y ArrayList una implementación. La colección en memoria no persiste por sí misma.

## Interfaces y polimorfismo

<!-- example:persistence-fundamentals-contract -->
```java
import java.sql.SQLException;
import java.util.List;

public interface LibroDao {
    List<Libro> listarTodos() throws SQLException;
    int insertar(Libro libro) throws SQLException;
    int actualizar(Libro libro) throws SQLException;
    int eliminar(int id) throws SQLException;
}
```

La composición selecciona la implementación JDBC concreta fuera del consumidor:

<!-- example:persistence-fundamentals-composition -->
```java
LibroDao dao = new LibroDaoMySql();
```

La declaración del contrato permite cambiar la implementación sin cambiar el consumidor, si se respeta el comportamiento definido.

## Excepciones

El fragmento pertenece a mostrarCantidad, que recibe el DAO y dos PrintStream (salida y errores). SQLException es verificada: Java exige capturarla o declararla. El DAO puede propagarla; el controlador decide cómo informar al usuario.

<!-- example:persistence-fundamentals-consumer -->
```java
try {
    List<Libro> libros = dao.listarTodos();
    salida.println(libros.size());
} catch (SQLException e) {
    errores.println("No se pudieron consultar los libros");
}
```

No captures una excepción para simular éxito. El ejemplo muestra un mensaje mínimo; en un programa real conserva diagnóstico técnico apropiado sin exponer secretos.

## Recursos y buenas prácticas

Try-with-resources administra objetos AutoCloseable. No sustituye la validación de datos. Usa llaves incluso para bloques de una instrucción, nombres descriptivos, métodos pequeños, imports explícitos y una instrucción por línea. Diferencia los tipos primitivos de sus envoltorios cuando exista ausencia de valor.

## Comprobación

Crea dos instancias con títulos distintos, agrégalas a una lista y comprueba que mantienen sus valores. Luego recupera los mismos atributos desde ResultSet. Si reinicias sin persistencia, una lista creada en memoria se pierde.

## Cómo se relacionan los conceptos en una lectura JDBC

```text
fila SQL → constructor → instancia Libro → List<Libro>
                                                │
                                       contrato LibroDao
                                                │
                                           consumidor
```

El constructor reúne los valores de una fila en un objeto; los genéricos indican qué tipo contiene la lista; el DAO delimita la operación de acceso y las excepciones permiten informar fallos. Estos conocimientos no dependen de JDBC para existir. En el ejemplo de Libro, id representa una identidad del almacenamiento, distinta de la identidad de instancia o el índice de una colección. Dos lecturas del mismo registro pueden producir dos instancias con iguales datos.

### Comprobar el modelo antes de conectar

En un proyecto de práctica, coloca el modelo en Libro.java y la creación de instancias dentro de un método main de otra clase. Importa java.util.List y java.util.ArrayList. Comprueba dos libros y una lista vacía sin instalar MariaDB. Después integra la lectura JDBC y repite las expectativas con datos de prueba. La segunda prueba incorpora el motor y el driver; que la primera pase no demuestra que la segunda funcione.

## Verificación reproducible

El módulo `examples/java/handbook/maven/jdbc` reutiliza el modelo y DAO de la ficha de arquitectura. `PersistenciaFundamentosDemo` contiene los fragmentos ejecutables y `PersistenciaFundamentosTest` comprueba colección y atributos sin consultar la base, lectura real de cero y dos filas, y comunicación diferenciada de un fallo de lectura inyectado. La consulta real usa un DAO nuevo; la prueba confirma el contenido mediante SQL independiente. Ejecuta desde la raíz `xvfb-run -a bash scripts/test-jdbc-mariadb.sh` con Docker, JDK 21, Maven y Xvfb. Consulta el resultado del gate del commit antes de considerar la prueba aprobada. El fallo inyectado no equivale a una caída real del servidor.

## Conceptos relacionados

- [ResultSet](/handbook/java/jdbc/result-set/)
- [DAO y MVC](/handbook/architecture/)
- [Validación](/handbook/java/javafx/validation/)

## Documentación oficial

- [Java Learn](https://dev.java/learn/)
- [Excepciones Java](https://dev.java/learn/exceptions/)
- [Genéricos](https://dev.java/learn/generics/)

## Practicar en Academic Labs

- [Laboratorio guiado JDBC y DAO](https://academic-labs.adumun.cl/activities/dsy1102-jdbc-dao-guiado/)
- [Microdesafíos](https://academic-labs.adumun.cl/activities/dsy1102-jdbc-microdesafios/)
- [Detective JDBC](https://academic-labs.adumun.cl/activities/dsy1102-detective-jdbc/)
