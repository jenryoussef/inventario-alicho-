package inventario.vista;

import inventario.servicio.AuthService;
import java.awt.*;
import java.awt.event.*;
import javax.swing.*;

public class VentanaPrincipal extends JFrame {
    private static final int INACTIVIDAD_MS = 3 * 60 * 1000;
    private final CardLayout cartas = new CardLayout();
    private final JPanel contenido = new JPanel(cartas);
    private final CardLayout cartasBarra = new CardLayout();
    private final JPanel barraModo = new JPanel(cartasBarra);
    private final BannerAviso banner = new BannerAviso();
    private final Timer inactividad = new Timer(INACTIVIDAD_MS, e -> mostrarVendedor());

    public VentanaPrincipal(AuthService auth, JPanel productos, JPanel ventas) {
        super("Inventario de la tienda");
        DialogosAcceso acceso = new DialogosAcceso(auth);
        Vistas.registrarBanner(banner);

        setIconImages(Vistas.iconosApp());

        JButton entrar = new JButton("Modo administrador");
        entrar.setToolTipText("Abrir opciones de dueño: productos, historial, inventario, fiados y cortes");
        entrar.addActionListener(e -> {
            try {
                mostrarAdmin(); // TEMPORAL: sin contraseña, solo para pruebas
            // if (acceso.pedirAcceso(this)) mostrarAdmin();
            } catch (RuntimeException ex) {
                Vistas.avisarError(ex.getMessage());
            }
        });
        JButton salir = new JButton("Volver a ventas");
        salir.setToolTipText("Cerrar el modo administrador y regresar a la pantalla de ventas");
        salir.addActionListener(e -> mostrarVendedor());

        JPanel btnEntrarWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 5));
        btnEntrarWrap.add(entrar);
        JPanel btnSalirWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 5));
        btnSalirWrap.add(salir);
        barraModo.add(btnEntrarWrap, "vendedor");
        barraModo.add(btnSalirWrap, "admin");

        JPanel norte = new JPanel();
        norte.setLayout(new BoxLayout(norte, BoxLayout.Y_AXIS));
        norte.add(barraModo);
        norte.add(banner);

        contenido.add(ventas, "vendedor");
        contenido.add(productos, "admin");

        setLayout(new BorderLayout());
        add(norte, BorderLayout.NORTH);
        add(contenido, BorderLayout.CENTER);

        inactividad.setRepeats(false);
        Toolkit.getDefaultToolkit().addAWTEventListener(e -> {
            if (inactividad.isRunning()) inactividad.restart();
        }, AWTEvent.KEY_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK);

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1100, 680);
        setExtendedState(MAXIMIZED_BOTH);
        setLocationRelativeTo(null);
    }

    private void mostrarAdmin() {
        banner.ocultar();
        cartasBarra.show(barraModo, "admin");
        cartas.show(contenido, "admin");
        inactividad.restart();
    }

    public void mostrarVendedor() {
        inactividad.stop();
        banner.ocultar();
        // cierra las ventanas emergentes del admin, que pueden mostrar costos
        for (Window w : Window.getWindows())
            if (w instanceof JDialog && w.isShowing()) w.dispose();
        cartasBarra.show(barraModo, "vendedor");
        cartas.show(contenido, "vendedor");
    }
}
