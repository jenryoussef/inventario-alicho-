package inventario.vista;

import inventario.servicio.AuthService;
import java.awt.*;
import java.awt.event.*;
import javax.swing.*;

public class VentanaPrincipal extends JFrame {
    private static final int INACTIVIDAD_MS = 3 * 60 * 1000;
    private final CardLayout cartas = new CardLayout();
    private final JPanel contenido = new JPanel(cartas);
    private final Timer inactividad = new Timer(INACTIVIDAD_MS, e -> mostrarVendedor());

    public VentanaPrincipal(AuthService auth, JPanel productos, JPanel ventas) {
        super("Inventario de la tienda");
        DialogosAcceso acceso = new DialogosAcceso(auth);

        setIconImages(Vistas.iconosApp());
        JButton entrar = new JButton("Entrar como admin");
        entrar.addActionListener(e -> {
            try {
                mostrarAdmin(); // TEMPORAL: sin contraseña, solo para pruebas
            // if (acceso.pedirAcceso(this)) mostrarAdmin();
            } catch (RuntimeException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage());
            }
        });
        JButton salir = new JButton("Volver a ventas");
        salir.addActionListener(e -> mostrarVendedor());

        JPanel vendedor = panel("", entrar);
        vendedor.add(ventas, BorderLayout.CENTER);
        contenido.add(vendedor, "vendedor");
        JPanel admin = panel("", salir);
        admin.add(productos, BorderLayout.CENTER);
        contenido.add(admin, "admin");
        add(contenido);

        inactividad.setRepeats(false);
        Toolkit.getDefaultToolkit().addAWTEventListener(e -> {
            if (inactividad.isRunning()) inactividad.restart();
        }, AWTEvent.KEY_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK);

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1100, 680);
        setExtendedState(MAXIMIZED_BOTH);
        setLocationRelativeTo(null);
    }

    private JPanel panel(String titulo, JButton boton) {
        JPanel p = new JPanel(new BorderLayout());
        JPanel barra = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        barra.add(boton);
        p.add(barra, BorderLayout.NORTH);
        p.add(new JLabel(titulo, SwingConstants.CENTER), BorderLayout.CENTER);
        return p;
    }

    private void mostrarAdmin() {
        cartas.show(contenido, "admin");
        inactividad.restart();
    }

    private void mostrarVendedor() {
        inactividad.stop();
        // cierra las ventanas emergentes del admin, que pueden mostrar costos
        for (Window w : Window.getWindows())
            if (w instanceof JDialog && w.isShowing()) w.dispose();
        cartas.show(contenido, "vendedor");
    }
}
