---
title: "JavaFX, DAO y MariaDB de extremo a extremo"
description: "Catálogo CRUD con FXML, controlador, DAO JDBC y comprobación independiente de persistencia."
---

## Objetivo y requisitos

Integrar [FXML y Controller](/handbook/java/javafx/fxml-controller/), [TableView](/handbook/java/javafx/table-view/), [validación](/handbook/java/javafx/validation/) y [CRUD JDBC](/handbook/java/jdbc/crud/) con el contrato [LibroDao](/handbook/architecture/). Usar el mismo Libro, LibroDaoMySql y DatabaseConnection de los ejemplos JDBC, sin duplicar sus implementaciones.

JDK 21, JavaFX 21.0.6, Connector/J 3.5.11 y MariaDB local. Prepara el esquema y variables de entorno según [Preparar MariaDB](/handbook/java/jdbc/setup-mariadb/). No uses credenciales ni datos reales.

## Vista FXML

<!-- example:jdbc-fx-view -->
```xml
<?xml version="1.0" encoding="UTF-8"?>
<?import javafx.geometry.Insets?>
<?import javafx.scene.control.*?>
<?import javafx.scene.layout.*?>
<VBox xmlns="http://javafx.com/javafx/21" xmlns:fx="http://javafx.com/fxml/1"
      fx:controller="CatalogoJdbcController" spacing="12">
    <padding><Insets top="16" right="16" bottom="16" left="16"/></padding>
    <Label text="Catálogo de libros"/>
    <TextField fx:id="titulo" promptText="Título del libro"/>
    <HBox spacing="8">
        <Button fx:id="btnGuardar" text="Guardar" onAction="#guardar"/>
        <Button fx:id="btnActualizar" text="Actualizar" onAction="#actualizar"/>
        <Button fx:id="btnEliminar" text="Eliminar" onAction="#eliminar"/>
        <Button fx:id="btnRefrescar" text="Refrescar" onAction="#refrescar"/>
    </HBox>
    <TableView fx:id="tabla" VBox.vgrow="ALWAYS">
        <columns>
            <TableColumn fx:id="colId" text="ID" prefWidth="90"/>
            <TableColumn fx:id="colTitulo" text="Título" prefWidth="420"/>
        </columns>
    </TableView>
    <Label fx:id="estado" wrapText="true"/>
</VBox>
```

La tabla representa una lectura del motor, no el almacenamiento. Actualizar y eliminar requieren una fila seleccionada. Guardar crea una fila nueva aunque haya selección. El botón Eliminar actúa directamente sobre la fila seleccionada en este laboratorio; en una aplicación de uso real incorpora confirmación o una política de recuperación apropiada.

## Controlador y contrato

<!-- example:jdbc-fx-controller -->
```java
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

import java.sql.SQLException;
import java.util.Objects;

public final class CatalogoJdbcController {
    private final LibroDao dao;

    @FXML private TableView<Libro> tabla;
    @FXML private TableColumn<Libro, Integer> colId;
    @FXML private TableColumn<Libro, String> colTitulo;
    @FXML private TextField titulo;
    @FXML private Label estado;

    public CatalogoJdbcController(LibroDao dao) {
        this.dao = Objects.requireNonNull(dao);
    }

    @FXML
    private void initialize() {
        colId.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getId()));
        colTitulo.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getTitulo()));
        tabla.getSelectionModel().selectedItemProperty().addListener((obs, antes, actual) -> {
            if (actual != null) titulo.setText(actual.getTitulo());
        });
        refrescar();
    }

    @FXML
    private void refrescar() {
        recargar("Listado actualizado.");
    }

    private void recargar(String exito) {
        try {
            var filas = dao.listarTodos();
            tabla.getSelectionModel().clearSelection();
            tabla.getItems().setAll(filas);
            estado.setText(exito);
        } catch (SQLException e) {
            estado.setText(exito.equals("Listado actualizado.")
                    ? "No se pudo actualizar el listado."
                    : exito + " No se pudo actualizar el listado.");
        }
    }

    private String tituloValido() {
        String valor = titulo.getText().strip();
        if (valor.isBlank() || valor.length() > 120) {
            estado.setText("Ingresa un título de 1 a 120 caracteres.");
            return null;
        }
        return valor;
    }

    private Libro seleccionado() {
        Libro libro = tabla.getSelectionModel().getSelectedItem();
        if (libro == null) estado.setText("Selecciona un libro.");
        return libro;
    }

    @FXML
    private void guardar() {
        String valor = tituloValido();
        if (valor != null) escribir(() -> dao.insertar(new Libro(0, valor)), "Libro guardado.");
    }

    @FXML
    private void actualizar() {
        Libro libro = seleccionado();
        if (libro == null) return;
        String valor = tituloValido();
        if (valor != null) escribir(() -> dao.actualizar(new Libro(libro.getId(), valor)), "Libro actualizado.");
    }

    @FXML
    private void eliminar() {
        Libro libro = seleccionado();
        if (libro != null) escribir(() -> dao.eliminar(libro.getId()), "Libro eliminado.");
    }

    @FunctionalInterface
    private interface Escritura {
        int ejecutar() throws SQLException;
    }

    private void escribir(Escritura operacion, String exito) {
        try {
            if (operacion.ejecutar() != 1) {
                estado.setText("No se confirmó una fila afectada.");
                return;
            }
        } catch (SQLException e) {
            estado.setText("No se pudo confirmar la escritura.");
            return;
        }

        // Escritura confirmada: un fallo de lectura posterior no la deshace.
        titulo.clear();
        tabla.getSelectionModel().clearSelection();
        recargar(exito);
    }
}
```

El controlador recibe LibroDao, no contiene SQL ni credenciales. Valida antes de escribir, usa el ID de la fila seleccionada y distingue una escritura no confirmada de una escritura confirmada cuyo refresco posterior falla. El conteo debe ser uno según este contrato educativo; cero no demuestra por sí solo inexistencia. Una SQLException de escritura no permite garantizar que un commit cuya respuesta se perdió no ocurrió. Evita reintentar a ciegas.

Una lectura fallida conserva los elementos previos de la tabla. Después de una escritura exitosa se limpia el formulario y la selección incluso si el refresco falla. Se conserva la misma ObservableList mediante setAll.

Este ejemplo realiza acceso JDBC síncrono para un laboratorio local pequeño; una aplicación con latencia significativa debe mover el trabajo de I/O fuera del hilo JavaFX y coordinar estado, cancelación y actualización de controles en ese hilo.

## Composición y arranque

<!-- example:jdbc-fx-app -->
```java
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public final class CatalogoJdbcApp {
    private CatalogoJdbcApp() {}

    public static void main(String[] args) {
        Application.launch(Ventana.class, args);
    }

    public static void abrir(Stage stage, LibroDao dao) throws IOException {
        var loader = new FXMLLoader(CatalogoJdbcApp.class.getResource("/view/catalogo-jdbc.fxml"));
        loader.setControllerFactory(tipo -> {
            if (tipo != CatalogoJdbcController.class) throw new IllegalArgumentException(tipo.getName());
            return new CatalogoJdbcController(dao);
        });
        Parent root = loader.load();
        stage.setTitle("Academy — Catálogo JDBC");
        stage.setScene(new Scene(root, 640, 420));
        stage.show();
    }

    public static final class Ventana extends Application {
        @Override
        public void start(Stage stage) throws IOException {
            abrir(stage, new LibroDaoMySql());
        }
    }
}
```

FXMLLoader utiliza una fábrica de controladores para inyectar el DAO antes de initialize. La aplicación y el harness de pruebas utilizan el mismo punto de composición. El código está en examples/java/handbook/maven/jdbc; desde ese módulo, con el esquema preparado y DB_USER/DB_PASSWORD configurados:

```bash
mvn -B -ntp clean compile
mvn -B -ntp org.apache.maven.plugins:maven-dependency-plugin:3.8.1:build-classpath -Dmdep.outputFile=target/classpath.txt
java -cp "target/classes:$(cat target/classpath.txt)" CatalogoJdbcApp
```

El comando anterior es para Bash/Linux; en Windows usa el separador de classpath correspondiente. Para ejecutar el gate completo en Linux con Docker, Maven, Python, Xvfb y Xauth, desde la raíz del repositorio:

```bash
xvfb-run -a bash scripts/test-jdbc-mariadb.sh
```

## Matriz de verificación

| Caso | Resultado esperado |
| --- | --- |
| Guardar, consultar, actualizar, eliminar desde controles | TableView y SELECT independiente coinciden |
| Cambio externo y refresco | Misma ObservableList, datos actuales |
| Entrada inválida o selección ausente | Sin escritura |
| Registro eliminado por otra sesión | Conteo no confirmado, entrada conservada |
| Fallo controlado de lectura | Tabla anterior conservada, refresco recuperable |
| Escritura real seguida de fallo controlado de lectura | Registro confirmado y mensaje diferenciado |
| Cuenta real de solo lectura | MariaDB rechaza INSERT, UPDATE y DELETE |
| Reinicio de la aplicación | Nuevas JVM JavaFX observan el alta, actualización y eliminación |

El harness usa el toolkit real y Button.fire bajo Xvfb, no automatización de ratón ni evaluación visual. El fallo de refresco se inyecta en un decorador que delega las escrituras a MariaDB real; el rechazo de escritura usa una cuenta SQL de solo lectura. Se reinicia la aplicación en JVM independientes sobre el mismo servidor efímero, no se reinicia el servidor ni se prueba crash recovery. Consulta los resultados de CI del commit correspondiente antes de declarar un caso aprobado.
