package inventario;

import com.formdev.flatlaf.FlatLightLaf;
import inventario.modelo.Cliente;
import inventario.repositorio.*;
import inventario.seguridad.Pbkdf2Hasher;
import inventario.servicio.*;
import inventario.vista.*;
import java.awt.Font;
import java.nio.file.*;
import java.util.function.Consumer;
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
                ClienteService clientes = new ClienteService(new SqliteClienteRepository(bd));
                AbonoService abonos = new AbonoService(new SqliteAbonoRepository(bd));
                SqliteCorteRepository cortesRepo = new SqliteCorteRepository(bd);
                CorteService corteService = new CorteService(cortesRepo);

                VentanaPrincipal[] refVentana = {null};
                PanelVentas pantallaVentas = new PanelVentas(productos, ventas, clientes);
                JTabbedPane tabsVendedor = new JTabbedPane();
                Consumer<Cliente> alFiarCliente = c -> {
                    if (refVentana[0] != null) refVentana[0].mostrarVendedor();
                    tabsVendedor.setSelectedComponent(pantallaVentas);
                    pantallaVentas.prepararFiado(c);
                };

                JTabbedPane admin = new JTabbedPane();
                admin.addTab("Productos", new PanelProductos(productos, movimientos));
                admin.addTab("Ventas y ganancias", new PanelHistorial(
                        new HistorialService(new SqliteHistorialRepository(bd))));
                admin.addTab("Entradas y mermas", new PanelMovimientos(productos, movimientos));
                admin.addTab("Fiados", new PanelFiados(clientes, abonos, corteService::hayAbierta,
                        alFiarCliente, true));
                admin.addTab("Cortes de caja", new PanelCortes(new ReporteCorteService(cortesRepo)));

                PanelFiados fiadosVendedor = new PanelFiados(clientes, abonos, corteService::hayAbierta,
                        alFiarCliente, false);
                tabsVendedor.addTab("Ventas", pantallaVentas);
                tabsVendedor.addTab("Fiados", fiadosVendedor);

                JPanel vendedor = new JPanel(new java.awt.BorderLayout());
                vendedor.add(new PanelCaja(corteService, pantallaVentas::hayVentaPendiente, abierta -> {
                    pantallaVentas.setCajaAbierta(abierta);
                    fiadosVendedor.setCajaAbierta(abierta);
                }), java.awt.BorderLayout.NORTH);
                vendedor.add(tabsVendedor, java.awt.BorderLayout.CENTER);

                JPanel marco = new JPanel(new java.awt.BorderLayout());
                marco.add(admin);
                VentanaPrincipal ventana = new VentanaPrincipal(auth, marco, vendedor);
                refVentana[0] = ventana;
                ventana.setVisible(true);
            } catch (Exception e) {
                JOptionPane.showMessageDialog(null, "No se pudo abrir el sistema:\n" + e.getMessage());
            }
        });
    }
}
