package inventario.vista;

import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Barra temporal de avisos globales que se oculta sola a los 4 segundos. */
public class BannerAviso extends JPanel {
    private static final int DURACION_MS = 4000;

    private static final Color EXITO_BG = new Color(220, 252, 231);
    private static final Color EXITO_FG = new Color(22, 101, 52);
    private static final Color EXITO_BD = new Color(134, 239, 172);

    private static final Color ERROR_BG = new Color(254, 226, 226);
    private static final Color ERROR_FG = new Color(153, 27, 27);
    private static final Color ERROR_BD = new Color(252, 165, 165);

    private static final Color INFO_BG = new Color(219, 234, 254);
    private static final Color INFO_FG = new Color(30, 64, 175);
    private static final Color INFO_BD = new Color(147, 197, 253);

    private final JLabel texto = new JLabel();
    private final Timer temporizador;

    public BannerAviso() {
        super(new BorderLayout());
        texto.setFont(texto.getFont().deriveFont(Font.BOLD));
        texto.setBorder(new EmptyBorder(8, 16, 8, 16));
        add(texto, BorderLayout.CENTER);
        setVisible(false);

        temporizador = new Timer(DURACION_MS, e -> ocultar());
        temporizador.setRepeats(false);
    }

    public void mostrarExito(String mensaje) {
        mostrar(mensaje, EXITO_BG, EXITO_FG, EXITO_BD);
    }

    public void mostrarError(String mensaje) {
        mostrar(mensaje, ERROR_BG, ERROR_FG, ERROR_BD);
        Toolkit.getDefaultToolkit().beep();
    }

    public void mostrarInfo(String mensaje) {
        mostrar(mensaje, INFO_BG, INFO_FG, INFO_BD);
    }

    public void ocultar() {
        temporizador.stop();
        if (isVisible()) {
            setVisible(false);
            Container p = getParent();
            if (p != null) {
                p.revalidate();
                p.repaint();
            }
        }
    }

    private void mostrar(String mensaje, Color fondo, Color fg, Color borde) {
        texto.setText(mensaje == null ? "" : mensaje);
        texto.setForeground(fg);
        setBackground(fondo);
        setBorder(BorderFactory.createMatteBorder(1, 0, 1, 0, borde));
        setVisible(true);
        temporizador.restart();
        Container p = getParent();
        if (p != null) {
            p.revalidate();
            p.repaint();
        }
    }
}
