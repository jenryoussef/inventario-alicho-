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

            // ===== Módulo de Fiados (migración segura) =====
            s.execute("""
                CREATE TABLE IF NOT EXISTS configuracion (
                  clave TEXT PRIMARY KEY,
                  valor TEXT NOT NULL)""");
            s.execute("INSERT OR IGNORE INTO configuracion(clave, valor) VALUES ('limite_fiado_defecto', '0')");
            s.execute("""
                CREATE TABLE IF NOT EXISTS clientes (
                  id INTEGER PRIMARY KEY,
                  nombre TEXT NOT NULL,
                  telefono TEXT NOT NULL DEFAULT '',
                  notas TEXT NOT NULL DEFAULT '',
                  limite_credito INTEGER CHECK (limite_credito IS NULL OR limite_credito >= 0),
                  activo INTEGER NOT NULL DEFAULT 1)""");
            s.execute("""
                CREATE TABLE IF NOT EXISTS abonos (
                  id INTEGER PRIMARY KEY,
                  cliente_id INTEGER NOT NULL REFERENCES clientes(id),
                  fecha TEXT NOT NULL,
                  monto INTEGER NOT NULL CHECK (monto > 0),
                  metodo TEXT NOT NULL CHECK (metodo IN ('Efectivo','Transferencia','Tarjeta')),
                  corte_id INTEGER REFERENCES cortes_caja(id),
                  nota TEXT NOT NULL DEFAULT '',
                  estado TEXT NOT NULL DEFAULT 'COMPLETADO' CHECK (estado IN ('COMPLETADO','ANULADO')),
                  motivo_anulacion TEXT NOT NULL DEFAULT '')""");
            s.execute("""
                CREATE TABLE IF NOT EXISTS ajustes_cuenta (
                  id INTEGER PRIMARY KEY,
                  cliente_id INTEGER NOT NULL REFERENCES clientes(id),
                  fecha TEXT NOT NULL,
                  tipo TEXT NOT NULL CHECK (tipo IN ('SALDO_INICIAL','INCOBRABLE')),
                  monto INTEGER NOT NULL CHECK (monto > 0),
                  motivo TEXT NOT NULL,
                  estado TEXT NOT NULL DEFAULT 'COMPLETADO' CHECK (estado IN ('COMPLETADO','ANULADO')),
                  motivo_anulacion TEXT NOT NULL DEFAULT '')""");
            s.execute("""
                CREATE TABLE IF NOT EXISTS devoluciones (
                  id INTEGER PRIMARY KEY,
                  venta_id INTEGER NOT NULL REFERENCES ventas(id),
                  cliente_id INTEGER NOT NULL REFERENCES clientes(id),
                  fecha TEXT NOT NULL,
                  monto INTEGER NOT NULL CHECK (monto > 0),
                  motivo TEXT NOT NULL)""");
            s.execute("""
                CREATE TABLE IF NOT EXISTS detalle_devoluciones (
                  id INTEGER PRIMARY KEY,
                  devolucion_id INTEGER NOT NULL REFERENCES devoluciones(id),
                  detalle_venta_id INTEGER NOT NULL REFERENCES detalle_ventas(id),
                  producto_id INTEGER NOT NULL REFERENCES productos(id),
                  cantidad INTEGER NOT NULL CHECK (cantidad > 0),
                  precio INTEGER NOT NULL,
                  costo INTEGER NOT NULL)""");
            if (!existeColumna(s, "ventas", "cliente_id"))
                s.execute("ALTER TABLE ventas ADD COLUMN cliente_id INTEGER REFERENCES clientes(id)");
        }
    }

    private boolean existeColumna(Statement s, String tabla, String columna) throws SQLException {
        try (ResultSet r = s.executeQuery(
                "SELECT 1 FROM pragma_table_info('" + tabla + "') WHERE name = '" + columna + "'")) {
            return r.next();
        }
    }
}