package inventario.repositorio;

import inventario.modelo.LineaVenta;
import java.sql.*;
import java.util.List;

public class SqliteVentaRepository implements VentaRepository {
    private final BaseDatos bd;

    public SqliteVentaRepository(BaseDatos bd) { this.bd = bd; }

    @Override
    public long registrar(List<LineaVenta> lineas, String metodo, Long clienteId) {
        try (Connection c = bd.conectar()) {
            c.setAutoCommit(false); // transacción: todo o nada
            try {
                long total = lineas.stream().mapToLong(LineaVenta::subtotal).sum();
                long corte = cajaAbierta(c);
                Long cliFinal = null;
                if ("Fiado".equals(metodo)) {
                    if (clienteId == null)
                        throw new IllegalArgumentException("Seleccione un cliente para registrar el fiado");
                    validarCredito(c, clienteId, total);
                    cliFinal = clienteId;
                }
                Sql.ejecutar(c, "INSERT INTO ventas(fecha, total, metodo, corte_id, cliente_id) "
                        + "VALUES (datetime('now','localtime'), ?, ?, ?, ?)", total, metodo, corte, cliFinal);
                long folio = Sql.ultimoId(c);
                for (LineaVenta l : lineas) {
                    long id = l.producto().id();
                    int cambiados = Sql.ejecutar(c, "UPDATE productos SET cantidad = cantidad - ? "
                            + "WHERE id = ? AND activo = 1 AND precio = ? AND cantidad >= ?",
                            l.cantidad(), id, l.producto().precio(), l.cantidad());
                    if (cambiados == 0)
                        throw new IllegalStateException(l.producto().nombre()
                                + ": cambió el precio o las existencias. Quítelo y agréguelo de nuevo");
                    Sql.ejecutar(c, "INSERT INTO detalle_ventas(venta_id, producto_id, cantidad, precio, costo) "
                            + "SELECT ?, id, ?, precio, costo FROM productos WHERE id = ?",
                            folio, l.cantidad(), id);
                    Sql.ejecutar(c, "INSERT INTO movimientos(producto_id, fecha, tipo, cantidad, motivo) "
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

    private void validarCredito(Connection c, long clienteId, long total) throws SQLException {
        String nombre;
        Long limite;
        try (PreparedStatement p = c.prepareStatement(
                "SELECT nombre, activo, limite_credito FROM clientes WHERE id = ?")) {
            p.setLong(1, clienteId);
            try (ResultSet r = p.executeQuery()) {
                if (!r.next()) throw new IllegalStateException("No se encontró el cliente");
                nombre = r.getString(1);
                if (r.getInt(2) != 1)
                    throw new IllegalStateException("El cliente " + nombre + " está desactivado");
                Object limObj = r.getObject(3);
                limite = limObj == null ? null : ((Number) limObj).longValue();
            }
        }
        if (limite != null) {
            if (limite == 0)
                throw new IllegalStateException(nombre + " no tiene crédito habilitado (límite en 0)");
            long saldoActual = SqliteClienteRepository.saldo(c, clienteId);
            if (saldoActual + total > limite) {
                long disp = Math.max(0L, limite - saldoActual);
                throw new IllegalStateException("El fiado excede el límite de " + nombre
                        + " (límite: " + Sql.dinero(limite) + ", saldo: " + Sql.dinero(saldoActual)
                        + ", disponible: " + Sql.dinero(disp) + ")");
            }
        }
    }

    private long cajaAbierta(Connection c) throws SQLException {
        try (Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT id FROM cortes_caja WHERE cierre IS NULL")) {
            if (!r.next()) throw new IllegalStateException("Primero abra la caja");
            return r.getLong(1);
        }
    }
}
