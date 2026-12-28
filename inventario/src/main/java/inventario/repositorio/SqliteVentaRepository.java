package inventario.repositorio;

import inventario.modelo.LineaVenta;
import java.sql.*;
import java.util.List;

public class SqliteVentaRepository implements VentaRepository {
    private final BaseDatos bd;

    public SqliteVentaRepository(BaseDatos bd) { this.bd = bd; }

    @Override
    public long registrar(List<LineaVenta> lineas, String metodo) {
        try (Connection c = bd.conectar()) {
            c.setAutoCommit(false); // transacción: todo o nada
            try {
                long total = lineas.stream().mapToLong(LineaVenta::subtotal).sum();
                long corte = cajaAbierta(c);
                ejecutar(c, "INSERT INTO ventas(fecha, total, metodo, corte_id) "
                        + "VALUES (datetime('now','localtime'), ?, ?, ?)", total, metodo, corte);
                long folio = ultimoId(c);
                for (LineaVenta l : lineas) {
                    long id = l.producto().id();
                    int cambiados = ejecutar(c, "UPDATE productos SET cantidad = cantidad - ? "
                            + "WHERE id = ? AND activo = 1 AND precio = ? AND cantidad >= ?",
                            l.cantidad(), id, l.producto().precio(), l.cantidad());
                    if (cambiados == 0)
                        throw new IllegalStateException(l.producto().nombre()
                                + ": cambió el precio o las existencias. Quítelo y agréguelo de nuevo");
                    ejecutar(c, "INSERT INTO detalle_ventas(venta_id, producto_id, cantidad, precio, costo) "
                            + "SELECT ?, id, ?, precio, costo FROM productos WHERE id = ?",
                            folio, l.cantidad(), id);
                    ejecutar(c, "INSERT INTO movimientos(producto_id, fecha, tipo, cantidad, motivo) "
                            + "VALUES (?, datetime('now','localtime'), 'VENTA', ?, ?)",
                            id, -l.cantidad(), "Folio " + folio);
                }
                c.commit();
                return folio;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo registrar la venta", e);
        }
    }

    private long cajaAbierta(Connection c) throws SQLException {
        try (Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT id FROM cortes_caja WHERE cierre IS NULL")) {
            if (!r.next()) throw new IllegalStateException("Primero abra la caja");
            return r.getLong(1);
        }
    }

    private long ultimoId(Connection c) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT last_insert_rowid()")) {
            r.next();
            return r.getLong(1);
        }
    }

    private int ejecutar(Connection c, String sql, Object... valores) throws SQLException {
        try (PreparedStatement p = c.prepareStatement(sql)) {
            for (int i = 0; i < valores.length; i++) p.setObject(i + 1, valores[i]);
            return p.executeUpdate();
        }
    }
}