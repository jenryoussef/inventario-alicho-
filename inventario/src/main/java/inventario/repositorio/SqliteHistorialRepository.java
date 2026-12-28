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
            SELECT v.id, v.fecha, v.metodo, v.estado, COALESCE(cl.nombre, ''),
              v.total - COALESCE((SELECT SUM(dv.monto) FROM devoluciones dv WHERE dv.venta_id = v.id), 0),
              COALESCE((SELECT SUM((d.precio - d.costo) * d.cantidad) FROM detalle_ventas d WHERE d.venta_id = v.id), 0)
              - COALESCE((SELECT SUM((dd.precio - dd.costo) * dd.cantidad)
                          FROM detalle_devoluciones dd JOIN devoluciones dv ON dv.id = dd.devolucion_id
                          WHERE dv.venta_id = v.id), 0)
            FROM ventas v LEFT JOIN clientes cl ON cl.id = v.cliente_id
            WHERE date(v.fecha) BETWEEN ? AND ? ORDER BY v.id DESC""";
        try (Connection c = bd.conectar(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, desde.toString());
            p.setString(2, hasta.toString());
            try (ResultSet r = p.executeQuery()) {
                List<VentaResumen> lista = new ArrayList<>();
                while (r.next())
                    lista.add(new VentaResumen(r.getLong(1), r.getString(2), r.getString(3),
                            r.getString(4), r.getString(5), r.getLong(6), r.getLong(7)));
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
    public long abonosPeriodo(LocalDate desde, LocalDate hasta) {
        String sql = "SELECT COALESCE(SUM(monto), 0) FROM abonos "
                + "WHERE estado = 'COMPLETADO' AND date(fecha) BETWEEN ? AND ?";
        return sumaPeriodo(sql, desde, hasta, "No se pudieron sumar los abonos");
    }

    @Override
    public long incobrablesPeriodo(LocalDate desde, LocalDate hasta) {
        String sql = "SELECT COALESCE(SUM(monto), 0) FROM ajustes_cuenta "
                + "WHERE tipo = 'INCOBRABLE' AND estado = 'COMPLETADO' AND date(fecha) BETWEEN ? AND ?";
        return sumaPeriodo(sql, desde, hasta, "No se pudieron sumar las deudas incobrables");
    }

    private long sumaPeriodo(String sql, LocalDate desde, LocalDate hasta, String error) {
        try (Connection c = bd.conectar(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, desde.toString());
            p.setString(2, hasta.toString());
            try (ResultSet r = p.executeQuery()) {
                r.next();
                return r.getLong(1);
            }
        } catch (SQLException e) {
            throw new IllegalStateException(error, e);
        }
    }

    @Override
    public void anular(long folio, String motivo) {
        try (Connection c = bd.conectar()) {
            c.setAutoCommit(false);
            try {
                String metodo, estado;
                long total;
                Object cliObj;
                try (PreparedStatement p = c.prepareStatement(
                        "SELECT metodo, estado, total, cliente_id FROM ventas WHERE id = ?")) {
                    p.setLong(1, folio);
                    try (ResultSet r = p.executeQuery()) {
                        if (!r.next()) throw new IllegalStateException("No se encontró esa venta");
                        metodo = r.getString(1);
                        estado = r.getString(2);
                        total = r.getLong(3);
                        cliObj = r.getObject(4);
                    }
                }
                if (!"COMPLETADA".equals(estado))
                    throw new IllegalStateException("Esa venta ya está anulada");

                long devueltoMonto;
                try (PreparedStatement p = c.prepareStatement(
                        "SELECT COALESCE(SUM(monto), 0) FROM devoluciones WHERE venta_id = ?")) {
                    p.setLong(1, folio);
                    try (ResultSet r = p.executeQuery()) {
                        r.next();
                        devueltoMonto = r.getLong(1);
                    }
                }
                long montoRestante = total - devueltoMonto;

                if ("Fiado".equals(metodo) && cliObj != null) {
                    if (montoRestante <= 0)
                        throw new IllegalStateException("Esa venta ya fue devuelta por completo");
                    long clienteId = ((Number) cliObj).longValue();
                    long saldoActual = SqliteClienteRepository.saldo(c, clienteId);
                    if (saldoActual < montoRestante)
                        throw new IllegalStateException(
                                "No se puede anular: el saldo actual del cliente (" + Sql.dinero(saldoActual)
                                        + ") es menor al monto restante de la venta ("
                                        + Sql.dinero(montoRestante) + ")");
                }

                // Calcular unidades restantes no devueltas por línea
                record Restante(long productoId, int cantidad) {}
                List<Restante> restantes = new ArrayList<>();
                try (PreparedStatement p = c.prepareStatement("""
                    SELECT d.producto_id,
                           d.cantidad - COALESCE((SELECT SUM(dd.cantidad) FROM detalle_devoluciones dd
                                                  WHERE dd.detalle_venta_id = d.id), 0)
                    FROM detalle_ventas d WHERE d.venta_id = ? ORDER BY d.id""")) {
                    p.setLong(1, folio);
                    try (ResultSet r = p.executeQuery()) {
                        while (r.next()) {
                            int cant = r.getInt(2);
                            if (cant > 0) restantes.add(new Restante(r.getLong(1), cant));
                        }
                    }
                }

                Sql.ejecutar(c, "UPDATE ventas SET estado = 'ANULADA' WHERE id = ? AND estado = 'COMPLETADA'",
                        folio);
                for (Restante rest : restantes) {
                    Sql.ejecutar(c, "UPDATE productos SET cantidad = cantidad + ? WHERE id = ?",
                            rest.cantidad, rest.productoId);
                    Sql.ejecutar(c, "INSERT INTO movimientos(producto_id, fecha, tipo, cantidad, motivo) "
                            + "VALUES (?, datetime('now','localtime'), 'ANULACION', ?, ?)",
                            rest.productoId, rest.cantidad, "Folio " + folio + ": " + motivo);
                }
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
