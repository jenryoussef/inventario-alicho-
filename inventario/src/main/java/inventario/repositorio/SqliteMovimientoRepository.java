package inventario.repositorio;

import inventario.modelo.Movimiento;
import inventario.modelo.TipoMovimiento;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;

public class SqliteMovimientoRepository implements MovimientoRepository {
    private final BaseDatos bd;

    public SqliteMovimientoRepository(BaseDatos bd) { this.bd = bd; }

    @Override
    public List<Movimiento> listar(LocalDate desde, LocalDate hasta) {
        String sql = """
            SELECT m.fecha, p.nombre, c.nombre, COALESCE(p.codigo, ''), m.tipo, m.cantidad, m.motivo
            FROM movimientos m JOIN productos p ON p.id = m.producto_id
            JOIN categorias c ON c.id = p.categoria_id
            WHERE date(m.fecha) BETWEEN ? AND ? ORDER BY m.id DESC""";
        try (Connection c = bd.conectar(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, desde.toString());
            p.setString(2, hasta.toString());
            try (ResultSet r = p.executeQuery()) {
                List<Movimiento> lista = new ArrayList<>();
                while (r.next())
                    lista.add(new Movimiento(r.getString(1), r.getString(2), r.getString(3),
                            r.getString(4), r.getString(5), r.getInt(6), r.getString(7)));
                return lista;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudieron leer los movimientos", e);
        }
    }

    @Override
    public void registrar(long productoId, TipoMovimiento tipo, int cantidad, String motivo) {
        try (Connection c = bd.conectar()) {
            c.setAutoCommit(false);
            try {
                int cambio = switch (tipo) {
                    case ENTRADA -> cantidad;
                    case MERMA -> -cantidad;
                    case AJUSTE -> cantidad - existencia(c, productoId);
                };
                if (cambio == 0)
                    throw new IllegalStateException("El conteo coincide con el sistema: no hay nada que ajustar");
                if (Sql.ejecutar(c, "UPDATE productos SET cantidad = cantidad + ? "
                        + "WHERE id = ? AND activo = 1 AND cantidad + ? >= 0", cambio, productoId, cambio) == 0)
                    throw new IllegalStateException("No hay tantas unidades");
                Sql.ejecutar(c, "INSERT INTO movimientos(producto_id, fecha, tipo, cantidad, motivo) "
                        + "VALUES (?, datetime('now','localtime'), ?, ?, ?)",
                        productoId, tipo.name(), cambio, motivo);
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo registrar el movimiento", e);
        }
    }

    private int existencia(Connection c, long id) throws SQLException {
        try (PreparedStatement p = c.prepareStatement("SELECT cantidad FROM productos WHERE id = ?")) {
            p.setLong(1, id);
            try (ResultSet r = p.executeQuery()) {
                r.next();
                return r.getInt(1);
            }
        }
    }
}