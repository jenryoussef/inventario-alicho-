package inventario.repositorio;

import java.sql.*;

public class SqliteAbonoRepository implements AbonoRepository {
    private final BaseDatos bd;

    public SqliteAbonoRepository(BaseDatos bd) { this.bd = bd; }

    @Override
    public long registrar(long clienteId, long monto, String metodo, String nota) {
        try (Connection c = bd.conectar()) {
            c.setAutoCommit(false);
            try {
                SqliteClienteRepository.verificarClienteActivo(c, clienteId);
                long s = SqliteClienteRepository.saldo(c, clienteId);
                if (monto > s)
                    throw new IllegalArgumentException(
                            "El abono (" + Sql.dinero(monto) + ") supera el saldo actual ("
                                    + Sql.dinero(s) + ")");
                Long corteId = corteAbierto(c);
                if ("Efectivo".equals(metodo) && corteId == null)
                    throw new IllegalStateException(
                            "Caja cerrada: ábrala para registrar abonos en efectivo");
                Sql.ejecutar(c, """
                    INSERT INTO abonos(cliente_id, fecha, monto, metodo, corte_id, nota, estado)
                    VALUES (?, datetime('now','localtime'), ?, ?, ?, ?, 'COMPLETADO')""",
                        clienteId, monto, metodo, corteId, nota);
                long id = Sql.ultimoId(c);
                c.commit();
                return id;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo registrar el abono", e);
        }
    }

    @Override
    public void anular(long abonoId, String motivo) {
        try (Connection c = bd.conectar()) {
            if (Sql.ejecutar(c, "UPDATE abonos SET estado = 'ANULADO', motivo_anulacion = ? "
                    + "WHERE id = ? AND estado = 'COMPLETADO'", motivo, abonoId) == 0)
                throw new IllegalStateException("Ese abono ya está anulado o no existe");
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo anular el abono", e);
        }
    }

    @Override
    public boolean perteneceACorteCerrado(long abonoId) {
        String sql = """
            SELECT 1 FROM abonos a JOIN cortes_caja c ON c.id = a.corte_id
            WHERE a.id = ? AND c.cierre IS NOT NULL""";
        try (Connection c = bd.conectar(); PreparedStatement p = c.prepareStatement(sql)) {
            p.setLong(1, abonoId);
            try (ResultSet r = p.executeQuery()) {
                return r.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo verificar el corte del abono", e);
        }
    }

    private Long corteAbierto(Connection c) throws SQLException {
        try (Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT id FROM cortes_caja WHERE cierre IS NULL")) {
            return r.next() ? r.getLong(1) : null;
        }
    }
}
