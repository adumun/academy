import database.DatabaseConnection;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PersistenciaFundamentosTest {
    private final ByteArrayOutputStream salida = new ByteArrayOutputStream();
    private final ByteArrayOutputStream errores = new ByteArrayOutputStream();
    private final PrintStream out = new PrintStream(salida, true, StandardCharsets.UTF_8);
    private final PrintStream err = new PrintStream(errores, true, StandardCharsets.UTF_8);

    private String texto(ByteArrayOutputStream buffer) {
        return buffer.toString(StandardCharsets.UTF_8).replace("\r\n", "\n").stripTrailing();
    }

    @Test void modeloYColeccion() {
        var libros = PersistenciaFundamentosDemo.coleccion(out);
        assertEquals(List.of(1, 2), libros.stream().map(Libro::getId).toList());
        assertEquals(List.of("Java", "SQL"), libros.stream().map(Libro::getTitulo).toList());
        assertEquals("Java\nSQL", texto(salida));
        assertEquals("", texto(errores));
        var otro = new Libro(1, "Java");
        assertNotSame(libros.getFirst(), otro);
        assertEquals(libros.getFirst().getId(), otro.getId());
        libros.clear();
        assertEquals("Java", otro.getTitulo());
    }

    @Test void consultaVaciaYDosFilasReales() throws SQLException {
        String prefijo = "fund-" + UUID.randomUUID() + "-";
        LibroDao dao = PersistenciaFundamentosDemo.crearDao();
        try {
            assertTrue(dao.listarTodos().isEmpty());
            PersistenciaFundamentosDemo.mostrarCantidad(dao, out, err);
            assertEquals("0", texto(salida));
            assertEquals("", texto(errores));
            salida.reset();
            assertEquals(1, dao.insertar(new Libro(0, prefijo + "A")));
            assertEquals(1, dao.insertar(new Libro(0, prefijo + "B")));
            LibroDao otraSesion = PersistenciaFundamentosDemo.crearDao();
            PersistenciaFundamentosDemo.mostrarCantidad(otraSesion, out, err);
            assertEquals("2", texto(salida));
            assertEquals("", texto(errores));
            var filas = otraSesion.listarTodos();
            try (var con = DatabaseConnection.getConnection();
                 var ps = con.prepareStatement("SELECT id, titulo FROM libro WHERE titulo LIKE ? ORDER BY id")) {
                ps.setString(1, prefijo + "%");
                try (var rs = ps.executeQuery()) {
                    for (Libro libro : filas) {
                        assertTrue(rs.next());
                        assertEquals(rs.getInt(1), libro.getId());
                        assertEquals(rs.getString(2), libro.getTitulo());
                    }
                    assertFalse(rs.next());
                }
            }
            assertEquals(List.of(prefijo + "A", prefijo + "B"), filas.stream().map(Libro::getTitulo).toList());
        } finally {
            try (var con = DatabaseConnection.getConnection();
                 var ps = con.prepareStatement("DELETE FROM libro WHERE titulo LIKE ?")) {
                ps.setString(1, prefijo + "%");
                ps.executeUpdate();
            }
        }
    }

    @Test void falloDeLecturaNoEsListaVacia() {
        LibroDao fallo = new LibroDaoMySql() {
            @Override public List<Libro> listarTodos() throws SQLException {
                throw new SQLException("Fallo de lectura inyectado");
            }
        };
        PersistenciaFundamentosDemo.mostrarCantidad(fallo, out, err);
        assertEquals("", texto(salida));
        assertEquals("No se pudieron consultar los libros", texto(errores));
    }
}
