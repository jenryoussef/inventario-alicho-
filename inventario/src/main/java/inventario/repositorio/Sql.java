package inventario.repositorio;

import java.sql.*;

/** Utilidad compartida por los repositorios. */
final class Sql {
    static int ejecutar(Connection c, String sql, Object... valores) throws SQLException {
        try (PreparedStatement p = c.prepareStatement(sql)) {
            for (int i = 0; i < valores.length; i++) p.setObject(i + 1, valores[i]);
            return p.executeUpdate();
        }
    }
}
