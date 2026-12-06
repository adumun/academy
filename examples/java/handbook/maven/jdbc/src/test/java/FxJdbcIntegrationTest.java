import database.DatabaseConnection;
import javafx.application.Platform;
import javafx.stage.Stage;
import org.junit.jupiter.api.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class FxJdbcIntegrationTest {
    private final String prefijo = "fx-" + UUID.randomUUID() + "-";
    private final LibroDao real = new LibroDaoMySql();

    @BeforeAll static void iniciar() throws Exception {
        var listo = new CountDownLatch(1);
        Platform.startup(() -> { Platform.setImplicitExit(false); listo.countDown(); });
        assertTrue(listo.await(15, TimeUnit.SECONDS));
    }

    @AfterAll static void detener() { Platform.exit(); }

    @FunctionalInterface interface Accion { void ejecutar() throws Exception; }

    private static void fx(Accion accion) throws Exception {
        var task = new FutureTask<Void>(() -> { accion.ejecutar(); return null; });
        Platform.runLater(task);
        try { task.get(25, TimeUnit.SECONDS); }
        catch (ExecutionException e) {
            if (e.getCause() instanceof Error error) throw error;
            if (e.getCause() instanceof Exception exception) throw exception;
            throw e;
        }
    }

    private List<Libro> sql() throws SQLException {
        try (var con = DatabaseConnection.getConnection();
             var ps = con.prepareStatement("SELECT id, titulo FROM libro WHERE titulo LIKE ? ORDER BY id")) {
            ps.setString(1, prefijo + "%");
            try (var rs = ps.executeQuery()) {
                var filas = new ArrayList<Libro>();
                while (rs.next()) filas.add(new Libro(rs.getInt(1), rs.getString(2)));
                return filas;
            }
        }
    }

    @AfterEach void limpiar() throws SQLException {
        try (var con = DatabaseConnection.getConnection();
             var ps = con.prepareStatement("DELETE FROM libro WHERE titulo LIKE ?")) {
            ps.setString(1, prefijo + "%");
            ps.executeUpdate();
        }
    }

    @Test void crudDesdeControles() throws Exception {
        fx(() -> {
            Stage stage = new Stage();
            try {
                new CatalogoJdbcApp.Ventana().start(stage);
                assertTrue(stage.isShowing());
                var ui = new FxJdbcVista(stage);
                assertTrue(ui.tabla().getItems().isEmpty());
                String a = prefijo + "A", b = prefijo + "B";
                ui.entrada().setText("  " + a + "  ");
                ui.pulsar("btnGuardar");
                ui.exigirEstado("Libro guardado.");
                int id = ui.buscar(a).getId();
                assertTrue(id > 0);
                assertEquals(id, sql().getFirst().getId());
                assertEquals(a, sql().getFirst().getTitulo());
                ui.seleccionar(a);
                assertEquals(a, ui.entrada().getText());
                ui.entrada().setText(b);
                ui.pulsar("btnActualizar");
                ui.exigirEstado("Libro actualizado.");
                assertFalse(ui.contiene(a));
                assertEquals(id, ui.buscar(b).getId());
                assertEquals(id, sql().getFirst().getId());
                assertEquals(b, sql().getFirst().getTitulo());
                ui.seleccionar(b);
                ui.pulsar("btnEliminar");
                ui.exigirEstado("Libro eliminado.");
                assertTrue(ui.tabla().getItems().isEmpty());
                assertTrue(sql().isEmpty());
            } finally { stage.close(); }
        });
    }

    @Test void refrescoExternoConservaLista() throws Exception {
        fx(() -> {
            Stage stage = new Stage();
            try {
                CatalogoJdbcApp.abrir(stage, real);
                var ui = new FxJdbcVista(stage);
                var lista = ui.tabla().getItems();
                String a = prefijo + "externo";
                assertEquals(1, real.insertar(new Libro(0, a)));
                ui.pulsar("btnRefrescar");
                assertSame(lista, ui.tabla().getItems());
                int id = ui.buscar(a).getId();
                assertEquals(1, real.actualizar(new Libro(id, prefijo + "modificado")));
                ui.pulsar("btnRefrescar");
                assertFalse(ui.contiene(a));
                assertEquals(id, ui.buscar(prefijo + "modificado").getId());
                assertEquals(1, real.eliminar(id));
                ui.pulsar("btnRefrescar");
                assertTrue(lista.isEmpty());
            } finally { stage.close(); }
        });
    }

    @Test void validacionNoEscribe() throws Exception {
        fx(() -> {
            Stage stage = new Stage();
            try {
                CatalogoJdbcApp.abrir(stage, real);
                var ui = new FxJdbcVista(stage);
                for (String entrada : List.of("  ", prefijo + "x".repeat(121))) {
                    ui.entrada().setText(entrada);
                    ui.pulsar("btnGuardar");
                    ui.exigirEstado("Ingresa un título de 1 a 120 caracteres.");
                    assertEquals(entrada, ui.entrada().getText());
                }
                ui.pulsar("btnActualizar");
                ui.exigirEstado("Selecciona un libro.");
                ui.pulsar("btnEliminar");
                ui.exigirEstado("Selecciona un libro.");
                assertTrue(sql().isEmpty());
                assertTrue(real.listarTodos().isEmpty());
            } finally { stage.close(); }
        });
    }

    @Test void registroEliminadoExternamente() throws Exception {
        String a = prefijo + "obsoleto";
        real.insertar(new Libro(0, a));
        fx(() -> {
            Stage stage = new Stage();
            try {
                CatalogoJdbcApp.abrir(stage, real);
                var ui = new FxJdbcVista(stage);
                ui.seleccionar(a);
                int id = ui.buscar(a).getId();
                assertEquals(1, real.eliminar(id));
                ui.entrada().setText(prefijo + "cambio");
                ui.pulsar("btnActualizar");
                ui.exigirEstado("No se confirmó una fila afectada.");
                assertEquals(prefijo + "cambio", ui.entrada().getText());
                ui.pulsar("btnEliminar");
                ui.exigirEstado("No se confirmó una fila afectada.");
                assertTrue(sql().isEmpty());
                ui.pulsar("btnRefrescar");
                assertFalse(ui.contiene(a));
                assertNull(ui.tabla().getSelectionModel().getSelectedItem());
            } finally { stage.close(); }
        });
    }

    private final class LecturaControlada implements LibroDao {
        boolean falla;
        public List<Libro> listarTodos() throws SQLException {
            if (falla) throw new SQLException("Fallo controlado de lectura");
            return real.listarTodos();
        }
        public int insertar(Libro libro) throws SQLException { return real.insertar(libro); }
        public int actualizar(Libro libro) throws SQLException { return real.actualizar(libro); }
        public int eliminar(int id) throws SQLException { return real.eliminar(id); }
    }

    @Test void falloLecturaNoBorraTabla() throws Exception {
        String a = prefijo + "conservar";
        real.insertar(new Libro(0, a));
        fx(() -> {
            Stage stage = new Stage();
            try {
                var dao = new LecturaControlada();
                CatalogoJdbcApp.abrir(stage, dao);
                var ui = new FxJdbcVista(stage);
                var fila = ui.buscar(a);
                dao.falla = true;
                real.actualizar(new Libro(fila.getId(), prefijo + "nuevo"));
                ui.pulsar("btnRefrescar");
                ui.exigirEstado("No se pudo actualizar el listado.");
                assertSame(fila, ui.buscar(a));
                dao.falla = false;
                ui.pulsar("btnRefrescar");
                ui.exigirEstado("Listado actualizado.");
                assertEquals(fila.getId(), ui.buscar(prefijo + "nuevo").getId());
            } finally { stage.close(); }
        });
    }

    @Test void escrituraConfirmadaRefrescoFalla() throws Exception {
        fx(() -> {
            Stage stage = new Stage();
            try {
                var dao = new LecturaControlada();
                CatalogoJdbcApp.abrir(stage, dao);
                var ui = new FxJdbcVista(stage);
                String a = prefijo + "guardado";
                dao.falla = true;
                ui.entrada().setText(a);
                ui.pulsar("btnGuardar");
                ui.exigirEstado("Libro guardado. No se pudo actualizar el listado.");
                assertEquals("", ui.entrada().getText());
                assertFalse(ui.contiene(a));
                assertEquals(1, sql().size());
                assertEquals(a, sql().getFirst().getTitulo());
                dao.falla = false;
                ui.pulsar("btnRefrescar");
                assertEquals(sql().getFirst().getId(), ui.buscar(a).getId());
                assertEquals(1, sql().size());
            } finally { stage.close(); }
        });
    }

    private void proceso(boolean soloLectura, String... args) throws Exception {
        var cmd = new ArrayList<String>();
        cmd.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        cmd.add("-Dprism.order=sw");
        cmd.add("-cp");
        cmd.add(System.getProperty("surefire.test.class.path", System.getProperty("java.class.path")));
        cmd.add("FxJdbcProceso");
        cmd.addAll(List.of(args));
        var log = Files.createTempFile("academy-fx-jdbc-", ".log");
        Process p = null;
        try {
            var builder = new ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(log.toFile());
            if (soloLectura) {
                String password = System.getenv("DB_READONLY_PASSWORD");
                assertNotNull(password);
                assertFalse(password.isBlank());
                builder.environment().put("DB_USER", "academy_readonly");
                builder.environment().put("DB_PASSWORD", password);
            }
            p = builder.start();
            assertTrue(p.waitFor(40, TimeUnit.SECONDS), "La JVM JavaFX no terminó");
            String salida = Files.readString(log, StandardCharsets.UTF_8);
            assertEquals(0, p.exitValue(), salida);
            assertTrue(salida.lines().anyMatch(l -> l.equals("FX-JDBC-PROCESS PASS " + args[0])), salida);
        } finally {
            if (p != null && p.isAlive()) {
                p.destroyForcibly();
                p.waitFor(5, TimeUnit.SECONDS);
            }
            Files.deleteIfExists(log);
        }
    }

    @Test void errorSqlRealCuentaSoloLectura() throws Exception {
        String a = prefijo + "protegido";
        assertEquals(1, real.insertar(new Libro(0, a)));
        int id = sql().getFirst().getId();
        proceso(true, "solo-lectura", a);
        assertEquals(1, sql().size());
        assertEquals(id, sql().getFirst().getId());
        assertEquals(a, sql().getFirst().getTitulo());
    }

    @Test void reinicioAplicacionEntreJvm() throws Exception {
        String a = prefijo + "persistente", b = prefijo + "actualizado";
        proceso(false, "crear", a);
        assertEquals(1, sql().size());
        int id = sql().getFirst().getId();
        assertEquals(a, sql().getFirst().getTitulo());
        proceso(false, "actualizar", a, b);
        assertEquals(id, sql().getFirst().getId());
        assertEquals(b, sql().getFirst().getTitulo());
        proceso(false, "eliminar", b);
        assertTrue(sql().isEmpty());
        proceso(false, "ausente", b);
    }
}
