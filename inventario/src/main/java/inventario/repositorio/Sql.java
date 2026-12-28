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

    static long ultimoId(Connection c) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT last_insert_rowid()")) {
            r.next();
            return r.getLong(1);
        }
    }

    static String dinero(long c) {
        return String.format("%s%d,%02d", c < 0 ? "-" : "", Math.abs(c) / 100, Math.abs(c) % 100);
    }
}
