package inventario.vista;

import java.awt.*;
import javax.swing.*;

/** Campos siempre vacíos y sin pegar. */
final class Formulario {
    private final JPanel panel = new JPanel(new GridLayout(0, 1, 0, 4));

    JTextField texto(String etiqueta) { return agregar(etiqueta, new JTextField(20)); }

    JPasswordField clave(String etiqueta) { return agregar(etiqueta, new JPasswordField(20)); }

    private <T extends JTextField> T agregar(String etiqueta, T campo) {
        campo.setTransferHandler(null);
        panel.add(new JLabel(etiqueta));
        panel.add(campo);
        return campo;
    }

    /** Devuelve la posición del botón elegido, o -1 si se cerró la ventana. */
    int mostrar(Component padre, String titulo, String... botones) {
        JOptionPane p = new JOptionPane(panel, JOptionPane.PLAIN_MESSAGE,
                JOptionPane.DEFAULT_OPTION, null, botones, botones[0]);
        JDialog d = p.createDialog(padre, titulo);
        d.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowOpened(java.awt.event.WindowEvent e) {
                panel.getComponent(1).requestFocusInWindow();
            }
        });
        d.setVisible(true);
        d.dispose();
        return java.util.Arrays.asList(botones).indexOf(p.getValue());
    }
}
