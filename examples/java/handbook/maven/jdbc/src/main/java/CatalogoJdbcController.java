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
