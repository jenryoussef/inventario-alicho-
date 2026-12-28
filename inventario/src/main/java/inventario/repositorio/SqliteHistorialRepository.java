package inventario.repositorio;

import inventario.modelo.DetalleVenta;
import inventario.modelo.VentaResumen;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;

public class SqliteHistorialRepository implements HistorialRepository {
    private final BaseDatos bd;

    public SqliteHistorialRepository(BaseDatos bd) { this.bd = bd; }

    @Override
    public List<VentaResumen> ventas(LocalDate desde, LocalDate hasta) {
        String sql = """
            SELECT v.id, v.fecha, v.metodo, v.estado, v.total, SUM((d.precio - d.costo) * d.cantidad)
            FROM ventas v JOIN detalle_ventas d ON d.venta_id = v.id
            WHERE date(v.fecha) BETWEEN ? AND ? GROUP BY v.id ORDER BY v.id DESC""";
        try (Connection c = bd.conectar(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, desde.toString());
            p.setString(2, hasta.toString());
            try (ResultSet r = p.executeQuery()) {
                List<VentaResumen> lista = new ArrayList<>();
                while (r.next())
                    lista.add(new VentaResumen(r.getLong(1), r.getString(2), r.getString(3),
                            r.getString(4), r.getLong(5), r.getLong(6)));
                return lista;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo leer el historial", e);
        }
    }

    @Override
    public List<DetalleVenta> detalle(long folio) {
        String sql = """
            SELECT p.nombre, d.cantidad, d.precio, d.costo
            FROM detalle_ventas d JOIN productos p ON p.id = d.producto_id
            WHERE d.venta_id = ? ORDER BY d.id""";
        try (Connection c = bd.conectar(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setLong(1, folio);
            try (ResultSet r = p.executeQuery()) {
                List<DetalleVenta> lista = new ArrayList<>();
                while (r.next())
                    lista.add(new DetalleVenta(r.getString(1), r.getInt(2), r.getLong(3), r.getLong(4)));
                return lista;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo leer el detalle de la venta", e);
        }
    }

    @Override
    public void anular(long folio, String motivo) {
        try (Connection c = bd.conectar()) {
            c.setAutoCommit(false);
            try {
                if (Sql.ejecutar(c, "UPDATE ventas SET estado = 'ANULADA' WHERE id = ? AND estado = 'COMPLETADA'",
                        folio) == 0)
                    throw new IllegalStateException("Esa venta ya está anulada");
                Sql.ejecutar(c, "UPDATE productos SET cantidad = cantidad + (SELECT SUM(cantidad) FROM detalle_ventas "
                        + "WHERE venta_id = ? AND producto_id = productos.id) "
                        + "WHERE id IN (SELECT producto_id FROM detalle_ventas WHERE venta_id = ?)", folio, folio);
                Sql.ejecutar(c, "INSERT INTO movimientos(producto_id, fecha, tipo, cantidad, motivo) "
                        + "SELECT producto_id, datetime('now','localtime'), 'ANULACION', cantidad, ? "
                        + "FROM detalle_ventas WHERE venta_id = ?", "Folio " + folio + ": " + motivo, folio);
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo anular la venta", e);
        }
    }
}