package inventario.repositorio;

import inventario.modelo.Administrador;
import java.sql.*;
import java.util.Optional;

public class SqliteAdminRepository implements AdminRepository {
    private final BaseDatos bd;

    public SqliteAdminRepository(BaseDatos bd) { this.bd = bd; }

    @Override
    public Optional<Administrador> buscar() {
        String sql = "SELECT usuario, hash_clave, hash_recuperacion FROM administrador WHERE id = 1";
        try (Connection c = bd.conectar(); Statement s = c.createStatement(); ResultSet r = s.executeQuery(sql)) {
            return r.next()
                    ? Optional.of(new Administrador(r.getString(1), r.getString(2), r.getString(3)))
                    : Optional.empty();
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo leer la base de datos", e);
        }
    }

    @Override
    public void guardar(Administrador a) {
        String sql = "INSERT OR REPLACE INTO administrador VALUES (1, ?, ?, ?)";
        try (Connection c = bd.conectar(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, a.usuario());
            p.setString(2, a.hashClave());
            p.setString(3, a.hashRecuperacion());
            p.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo guardar en la base de datos", e);
        }
    }
}
