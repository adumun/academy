import javafx.application.Platform;
import javafx.stage.Stage;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public final class FxJdbcProceso {
    public static void main(String[] args) throws Exception {
        var fin = new CountDownLatch(1);
        var fallo = new AtomicReference<Throwable>();
        Platform.startup(() -> {
            Platform.setImplicitExit(false);
        });
        Platform.runLater(() -> {
            Stage stage = new Stage();
            try {
                new CatalogoJdbcApp.Ventana().start(stage);
                var ui = new FxJdbcVista(stage);
                String modo = args[0];
                String titulo = args[1];
                switch (modo) {
                    case "crear" -> {
                        ui.entrada().setText(titulo);
                        ui.pulsar("btnGuardar");
                        ui.exigirEstado("Libro guardado.");
                        ui.buscar(titulo);
                    }
                    case "actualizar" -> {
                        ui.seleccionar(titulo);
                        ui.entrada().setText(args[2]);
                        ui.pulsar("btnActualizar");
                        ui.exigirEstado("Libro actualizado.");
                        ui.buscar(args[2]);
                    }
                    case "eliminar" -> {
                        ui.seleccionar(titulo);
                        ui.pulsar("btnEliminar");
                        ui.exigirEstado("Libro eliminado.");
                        if (ui.contiene(titulo)) throw new AssertionError("Registro aún visible");
                    }
                    case "ausente" -> {
                        ui.exigirEstado("Listado actualizado.");
                        if (ui.contiene(titulo)) throw new AssertionError("Registro reapareció");
                    }
                    case "solo-lectura" -> {
                        ui.exigirEstado("Listado actualizado.");
                        try (var con = database.DatabaseConnection.getConnection();
                             var ps = con.prepareStatement("SELECT CURRENT_USER()");
                             var rs = ps.executeQuery()) {
                            if (!rs.next() || !rs.getString(1).startsWith("academy_readonly@"))
                                throw new AssertionError("Cuenta SQL inesperada");
                        }
                        try {
                            new LibroDaoMySql().insertar(new Libro(0, titulo + "-denegado"));
                            throw new AssertionError("La cuenta de solo lectura permitió INSERT");
                        } catch (java.sql.SQLException e) {
                            if (e.getErrorCode() != 1142) throw e;
                        }
                        ui.seleccionar(titulo);
                        ui.entrada().setText(titulo + "-denegado");
                        ui.pulsar("btnActualizar");
                        ui.exigirEstado("No se pudo confirmar la escritura.");
                        ui.pulsar("btnEliminar");
                        ui.exigirEstado("No se pudo confirmar la escritura.");
                        ui.entrada().setText(titulo + "-nuevo");
                        ui.pulsar("btnGuardar");
                        ui.exigirEstado("No se pudo confirmar la escritura.");
                        if (!ui.entrada().getText().equals(titulo + "-nuevo"))
                            throw new AssertionError("Entrada perdida");
                        ui.buscar(titulo);
                    }
                    default -> throw new IllegalArgumentException(modo);
                }
                System.out.println("FX-JDBC-PROCESS PASS " + modo);
            } catch (Throwable e) {
                fallo.set(e);
            } finally {
                stage.close();
                fin.countDown();
            }
        });
        try {
            if (!fin.await(25, TimeUnit.SECONDS)) throw new AssertionError("Timeout JavaFX");
            if (fallo.get() != null) throw new AssertionError("Proceso JavaFX", fallo.get());
        } finally {
            Platform.exit();
        }
    }
}
