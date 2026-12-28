package inventario.repositorio;

import inventario.modelo.CorteCaja;
import java.sql.*;
import java.util.*;

public class SqliteCorteRepository implements CorteRepository, ReporteCorteRepository {
    private final BaseDatos bd;

    public SqliteCorteRepository(BaseDatos bd) { this.bd = bd; }

    @Override
    public boolean hayAbierta() {
        try (Connection c = bd.conectar(); Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT 1 FROM cortes_caja WHERE cierre IS NULL")) {
            return r.next();
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo revisar la caja", e);
        }
    }

    @Override
    public void abrir(long fondo) {
        String sql = "INSERT INTO cortes_caja(apertura, fondo) SELECT datetime('now','localtime'), ? "
                + "WHERE NOT EXISTS (SELECT 1 FROM cortes_caja WHERE cierre IS NULL)";
        try (Connection c = bd.conectar()) {
            if (Sql.ejecutar(c, sql, fondo) == 0) throw new IllegalStateException("La caja ya está abierta");
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo abrir la caja", e);
        }
    }

    @Override
    public void cerrar(long contado) {
        // El esperado queda fijo al cerrar: fondo + ventas en efectivo no anuladas del turno
        String sql = """
            UPDATE cortes_caja SET cierre = datetime('now','localtime'), contado = ?,
              esperado = fondo + COALESCE((SELECT SUM(total) FROM ventas
                WHERE corte_id = cortes_caja.id AND metodo = 'Efectivo' AND estado = 'COMPLETADA'), 0)
            WHERE cierre IS NULL""";
        try (Connection c = bd.conectar()) {
            if (Sql.ejecutar(c, sql, contado) == 0) throw new IllegalStateException("La caja no está abierta");
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudo cerrar la caja", e);
        }
    }

    @Override
    public List<CorteCaja> listar() {
        String sql = "SELECT apertura, cierre, fondo, esperado, contado FROM cortes_caja ORDER BY id DESC";
        try (Connection c = bd.conectar(); Statement s = c.createStatement(); ResultSet r = s.executeQuery(sql)) {
            List<CorteCaja> lista = new ArrayList<>();
            while (r.next())
                lista.add(new CorteCaja(r.getString(1), r.getString(2), r.getLong(3),
                        r.getLong(4), r.getLong(5)));
            return lista;
        } catch (SQLException e) {
            throw new IllegalStateException("No se pudieron leer los cortes", e);
        }
    }
}