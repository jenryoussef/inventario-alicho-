package inventario;

import com.formdev.flatlaf.FlatLightLaf;
import inventario.repositorio.*;
import inventario.seguridad.Pbkdf2Hasher;
import inventario.servicio.*;
import inventario.vista.*;
import java.awt.Font;
import java.nio.file.*;
import javax.swing.*;

/** Único lugar donde se crean y conectan las piezas. */
public class App {
    public static void main(String[] args) {
        FlatLightLaf.setup();
        UIManager.put("defaultFont", new Font("Segoe UI", Font.PLAIN, 14));

        SwingUtilities.invokeLater(() -> {
            try {
                Path carpeta = Path.of(System.getProperty("user.home"), "InventarioTienda");
                Files.createDirectories(carpeta);
                BaseDatos bd = new BaseDatos("jdbc:sqlite:" + carpeta.resolve("inventario.db"));
                bd.inicializar();
                AuthService auth = new AuthService(new SqliteAdminRepository(bd), new Pbkdf2Hasher());
                ProductoService productos = new ProductoService(new SqliteProductoRepository(bd));
                VentaService ventas = new VentaService(new SqliteVentaRepository(bd));
                MovimientoService movimientos = new MovimientoService(new SqliteMovimientoRepository(bd));
                JTabbedPane admin = new JTabbedPane();
                admin.addTab("Productos", new PanelProductos(productos, movimientos));
                admin.addTab("Ventas y ganancias", new PanelHistorial(
                        new HistorialService(new SqliteHistorialRepository(bd))));
                admin.addTab("Entradas y mermas", new PanelMovimientos(productos, movimientos));
                SqliteCorteRepository cortes = new SqliteCorteRepository(bd);
                admin.addTab("Cortes de caja", new PanelCortes(new ReporteCorteService(cortes)));
                JPanel vendedor = new JPanel(new java.awt.BorderLayout());
                PanelVentas pantallaVentas = new PanelVentas(productos, ventas);
                vendedor.add(new PanelCaja(new CorteService(cortes), pantallaVentas::hayVentaPendiente,
                        pantallaVentas::setCajaAbierta), java.awt.BorderLayout.NORTH);
                vendedor.add(pantallaVentas, java.awt.BorderLayout.CENTER);
                JPanel marco = new JPanel(new java.awt.BorderLayout());
                marco.add(admin);
                new VentanaPrincipal(auth, marco, vendedor).setVisible(true);
            } catch (Exception e) {
                JOptionPane.showMessageDialog(null, "No se pudo abrir el sistema:\n" + e.getMessage());
            }
        });
    }
}