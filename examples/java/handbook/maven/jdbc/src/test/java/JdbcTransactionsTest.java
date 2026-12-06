import database.DatabaseConnection;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JdbcTransactionsTest {
    private final List<Integer> ids = new ArrayList<>();
    private final TransaccionesDemo demo = new TransaccionesDemo();

    private int crear(String titulo) throws SQLException {
        try (var con = DatabaseConnection.getConnection();
             var ps = con.prepareStatement("INSERT INTO libro (titulo) VALUES (?)",
                     Statement.RETURN_GENERATED_KEYS)) {
            assertTrue(con.getAutoCommit());
            ps.setString(1, titulo);
            assertEquals(1, ps.executeUpdate());
            try (var keys = ps.getGeneratedKeys()) {
                assertTrue(keys.next());
                int id = keys.getInt(1);
                ids.add(id);
                assertTrue(id > 0);
                return id;
            }
        }
    }

    private String titulo(Connection con, int id) throws SQLException {
        try (var ps = con.prepareStatement("SELECT titulo FROM libro WHERE id = ?")) {
            ps.setInt(1, id);
            try (var rs = ps.executeQuery()) {
                assertTrue(rs.next());
                String titulo = rs.getString(1);
                assertFalse(rs.next());
                return titulo;
            }
        }
    }

    private int cambiar(Connection con, int id, String titulo) throws SQLException {
        try (var ps = con.prepareStatement("UPDATE libro SET titulo = ? WHERE id = ?")) {
            ps.setString(1, titulo);
            ps.setInt(2, id);
            return ps.executeUpdate();
        }
    }

    private Connection observador() throws SQLException {
        Connection con = DatabaseConnection.getConnection();
        try {
            con.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            assertTrue(con.getAutoCommit());
            assertEquals(Connection.TRANSACTION_READ_COMMITTED, con.getTransactionIsolation());
            return con;
        } catch (SQLException | RuntimeException | AssertionError e) {
            try { con.close(); } catch (SQLException cierre) { e.addSuppressed(cierre); }
            throw e;
        }
    }

    private void verificarPar(int a, String tituloA, int b, String tituloB) throws SQLException {
        try (var otra = observador()) {
            assertEquals(tituloA, titulo(otra, a));
            assertEquals(tituloB, titulo(otra, b));
        }
    }

    @AfterEach
    void limpiar() throws SQLException {
        try (var con = DatabaseConnection.getConnection();
             var ps = con.prepareStatement("DELETE FROM libro WHERE id = ?")) {
            for (int id : ids) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }
        }
    }

    @Test
    void commitParCanonico() throws SQLException {
        int a = crear("Antes A");
        int b = crear("Antes B");
        demo.actualizarPar(a, "Primero", b, "Segundo");
        verificarPar(a, "Primero", b, "Segundo");
    }

    @Test
    void rollbackAnteRestriccionSegunda() throws SQLException {
        int a = crear("Antes A");
        int b = crear("Antes B");
        SQLException error = assertThrows(SQLException.class,
                () -> demo.actualizarPar(a, "Primero", b, null));
        assertTrue(error.getSQLState().startsWith("23"), error.getSQLState());
        verificarPar(a, "Antes A", b, "Antes B");
    }

    @Test
    void rollbackAnteConteoSegunda() throws SQLException {
        int a = crear("Antes A");
        int b = crear("Antes B");
        SQLException error = assertThrows(SQLException.class,
                () -> demo.actualizarPar(a, "Primero", -1, "Segundo"));
        assertEquals("Segunda actualización no confirmada", error.getMessage());
        verificarPar(a, "Antes A", b, "Antes B");
    }

    @Test
    void rechazoIdentidadDuplicada() throws SQLException {
        int a = crear("Antes A");
        assertThrows(IllegalArgumentException.class,
                () -> demo.actualizarPar(a, "Primero", a, "Segundo"));
        try (var otra = observador()) {
            assertEquals("Antes A", titulo(otra, a));
        }
    }

    @Test
    void visibilidadAntesYDespuesCommit() throws SQLException {
        int a = crear("Antes A");
        int b = crear("Antes B");
        try (var escritor = DatabaseConnection.getConnection(); var lector = observador()) {
            escritor.setAutoCommit(false);
            try {
                assertFalse(escritor.getAutoCommit());
                assertEquals(1, cambiar(escritor, a, "Primero"));
                assertEquals(1, cambiar(escritor, b, "Segundo"));
                assertEquals("Primero", titulo(escritor, a));
                assertEquals("Segundo", titulo(escritor, b));
                assertEquals("Antes A", titulo(lector, a));
                assertEquals("Antes B", titulo(lector, b));
                escritor.commit();
                assertFalse(escritor.getAutoCommit(), "commit no reactiva auto-commit");
                assertEquals("Primero", titulo(lector, a));
                assertEquals("Segundo", titulo(lector, b));
            } finally {
                escritor.rollback();
            }
        }
        verificarPar(a, "Primero", b, "Segundo");
    }

    @Test
    void rollbackExplicitoVisible() throws SQLException {
        int a = crear("Antes A");
        int b = crear("Antes B");
        try (var escritor = DatabaseConnection.getConnection(); var lector = observador()) {
            escritor.setAutoCommit(false);
            try {
                assertEquals(1, cambiar(escritor, a, "Primero"));
                assertEquals(1, cambiar(escritor, b, "Segundo"));
                assertEquals("Primero", titulo(escritor, a));
                assertEquals("Segundo", titulo(escritor, b));
                assertEquals("Antes A", titulo(lector, a));
                assertEquals("Antes B", titulo(lector, b));
                escritor.rollback();
                assertEquals("Antes A", titulo(escritor, a));
                assertEquals("Antes B", titulo(escritor, b));
            } finally {
                escritor.rollback();
            }
        }
        verificarPar(a, "Antes A", b, "Antes B");
    }

    @Test
    void savepointYCommitParcial() throws SQLException {
        int a = crear("Antes A");
        int b = crear("Antes B");
        try (var escritor = DatabaseConnection.getConnection(); var lector = observador()) {
            escritor.setAutoCommit(false);
            try {
                assertEquals(1, cambiar(escritor, a, "Primero"));
                Savepoint punto = escritor.setSavepoint();
                assertEquals(1, cambiar(escritor, b, "Segundo"));
                escritor.rollback(punto);
                escritor.releaseSavepoint(punto);
                assertEquals("Primero", titulo(escritor, a));
                assertEquals("Antes B", titulo(escritor, b));
                assertEquals("Antes A", titulo(lector, a));
                escritor.commit();
            } finally {
                escritor.rollback();
            }
        }
        verificarPar(a, "Primero", b, "Antes B");
    }

    @Test
    void autoCommitConfirmaSentencia() throws SQLException {
        int a = crear("Antes A");
        try (var escritor = DatabaseConnection.getConnection(); var lector = observador()) {
            assertTrue(escritor.getAutoCommit());
            assertEquals(1, cambiar(escritor, a, "Confirmado"));
            assertEquals("Confirmado", titulo(lector, a));
        }
        try (var otra = observador()) {
            assertEquals("Confirmado", titulo(otra, a));
        }
    }
}
