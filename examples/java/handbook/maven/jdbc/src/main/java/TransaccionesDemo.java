import database.DatabaseConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class TransaccionesDemo {

    // snippet:pair:start
    public void actualizarPar(int idA, String tituloA,
            int idB, String tituloB) throws SQLException {

        if (idA == idB) {
            throw new IllegalArgumentException("Se requieren dos libros distintos");
        }

        String sql = "UPDATE libro SET titulo = ? WHERE id = ?";

        try (Connection con = DatabaseConnection.getConnection()) {
            con.setAutoCommit(false);

            try {
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setString(1, tituloA);
                    ps.setInt(2, idA);
                    if (ps.executeUpdate() != 1) {
                        throw new SQLException("Primera actualización no confirmada");
                    }

                    ps.setString(1, tituloB);
                    ps.setInt(2, idB);
                    if (ps.executeUpdate() != 1) {
                        throw new SQLException("Segunda actualización no confirmada");
                    }
                }

                con.commit();
            } catch (SQLException | RuntimeException e) {
                try {
                    con.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                throw e;
            }
        }
    }
    // snippet:pair:end
}
