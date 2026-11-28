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
