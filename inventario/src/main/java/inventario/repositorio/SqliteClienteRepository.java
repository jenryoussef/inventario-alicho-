package inventario.repositorio;

import inventario.modelo.*;
import java.sql.*;
import java.util.*;

public class SqliteClienteRepository implements ClienteRepository {
    private static final String SQL_SALDO = """
        SELECT
          COALESCE((SELECT SUM(total) FROM ventas
                    WHERE cliente_id = ? AND metodo = 'Fiado' AND estado = 'COMPLETADA'), 0)
          + COALESCE((SELECT SUM(monto) FROM ajustes_cuenta
                      WHERE cliente_id = ? AND tipo = 'SALDO_INICIAL' AND estado = 'COMPLETADO'), 0)
          - COALESCE((SELECT SUM(monto) FROM abonos
                      WHERE cliente_id = ? AND estado = 'COMPLETADO'), 0)
          - COALESCE((SELECT SUM(monto) FROM ajustes_cuenta
                      WHERE cliente_id = ? AND tipo = 'INCOBRABLE' AND estado = 'COMPLETADO'), 0)
          - COALESCE((SELECT SUM(d.monto) FROM devoluciones d
                      JOIN ventas v ON v.id = d.venta_id
                      WHERE d.cliente_id = ? AND v.estado = 'COMPLETADA'), 0)""";

    private final BaseDatos bd;

    public SqliteClienteRepository(BaseDatos bd) { this.bd = bd; }

    /** Fórmula única y compartida del saldo actual del cliente (en centavos). */
    static long saldo(Connection c, long clienteId) throws SQLException {
        try (PreparedStatement p = c.prepareStatement(SQL_SALDO)) {
            for (int i = 1; i <= 5; i++) p.setLong(i, clienteId);
            try (ResultSet r = p.executeQuery()) {
                r.next();
                return r.getLong(1);
            }
        }
    }

    @Override
    public List<Cliente> listar(boolean soloInactivos) {
        String sql = "SELECT id, nombre, telefono, notas, limite_credito, activo "
                + "FROM clientes WHERE activo = ? ORDER BY nombre COLLATE NOCASE";
        try (Connection c = bd.conectar(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, soloInactivos ? 0 : 1);
            List<Cliente> lista = new ArrayList<>();
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) lista.add(construirCliente(c, r));
            }
            return lista;
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudieron leer los clientes", e);
        }
    }

    @Override
    public Cliente buscarPorId(long id) {
        String sql = "SELECT id, nombre, telefono, notas, limite_credito, activo FROM clientes WHERE id = ?";
        try (Connection c = bd.conectar(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setLong(1, id);
            try (ResultSet r = p.executeQuery()) {
                return r.next() ? construirCliente(c, r) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo leer el cliente", e);
        }
    }

    private Cliente construirCliente(Connection c, ResultSet r) throws SQLException {
        long id = r.getLong(1);
        Object limObj = r.getObject(5);
        Long limite = limObj == null ? null : ((Number) limObj).longValue();
        long s = saldo(c, id);
        String debeDesde = s > 0 ? calcularDebeDesde(c, id) : "";
        String ultimoAbono = ultimoAbono(c, id);
        return new Cliente(id, r.getString(2), r.getString(3), r.getString(4),
                limite, r.getInt(6) == 1, s, debeDesde, ultimoAbono);
    }

    private String ultimoAbono(Connection c, long clienteId) throws SQLException {
        try (PreparedStatement p = c.prepareStatement(
                "SELECT COALESCE(MAX(fecha), '') FROM abonos WHERE cliente_id = ? AND estado = 'COMPLETADO'")) {
            p.setLong(1, clienteId);
            try (ResultSet r = p.executeQuery()) {
                r.next();
                return r.getString(1);
            }
        }
    }

    private String calcularDebeDesde(Connection c, long clienteId) throws SQLException {
        List<MovimientoCuenta> movs = cargarEstadoCuenta(c, clienteId);
        // Fecha del primer cargo activo desde la última vez que el saldo acumulado estuvo en 0
        String debeDesde = "";
        long prev = 0;
        for (MovimientoCuenta m : movs) {
            boolean esActivo = m.estado().equals("COMPLETADA") || m.estado().equals("COMPLETADO");
            long actual = m.saldoAcumulado();
            if (esActivo && prev <= 0 && actual > 0) debeDesde = m.fecha();
            if (actual <= 0) debeDesde = "";
            prev = actual;
        }
        return prev > 0 ? debeDesde : "";
    }

    @Override
    public long obtenerLimiteDefecto() {
        try (Connection c = bd.conectar();
             PreparedStatement p = c.prepareStatement(
                     "SELECT valor FROM configuracion WHERE clave = 'limite_fiado_defecto'");
             ResultSet r = p.executeQuery()) {
            return r.next() ? Long.parseLong(r.getString(1)) : 0L;
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo leer el límite por defecto", e);
        }
    }

    @Override
    public void guardarLimiteDefecto(long limiteCentavos) {
        try (Connection c = bd.conectar()) {
            Sql.ejecutar(c, """
                INSERT INTO configuracion(clave, valor) VALUES ('limite_fiado_defecto', ?)
                ON CONFLICT(clave) DO UPDATE SET valor = excluded.valor""",
                    String.valueOf(limiteCentavos));
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo guardar el límite por defecto", e);
        }
    }

    @Override
    public long guardar(long id, String nombre, String telefono, String notas, Long limiteCredito) {
        try (Connection c = bd.conectar()) {
            if (id == 0) {
                Sql.ejecutar(c, "INSERT INTO clientes(nombre, telefono, notas, limite_credito, activo) "
                        + "VALUES (?, ?, ?, ?, 1)", nombre, telefono, notas, limiteCredito);
                return Sql.ultimoId(c);
            }
            if (Sql.ejecutar(c, "UPDATE clientes SET nombre = ?, telefono = ?, notas = ?, limite_credito = ? "
                    + "WHERE id = ?", nombre, telefono, notas, limiteCredito, id) == 0)
                throw new IllegalStateException("No se encontró el cliente");
            return id;
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo guardar el cliente", e);
        }
    }

    @Override
    public void desactivar(long id) {
        try (Connection c = bd.conectar()) {
            c.setAutoCommit(false);
            try {
                long s = saldo(c, id);
                if (s > 0)
                    throw new IllegalStateException("No se puede desactivar: el cliente debe " + Sql.dinero(s));
                if (Sql.ejecutar(c, "UPDATE clientes SET activo = 0 WHERE id = ? AND activo = 1", id) == 0)
                    throw new IllegalStateException("El cliente ya está desactivado");
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo desactivar el cliente", e);
        }
    }

    @Override
    public void reactivar(long id) {
        try (Connection c = bd.conectar()) {
            if (Sql.ejecutar(c, "UPDATE clientes SET activo = 1 WHERE id = ? AND activo = 0", id) == 0)
                throw new IllegalStateException("El cliente ya está activo");
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo reactivar el cliente", e);
        }
    }

    @Override
    public void registrarAjuste(long clienteId, String tipo, long monto, String motivo) {
        try (Connection c = bd.conectar()) {
            c.setAutoCommit(false);
            try {
                verificarClienteActivo(c, clienteId);
                if ("INCOBRABLE".equals(tipo)) {
                    long s = saldo(c, clienteId);
                    if (monto > s)
                        throw new IllegalArgumentException(
                                "El monto incobrable supera el saldo actual (" + Sql.dinero(s) + ")");
                }
                Sql.ejecutar(c, "INSERT INTO ajustes_cuenta(cliente_id, fecha, tipo, monto, motivo, estado) "
                        + "VALUES (?, datetime('now','localtime'), ?, ?, ?, 'COMPLETADO')",
                        clienteId, tipo, monto, motivo);
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo registrar el ajuste", e);
        }
    }

    @Override
    public void anularAjuste(long ajusteId, String motivo) {
        try (Connection c = bd.conectar()) {
            c.setAutoCommit(false);
            try {
                long clienteId;
                String tipo, estado;
                long monto;
                try (PreparedStatement p = c.prepareStatement(
                        "SELECT cliente_id, tipo, monto, estado FROM ajustes_cuenta WHERE id = ?")) {
                    p.setLong(1, ajusteId);
                    try (ResultSet r = p.executeQuery()) {
                        if (!r.next()) throw new IllegalStateException("No se encontró el ajuste");
                        clienteId = r.getLong(1);
                        tipo = r.getString(2);
                        monto = r.getLong(3);
                        estado = r.getString(4);
                    }
                }
                if (!"COMPLETADO".equals(estado))
                    throw new IllegalStateException("Ese ajuste ya está anulado");
                if ("SALDO_INICIAL".equals(tipo)) {
                    long s = saldo(c, clienteId);
                    if (s < monto)
                        throw new IllegalStateException(
                                "No se puede anular: el saldo actual (" + Sql.dinero(s)
                                        + ") es menor al saldo inicial (" + Sql.dinero(monto)
                                        + ") y quedaría negativo");
                }
                Sql.ejecutar(c, "UPDATE ajustes_cuenta SET estado = 'ANULADO', motivo_anulacion = ? WHERE id = ?",
                        motivo, ajusteId);
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo anular el ajuste", e);
        }
    }

    @Override
    public List<VentaResumen> ventasFiadasRetornables(long clienteId) {
        String sql = """
            SELECT v.id, v.fecha, v.metodo, v.estado, COALESCE(cl.nombre, ''),
              v.total - COALESCE((SELECT SUM(dv.monto) FROM devoluciones dv WHERE dv.venta_id = v.id), 0),
              COALESCE((SELECT SUM((d.precio - d.costo) * d.cantidad) FROM detalle_ventas d WHERE d.venta_id = v.id), 0)
              - COALESCE((SELECT SUM((dd.precio - dd.costo) * dd.cantidad)
                          FROM detalle_devoluciones dd JOIN devoluciones dv ON dv.id = dd.devolucion_id
                          WHERE dv.venta_id = v.id), 0)
            FROM ventas v LEFT JOIN clientes cl ON cl.id = v.cliente_id
            WHERE v.cliente_id = ? AND v.metodo = 'Fiado' AND v.estado = 'COMPLETADA'
              AND EXISTS (
                SELECT 1 FROM detalle_ventas d
                WHERE d.venta_id = v.id
                  AND d.cantidad > COALESCE((SELECT SUM(dd.cantidad) FROM detalle_devoluciones dd
                                             WHERE dd.detalle_venta_id = d.id), 0))
            ORDER BY v.id DESC""";
        try (Connection c = bd.conectar(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setLong(1, clienteId);
            List<VentaResumen> lista = new ArrayList<>();
            try (ResultSet r = p.executeQuery()) {
                while (r.next())
                    lista.add(new VentaResumen(r.getLong(1), r.getString(2), r.getString(3),
                            r.getString(4), r.getString(5), r.getLong(6), r.getLong(7)));
            }
            return lista;
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudieron leer las ventas fiadas", e);
        }
    }

    @Override
    public List<LineaDevolucion> lineasVenta(long ventaId) {
        String sql = """
            SELECT d.id, d.producto_id, p.nombre, d.cantidad,
                   COALESCE((SELECT SUM(dd.cantidad) FROM detalle_devoluciones dd
                             WHERE dd.detalle_venta_id = d.id), 0),
                   d.precio, d.costo
            FROM detalle_ventas d JOIN productos p ON p.id = d.producto_id
            WHERE d.venta_id = ? ORDER BY d.id""";
        try (Connection c = bd.conectar(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setLong(1, ventaId);
            List<LineaDevolucion> lista = new ArrayList<>();
            try (ResultSet r = p.executeQuery()) {
                while (r.next())
                    lista.add(new LineaDevolucion(r.getLong(1), r.getLong(2), r.getString(3),
                            r.getInt(4), r.getInt(5), r.getLong(6), r.getLong(7)));
            }
            return lista;
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudieron leer los productos de la venta", e);
        }
    }

    @Override
    public List<DetalleVenta> detalleDevolucion(long devolucionId) {
        String sql = """
            SELECT p.nombre, dd.cantidad, dd.precio, dd.costo
            FROM detalle_devoluciones dd JOIN productos p ON p.id = dd.producto_id
            WHERE dd.devolucion_id = ? ORDER BY dd.id""";
        try (Connection c = bd.conectar(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setLong(1, devolucionId);
            List<DetalleVenta> lista = new ArrayList<>();
            try (ResultSet r = p.executeQuery()) {
                while (r.next())
                    lista.add(new DetalleVenta(r.getString(1), r.getInt(2), r.getLong(3), r.getLong(4)));
            }
            return lista;
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo leer el detalle de la devolución", e);
        }
    }

    @Override
    public long registrarDevolucion(long ventaId, Map<Long, Integer> cantidadesPorDetalle, String motivo) {
        try (Connection c = bd.conectar()) {
            c.setAutoCommit(false);
            try {
                String metodo, estado;
                Object cliObj;
                try (PreparedStatement p = c.prepareStatement(
                        "SELECT metodo, estado, cliente_id FROM ventas WHERE id = ?")) {
                    p.setLong(1, ventaId);
                    try (ResultSet r = p.executeQuery()) {
                        if (!r.next()) throw new IllegalStateException("No se encontró la venta");
                        metodo = r.getString(1);
                        estado = r.getString(2);
                        cliObj = r.getObject(3);
                    }
                }
                if (!"Fiado".equals(metodo) || cliObj == null)
                    throw new IllegalStateException("Solo se permiten devoluciones sobre ventas fiadas");
                if (!"COMPLETADA".equals(estado))
                    throw new IllegalStateException("Esa venta está anulada");
                long clienteId = ((Number) cliObj).longValue();

                record Item(long detalleVentaId, long productoId, int cant, long precio, long costo) {}
                List<Item> items = new ArrayList<>();
                long montoTotal = 0;

                for (var entry : cantidadesPorDetalle.entrySet()) {
                    long detalleId = entry.getKey();
                    int cant = entry.getValue();
                    if (cant <= 0) continue;
                    try (PreparedStatement p = c.prepareStatement("""
                        SELECT d.producto_id, d.cantidad, d.precio, d.costo,
                               COALESCE((SELECT SUM(dd.cantidad) FROM detalle_devoluciones dd
                                         WHERE dd.detalle_venta_id = d.id), 0),
                               pr.nombre
                        FROM detalle_ventas d JOIN productos pr ON pr.id = d.producto_id
                        WHERE d.id = ? AND d.venta_id = ?""")) {
                        p.setLong(1, detalleId);
                        p.setLong(2, ventaId);
                        try (ResultSet r = p.executeQuery()) {
                            if (!r.next())
                                throw new IllegalStateException("Línea de venta inválida");
                            long prodId = r.getLong(1);
                            int vendida = r.getInt(2);
                            long precio = r.getLong(3);
                            long costo = r.getLong(4);
                            int yaDevuelta = r.getInt(5);
                            String nombre = r.getString(6);
                            int disponible = vendida - yaDevuelta;
                            if (cant > disponible)
                                throw new IllegalArgumentException(
                                        nombre + ": solo quedan " + disponible + " unidades para devolver");
                            montoTotal += precio * cant;
                            items.add(new Item(detalleId, prodId, cant, precio, costo));
                        }
                    }
                }
                if (items.isEmpty())
                    throw new IllegalArgumentException("Indique al menos un producto a devolver");

                long saldoActual = saldo(c, clienteId);
                if (montoTotal > saldoActual)
                    throw new IllegalStateException(
                            "La devolución (" + Sql.dinero(montoTotal)
                                    + ") supera el saldo actual del cliente (" + Sql.dinero(saldoActual) + ")");

                Sql.ejecutar(c, "INSERT INTO devoluciones(venta_id, cliente_id, fecha, monto, motivo) "
                        + "VALUES (?, ?, datetime('now','localtime'), ?, ?)",
                        ventaId, clienteId, montoTotal, motivo);
                long devId = Sql.ultimoId(c);

                for (Item it : items) {
                    Sql.ejecutar(c, """
                        INSERT INTO detalle_devoluciones(devolucion_id, detalle_venta_id, producto_id,
                                                         cantidad, precio, costo)
                        VALUES (?, ?, ?, ?, ?, ?)""",
                            devId, it.detalleVentaId, it.productoId, it.cant, it.precio, it.costo);
                    Sql.ejecutar(c, "UPDATE productos SET cantidad = cantidad + ? WHERE id = ?",
                            it.cant, it.productoId);
                    Sql.ejecutar(c, "INSERT INTO movimientos(producto_id, fecha, tipo, cantidad, motivo) "
                            + "VALUES (?, datetime('now','localtime'), 'DEVOLUCION', ?, ?)",
                            it.productoId, it.cant, "Folio " + ventaId + ": " + motivo);
                }
                c.commit();
                return devId;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo registrar la devolución", e);
        }
    }

    @Override
    public List<MovimientoCuenta> estadoCuenta(long clienteId) {
        try (Connection c = bd.conectar()) {
            return cargarEstadoCuenta(c, clienteId);
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo leer el estado de cuenta", e);
        }
    }

    private List<MovimientoCuenta> cargarEstadoCuenta(Connection c, long clienteId) throws SQLException {
        record Evento(String fecha, int orden, long id, String tipo, String detalle,
                      long monto, boolean afectaSaldo, boolean ventaAnulada, String estado,
                      boolean permiteDetalle, boolean permiteAnular) {}
        List<Evento> eventos = new ArrayList<>();

        // 1. Ventas fiadas
        try (PreparedStatement p = c.prepareStatement("""
            SELECT v.id, v.fecha, v.total, v.estado,
                   COALESCE((SELECT COUNT(*) FROM devoluciones d WHERE d.venta_id = v.id), 0)
            FROM ventas v WHERE v.cliente_id = ? AND v.metodo = 'Fiado'""")) {
            p.setLong(1, clienteId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    long id = r.getLong(1);
                    String estado = r.getString(4);
                    boolean anulada = "ANULADA".equals(estado);
                    String det = "Folio " + id + (r.getInt(5) > 0 ? " (con devolución)" : "");
                    eventos.add(new Evento(r.getString(2), 2, id, "VENTA FIADA", det,
                            r.getLong(3), !anulada, anulada, estado, true, false));
                }
            }
        }

        // 2. Ajustes de cuenta (SALDO_INICIAL e INCOBRABLE)
        try (PreparedStatement p = c.prepareStatement(
                "SELECT id, fecha, tipo, monto, motivo, estado, motivo_anulacion "
                        + "FROM ajustes_cuenta WHERE cliente_id = ?")) {
            p.setLong(1, clienteId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    long id = r.getLong(1);
                    String tipoRaw = r.getString(3);
                    boolean esInicial = "SALDO_INICIAL".equals(tipoRaw);
                    long monto = esInicial ? r.getLong(4) : -r.getLong(4);
                    String estado = r.getString(6);
                    boolean activo = "COMPLETADO".equals(estado);
                    String det = r.getString(5) + (activo ? "" : " [Anulado: " + r.getString(7) + "]");
                    eventos.add(new Evento(r.getString(2), esInicial ? 1 : 5, id,
                            esInicial ? "SALDO INICIAL" : "INCOBRABLE", det,
                            monto, activo, false, estado, false, activo));
                }
            }
        }

        // 3. Abonos
        try (PreparedStatement p = c.prepareStatement(
                "SELECT id, fecha, monto, metodo, nota, estado, motivo_anulacion "
                        + "FROM abonos WHERE cliente_id = ?")) {
            p.setLong(1, clienteId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    long id = r.getLong(1);
                    String nota = r.getString(5);
                    String estado = r.getString(6);
                    boolean activo = "COMPLETADO".equals(estado);
                    String det = r.getString(4) + (nota.isBlank() ? "" : " - " + nota)
                            + (activo ? "" : " [Anulado: " + r.getString(7) + "]");
                    eventos.add(new Evento(r.getString(2), 4, id, "ABONO", det,
                            -r.getLong(3), activo, false, estado, false, activo));
                }
            }
        }

        // 4. Devoluciones
        try (PreparedStatement p = c.prepareStatement("""
            SELECT d.id, d.fecha, d.venta_id, d.monto, d.motivo, v.estado
            FROM devoluciones d JOIN ventas v ON v.id = d.venta_id
            WHERE d.cliente_id = ?""")) {
            p.setLong(1, clienteId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    long id = r.getLong(1);
                    boolean ventaAnulada = "ANULADA".equals(r.getString(6));
                    String det = "Folio " + r.getLong(3) + ": " + r.getString(5)
                            + (ventaAnulada ? " [Venta anulada]" : "");
                    String estado = ventaAnulada ? "VENTA ANULADA" : "COMPLETADA";
                    eventos.add(new Evento(r.getString(2), 3, id, "DEVOLUCION", det,
                            -r.getLong(4), !ventaAnulada, ventaAnulada, estado, true, false));
                }
            }
        }

        eventos.sort(Comparator.comparing(Evento::fecha)
                .thenComparingInt(Evento::orden)
                .thenComparingLong(Evento::id));

        List<MovimientoCuenta> resultado = new ArrayList<>();
        long acum = 0;
        for (Evento e : eventos) {
            if (e.afectaSaldo) acum += e.monto;
            resultado.add(new MovimientoCuenta(e.fecha, e.tipo, e.id, e.detalle,
                    e.monto, acum, e.estado, e.ventaAnulada, e.permiteDetalle, e.permiteAnular));
        }
        return resultado;
    }

    static void verificarClienteActivo(Connection c, long clienteId) throws SQLException {
        try (PreparedStatement p = c.prepareStatement("SELECT activo FROM clientes WHERE id = ?")) {
            p.setLong(1, clienteId);
            try (ResultSet r = p.executeQuery()) {
                if (!r.next()) throw new IllegalStateException("No se encontró el cliente");
                if (r.getInt(1) != 1) throw new IllegalStateException("El cliente está desactivado");
            }
        }
    }
}
