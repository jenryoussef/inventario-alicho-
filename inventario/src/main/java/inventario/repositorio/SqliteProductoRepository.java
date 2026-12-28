package inventario.repositorio;

import inventario.modelo.Producto;
import java.sql.*;
import java.util.*;

public class SqliteProductoRepository implements ProductoRepository {
    private final BaseDatos bd;

    public SqliteProductoRepository(BaseDatos bd) { this.bd = bd; }

    @Override
    public List<Producto> listar() { return consultar(true); }

    @Override
    public List<Producto> listarInactivos() { return consultar(false); }

    private List<Producto> consultar(boolean activos) {
        String sql = """
            SELECT p.id, p.nombre, c.nombre, p.costo, p.precio, p.cantidad, p.minimo, COALESCE(p.codigo, '')
            FROM productos p JOIN categorias c ON c.id = p.categoria_id
            WHERE p.activo = %d ORDER BY p.nombre""".formatted(activos ? 1 : 0);
        try (Connection c = bd.conectar(); Statement s = c.createStatement(); ResultSet r = s.executeQuery(sql)) {
            List<Producto> lista = new ArrayList<>();
            while (r.next())
                lista.add(new Producto(r.getLong(1), r.getString(2), r.getString(3),
                        r.getLong(4), r.getLong(5), r.getInt(6), r.getInt(7), r.getString(8)));
            return lista;
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudieron leer los productos", e);
        }
    }

    @Override
    public List<String> categorias() {
        try (Connection c = bd.conectar(); Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT nombre FROM categorias ORDER BY id")) {
            List<String> lista = new ArrayList<>();
            while (r.next()) lista.add(r.getString(1));
            return lista;
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudieron leer las categorías", e);
        }
    }

    @Override
    public void deshacerAlta(long id) {
        try (Connection c = bd.conectar()) {
            c.setAutoCommit(false); // si algo falla, al cerrar no se guarda
            try (PreparedStatement p = c.prepareStatement("SELECT 1 FROM detalle_ventas WHERE producto_id = ?")) {
                p.setLong(1, id);
                try (ResultSet r = p.executeQuery()) {
                    if (r.next()) throw new IllegalStateException("Ya tiene ventas: use Desactivar");
                }
            }
            ejecutar(c, "INSERT INTO movimientos(producto_id, fecha, tipo, cantidad, motivo) "
                    + "SELECT id, datetime('now','localtime'), 'AJUSTE', -cantidad, 'Alta deshecha' "
                    + "FROM productos WHERE id = ? AND cantidad > 0", id);
            ejecutar(c, "UPDATE productos SET cantidad = 0, activo = 0 WHERE id = ?", id);
            c.commit();
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo deshacer", e);
        }
    }

    @Override
    public long guardar(Producto p) {
        try (Connection c = bd.conectar()) {
            c.setAutoCommit(false); // si algo falla, al cerrar no se guarda
            ejecutar(c, "INSERT OR IGNORE INTO categorias(nombre) VALUES (?)", p.categoria());
            String categoria = "(SELECT id FROM categorias WHERE nombre = ?)";
            if (p.id() != 0) {
                ejecutar(c, "UPDATE productos SET nombre=?, categoria_id=" + categoria
                        + ", costo=?, precio=?, minimo=?, codigo=NULLIF(?, '') WHERE id=?",
                        p.nombre(), p.categoria(), p.costo(), p.precio(), p.minimo(), p.codigo(), p.id());
                c.commit();
                return p.id();
            }
            ejecutar(c, "INSERT INTO productos(nombre, categoria_id, costo, precio, cantidad, minimo, codigo) VALUES (?,"
                    + categoria + ",?,?,?,?,NULLIF(?, ''))",
                    p.nombre(), p.categoria(), p.costo(), p.precio(), p.cantidad(), p.minimo(), p.codigo());
            try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT last_insert_rowid()")) {
                r.next();
                long id = r.getLong(1);
                if (p.cantidad() > 0)
                    ejecutar(c, "INSERT INTO movimientos(producto_id, fecha, tipo, cantidad, motivo) "
                        + "VALUES (?, datetime('now','localtime'), 'ENTRADA', ?, 'Stock inicial')", id, p.cantidad());
                c.commit();
                return id;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo guardar el producto", e);
        }
    }

    @Override
    public void desactivar(long id) { cambiarEstado(id, 0); }

    @Override
    public void reactivar(long id) { cambiarEstado(id, 1); }

    private void cambiarEstado(long id, int activo) {
        try (Connection c = bd.conectar()) {
            ejecutar(c, "UPDATE productos SET activo = ? WHERE id = ?", activo, id);
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo cambiar el estado del producto", e);
        }
    }

    private void ejecutar(Connection c, String sql, Object... valores) throws SQLException {
        try (PreparedStatement p = c.prepareStatement(sql)) {
            for (int i = 0; i < valores.length; i++) p.setObject(i + 1, valores[i]);
            p.executeUpdate();
        }
    }
}