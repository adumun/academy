import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

final class FxJdbcVista {
    private final Stage stage;
    FxJdbcVista(Stage stage) { this.stage = stage; }
    @SuppressWarnings("unchecked")
    TableView<Libro> tabla() { return (TableView<Libro>) stage.getScene().lookup("#tabla"); }
    TextField entrada() { return (TextField) stage.getScene().lookup("#titulo"); }
    String estado() { return ((Label) stage.getScene().lookup("#estado")).getText(); }
    void pulsar(String id) { ((Button) stage.getScene().lookup("#" + id)).fire(); }
    boolean contiene(String titulo) {
        return tabla().getItems().stream().anyMatch(l -> l.getTitulo().equals(titulo));
    }
    Libro buscar(String titulo) {
        return tabla().getItems().stream().filter(l -> l.getTitulo().equals(titulo))
                .findFirst().orElseThrow(() -> new AssertionError("No está en TableView: " + titulo));
    }
    void seleccionar(String titulo) { tabla().getSelectionModel().select(buscar(titulo)); }
    void exigirEstado(String esperado) {
        if (!esperado.equals(estado())) throw new AssertionError("Estado: " + estado() + "; esperado: " + esperado);
    }
}
