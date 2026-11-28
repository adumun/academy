import java.io.PrintStream;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class PersistenciaFundamentosDemo {
    private PersistenciaFundamentosDemo() {}

    public static List<Libro> coleccion(PrintStream salida) {
        // snippet:collection:start
        List<Libro> libros = new ArrayList<>();
        libros.add(new Libro(1, "Java"));
        libros.add(new Libro(2, "SQL"));

        for (Libro libro : libros) {
            salida.println(libro.getTitulo());
        }
        // snippet:collection:end
        return libros;
    }

    public static LibroDao crearDao() {
        // snippet:composition:start
        LibroDao dao = new LibroDaoMySql();
        // snippet:composition:end
        return dao;
    }

    public static void mostrarCantidad(LibroDao dao, PrintStream salida, PrintStream errores) {
        // snippet:consumer:start
        try {
            List<Libro> libros = dao.listarTodos();
            salida.println(libros.size());
        } catch (SQLException e) {
            errores.println("No se pudieron consultar los libros");
        }
        // snippet:consumer:end
    }
}
