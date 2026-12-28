package inventario.repositorio;

import java.sql.*;

public class BaseDatos {
    private final String url;

    public BaseDatos(String url) { this.url = url; }

    public Connection conectar() throws SQLException {
        Connection c = DriverManager.getConnection(url);
        try (Statement s = c.createStatement()) {
            s.execute("PRAGMA foreign_keys = ON");  // no permite referencias a datos que no existen
            s.execute("PRAGMA synchronous = FULL"); // cada venta queda escrita en el disco
            s.execute("PRAGMA busy_timeout = 3000");
        } catch (SQLException e) {
            c.close();
            throw e;
        }
        return c;
    }

    public void inicializar() throws SQLException {
        try (Connection c = conectar(); Statement s = c.createStatement()) {
            s.execute("PRAGMA journal_mode = WAL"); // más resistente a apagones; queda guardado en el archivo
            s.execute("""
                CREATE TABLE IF NOT EXISTS administrador (
                  id INTEGER PRIMARY KEY CHECK (id = 1),
                  usuario TEXT NOT NULL,
                  hash_clave TEXT NOT NULL,
                  hash_recuperacion TEXT NOT NULL)""");
            s.execute("""
                CREATE TABLE IF NOT EXISTS categorias (
                  id INTEGER PRIMARY KEY,
                  nombre TEXT NOT NULL UNIQUE)""");
            s.execute("""
                CREATE TABLE IF NOT EXISTS productos (
                  id INTEGER PRIMARY KEY,
                  nombre TEXT NOT NULL,
                  categoria_id INTEGER NOT NULL REFERENCES categorias(id),
                  costo INTEGER NOT NULL CHECK (costo >= 0),
                  precio INTEGER NOT NULL CHECK (precio > 0),
                  cantidad INTEGER NOT NULL CHECK (cantidad >= 0),
                  minimo INTEGER NOT NULL DEFAULT 0,
                  activo INTEGER NOT NULL DEFAULT 1)""");
            s.execute("""
                CREATE TABLE IF NOT EXISTS ventas (
                  id INTEGER PRIMARY KEY,
                  fecha TEXT NOT NULL,
                  total INTEGER NOT NULL,
                  metodo TEXT NOT NULL,
                  estado TEXT NOT NULL DEFAULT 'COMPLETADA')""");
            s.execute("""
                CREATE TABLE IF NOT EXISTS detalle_ventas (
                  id INTEGER PRIMARY KEY,
                  venta_id INTEGER NOT NULL REFERENCES ventas(id),
                  producto_id INTEGER NOT NULL REFERENCES productos(id),
                  cantidad INTEGER NOT NULL CHECK (cantidad > 0),
                  precio INTEGER NOT NULL,
                  costo INTEGER NOT NULL)""");
            s.execute("""
                CREATE TABLE IF NOT EXISTS movimientos (
                  id INTEGER PRIMARY KEY,
                  producto_id INTEGER NOT NULL REFERENCES productos(id),
                  fecha TEXT NOT NULL,
                  tipo TEXT NOT NULL,
                  cantidad INTEGER NOT NULL,
                  motivo TEXT NOT NULL)""");
            s.execute("""
                CREATE TABLE IF NOT EXISTS cortes_caja (
                  id INTEGER PRIMARY KEY,
                  apertura TEXT NOT NULL,
                  cierre TEXT,
                  fondo INTEGER NOT NULL CHECK (fondo >= 0),
                  esperado INTEGER,
                  contado INTEGER CHECK (contado >= 0))""");
            if (!existeColumna(s, "ventas", "corte_id"))
                s.execute("ALTER TABLE ventas ADD COLUMN corte_id INTEGER REFERENCES cortes_caja(id)");
            // Bases creadas antes del código corto: se agrega la columna sin perder datos
            if (!existeColumna(s, "productos", "codigo"))
                s.execute("ALTER TABLE productos ADD COLUMN codigo TEXT");
            s.execute("CREATE UNIQUE INDEX IF NOT EXISTS codigo_activo ON productos(codigo) WHERE activo = 1");
        }
    }

    private boolean existeColumna(Statement s, String tabla, String columna) throws SQLException {
        try (ResultSet r = s.executeQuery(
                "SELECT 1 FROM pragma_table_info('" + tabla + "') WHERE name = '" + columna + "'")) {
            return r.next();
        }
    }
}