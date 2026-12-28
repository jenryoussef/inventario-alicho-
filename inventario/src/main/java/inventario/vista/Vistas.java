package inventario.vista;

import javax.swing.*;
import javax.swing.event.*;
import javax.swing.table.DefaultTableModel;

/** Ayudas comunes de las pantallas. */
final class Vistas {
    static DefaultTableModel modelo(String... columnas) {
        return new DefaultTableModel(columnas, 0) {
            @Override public boolean isCellEditable(int f, int c) { return false; }
        };
    }

    /** Ejecuta la acción cada vez que el panel vuelve a mostrarse. */
    static void alMostrar(JComponent panel, Runnable accion) {
        panel.addAncestorListener(new AncestorListener() {
            public void ancestorAdded(AncestorEvent e) { accion.run(); }
            public void ancestorRemoved(AncestorEvent e) {}
            public void ancestorMoved(AncestorEvent e) {}
        });
    }
}
