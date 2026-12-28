package inventario.vista;

import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Set;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.*;
import javax.swing.table.*;

/** Ayudas comunes de las pantallas. */
final class Vistas {
    static final Color AGOTADO = new Color(255, 200, 200);
    static final Color STOCK_BAJO = new Color(255, 240, 175);
    static final int ALTURA_FILA = 27;

    private static BannerAviso banner;

    static void registrarBanner(BannerAviso b) { banner = b; }

    static void avisarExito(String mensaje) {
        if (banner != null) banner.mostrarExito(mensaje);
    }

    static void avisarError(String mensaje) {
        if (banner != null) banner.mostrarError(mensaje);
        else Toolkit.getDefaultToolkit().beep();
    }

    static void avisarInfo(String mensaje) {
        if (banner != null) banner.mostrarInfo(mensaje);
    }

    static JButton estiloPrincipal(JButton b) {
        b.putClientProperty("FlatLaf.style",
                "background:#0F766E; foreground:#FFFFFF; hoverBackground:#0D655E; "
                        + "pressedBackground:#0A524C; borderColor:#0F766E; focusedBorderColor:#14B8A6; font:bold");
        return b;
    }

    static JButton estiloDestacado(JButton b) {
        b.putClientProperty("FlatLaf.style",
                "background:#15803D; foreground:#FFFFFF; hoverBackground:#166534; "
                        + "pressedBackground:#14532D; borderColor:#15803D; focusedBorderColor:#22C55E; font:bold");
        return b;
    }

    static JButton estiloPositivo(JButton b) {
        b.putClientProperty("FlatLaf.style",
                "background:#DCFCE7; foreground:#166534; hoverBackground:#BBF7D0; "
                        + "borderColor:#86EFAC; font:bold");
        return b;
    }

    static JButton estiloPeligro(JButton b) {
        b.putClientProperty("FlatLaf.style",
                "background:#FEE2E2; foreground:#991B1B; hoverBackground:#FECACA; "
                        + "borderColor:#FCA5A5");
        return b;
    }

    static JSeparator separadorVertical() {
        JSeparator sep = new JSeparator(SwingConstants.VERTICAL);
        sep.setPreferredSize(new Dimension(2, 26));
        return sep;
    }

    static void estilizarInsignia(JLabel l, Color fondo, Color texto, Color borde) {
        l.setOpaque(true);
        l.setBackground(fondo);
        l.setForeground(texto);
        l.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(borde, 1),
                new EmptyBorder(3, 9, 3, 9)));
    }

    static DefaultTableModel modelo(String... columnas) {
        return new DefaultTableModel(columnas, 0) {
            @Override public boolean isCellEditable(int f, int c) { return false; }
        };
    }

    static DefaultTableModel modeloTipado(Class<?>[] tipos, String... columnas) {
        return new DefaultTableModel(columnas, 0) {
            @Override public boolean isCellEditable(int f, int c) { return false; }
            @Override public Class<?> getColumnClass(int c) {
                return c >= 0 && c < tipos.length ? tipos[c] : Object.class;
            }
        };
    }

    static void configurarTabla(JTable tabla, boolean ordenable, int... anchos) {
        tabla.setRowHeight(ALTURA_FILA);
        tabla.setShowHorizontalLines(true);
        tabla.setIntercellSpacing(new Dimension(6, 0));
        tabla.getTableHeader().setReorderingAllowed(false);
        if (ordenable) tabla.setAutoCreateRowSorter(true);
        TableColumnModel cols = tabla.getColumnModel();
        for (int i = 0; i < Math.min(anchos.length, cols.getColumnCount()); i++) {
            TableColumn col = cols.getColumn(i);
            col.setPreferredWidth(anchos[i]);
            if (anchos[i] <= 80) {
                col.setMinWidth(60);
                col.setMaxWidth(115);
            }
        }
    }

    static void aplicarRender(JTable tabla, DefaultTableCellRenderer render) {
        tabla.setDefaultRenderer(Object.class, render);
        tabla.setDefaultRenderer(Number.class, render);
        tabla.setDefaultRenderer(Integer.class, render);
        tabla.setDefaultRenderer(Long.class, render);
    }

    static DefaultTableCellRenderer renderColumna(Set<Integer> colsDinero, Set<Integer> colsDerecha,
                                                RowColorizador colorizador) {
        return new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                    boolean foco, int fila, int col) {
                super.getTableCellRendererComponent(t, v, sel, foco, fila, col);
                int colModelo = t.convertColumnIndexToModel(col);
                setHorizontalAlignment(colsDerecha.contains(colModelo) || colsDinero.contains(colModelo)
                        ? SwingConstants.RIGHT : SwingConstants.LEFT);
                if (colsDinero.contains(colModelo) && v instanceof Number n)
                    setText(dinero(n.longValue()));
                if (!sel) {
                    Color fondo = colorizador == null ? null : colorizador.color(t.convertRowIndexToModel(fila));
                    setBackground(fondo != null ? fondo : t.getBackground());
                    setForeground(fondo != null ? Color.BLACK : t.getForeground());
                }
                return this;
            }
        };
    }

    static String dinero(long c) {
        return String.format("%s%d,%02d", c < 0 ? "-" : "", Math.abs(c) / 100, Math.abs(c) % 100);
    }

    /** Ejecuta la acción cada vez que el panel vuelve a mostrarse. */
    static void alMostrar(JComponent panel, Runnable accion) {
        panel.addAncestorListener(new AncestorListener() {
            public void ancestorAdded(AncestorEvent e) { accion.run(); }
            public void ancestorRemoved(AncestorEvent e) {}
            public void ancestorMoved(AncestorEvent e) {}
        });
    }

    /** Genera el icono propio de la aplicación en varios tamaños. */
    static List<Image> iconosApp() {
        return List.of(icono(16), icono(32), icono(48), icono(64));
    }

    private static Image icono(int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        double arc = size * 0.24;
        g.setPaint(new GradientPaint(0, 0, new Color(15, 118, 110), size, size, new Color(3, 105, 161)));
        g.fill(new RoundRectangle2D.Double(0, 0, size, size, arc, arc));

        // Caja / paquete estilizado en blanco
        g.setColor(Color.WHITE);
        float pad = size * 0.22f;
        float w = size - 2 * pad;
        float h = w * 0.78f;
        float y = pad + w * 0.14f;
        g.setStroke(new BasicStroke(Math.max(1.4f, size * 0.08f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new RoundRectangle2D.Double(pad, y, w, h, size * 0.1, size * 0.1));
        g.drawLine(Math.round(pad), Math.round(y + h * 0.34f), Math.round(pad + w), Math.round(y + h * 0.34f));
        g.drawLine(Math.round(size * 0.5f), Math.round(y), Math.round(size * 0.5f), Math.round(y + h * 0.34f));
        g.dispose();
        return img;
    }

    @FunctionalInterface
    interface RowColorizador {
        Color color(int filaModelo);
    }
}
