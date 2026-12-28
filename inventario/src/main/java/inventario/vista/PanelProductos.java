package inventario.vista;

import inventario.modelo.Producto;
import inventario.servicio.ProductoService;
import java.awt.*;
import java.awt.event.*;
import java.util.List;
import javax.swing.*;
import javax.swing.event.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

public class PanelProductos extends JPanel {
    private static final Color AGOTADO = new Color(255, 190, 190), BAJO = new Color(255, 240, 170);

    private final ProductoService servicio;
    private final JTextField nombre = new JTextField(), costo = new JTextField(), precio = new JTextField(),
            cantidad = new JTextField(), minimo = new JTextField("0"), codigo = new JTextField(),
            buscar = new JTextField(25);
    private final JComboBox<String> categoria = new JComboBox<>();
    private final JLabel estado = new JLabel(" ");
    private final DefaultTableModel modelo =
            Vistas.modelo("Código", "Nombre", "Categoría", "Costo", "Precio", "Cantidad", "Mínimo");
    private final JTable tabla = new JTable(modelo);
    private final JButton guardar = new JButton("Guardar (Enter)"), alternar = new JButton("Desactivar");
    private final JCheckBox soloBajo = new JCheckBox("Solo stock bajo"),
            verInactivos = new JCheckBox("Ver desactivados");
    private List<Producto> visibles = List.of();
    private long editando, ultimoNuevo;
    private String nombreUltimo = "";

    public PanelProductos(ProductoService servicio) {
        super(new BorderLayout(8, 8));
        this.servicio = servicio;
        categoria.setEditable(true);

        JPanel campos = new JPanel(new GridLayout(0, 7, 6, 6));
        for (String t : new String[]{"Nombre", "Categoría", "Costo", "Precio", "Cantidad", "Mínimo",
                "Código (opcional)"})
            campos.add(new JLabel(t));
        for (JComponent c : new JComponent[]{nombre, categoria, costo, precio, cantidad, minimo, codigo})
            campos.add(c);

        JButton nuevo = new JButton("Limpiar (Esc)"), deshacer = new JButton("Deshacer último");
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.LEFT));
        for (JComponent c : new JComponent[]{guardar, nuevo, deshacer, alternar})
            botones.add(c);
        JPanel filtros = new JPanel(new FlowLayout(FlowLayout.LEFT));
        for (JComponent c : new JComponent[]{new JLabel("Buscar:"), buscar, soloBajo, verInactivos})
            filtros.add(c);

        JPanel arriba = new JPanel(new GridLayout(0, 1));
        arriba.add(campos);
        arriba.add(botones);
        arriba.add(filtros);
        add(arriba, BorderLayout.NORTH);
        add(new JScrollPane(tabla), BorderLayout.CENTER);
        add(estado, BorderLayout.SOUTH);

        guardar.addActionListener(e -> guardar());
        for (JTextField c : new JTextField[]{nombre, costo, precio, cantidad, minimo, codigo,
                (JTextField) categoria.getEditor().getEditorComponent()})
            c.addActionListener(e -> guardar());
        nuevo.addActionListener(e -> limpiar());
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke("ESCAPE"), "limpiar");
        getActionMap().put("limpiar", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { limpiar(); }
        });
        deshacer.addActionListener(e -> deshacer());
        alternar.addActionListener(e -> alternarEstado());
        soloBajo.addActionListener(e -> refrescar());
        verInactivos.addActionListener(e -> {
            alternar.setText(verInactivos.isSelected() ? "Reactivar" : "Desactivar");
            limpiar();
            refrescar();
        });
        buscar.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { refrescar(); }
            public void removeUpdate(DocumentEvent e) { refrescar(); }
            public void changedUpdate(DocumentEvent e) { refrescar(); }
        });
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.setDefaultRenderer(Object.class, resaltado());
        tabla.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && tabla.getSelectedRow() >= 0 && !verInactivos.isSelected())
                    editar(visibles.get(tabla.getSelectedRow()));
            }
        });
        Vistas.alMostrar(this, this::actualizar);
        actualizar();
    }

    /** Rojo: sin existencias. Amarillo: en el mínimo o por debajo. */
    private DefaultTableCellRenderer resaltado() {
        return new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                    boolean foco, int fila, int col) {
                super.getTableCellRendererComponent(t, v, sel, foco, fila, col);
                if (!sel) {
                    Producto p = visibles.get(fila);
                    setBackground(!p.stockBajo() ? t.getBackground() : p.cantidad() == 0 ? AGOTADO : BAJO);
                    setForeground(p.stockBajo() ? Color.BLACK : t.getForeground());
                }
                return this;
            }
        };
    }

    private void guardar() {
        try {
            String nom = nombre.getText();
            String cat = String.valueOf(categoria.getEditor().getItem());
            long co = ProductoService.centavos(costo.getText(), "Costo");
            long pr = ProductoService.centavos(precio.getText(), "Precio");
            int ca = ProductoService.entero(cantidad.getText(), "Cantidad");
            int mi = ProductoService.entero(minimo.getText(), "Mínimo");
            if (pr < co && JOptionPane.showConfirmDialog(this, "El precio es menor que el costo. ¿Guardar así?",
                    "Revise", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            long id = servicio.guardar(new Producto(editando, nom, cat, co, pr, ca, mi, codigo.getText()));
            if (editando == 0) {
                ultimoNuevo = id;
                nombreUltimo = nom.trim();
            }
            limpiar();
            cargarCategorias(cat);
            refrescar();
            estado.setText("Guardado: " + nom.trim());
        } catch (RuntimeException e) {
            estado.setText(e.getMessage()); // no se borra lo escrito
            Toolkit.getDefaultToolkit().beep();
        }
    }

    private void alternarEstado() {
        int f = tabla.getSelectedRow();
        if (f < 0) { estado.setText("Seleccione un producto de la tabla"); return; }
        Producto p = visibles.get(f);
        boolean reactivar = verInactivos.isSelected();
        String accion = reactivar ? "Reactivar" : "Desactivar";
        if (JOptionPane.showConfirmDialog(this, "¿" + accion + " " + p.nombre() + "?", "Confirmar",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            if (reactivar) servicio.reactivar(p);
            else servicio.quitar(p.id());
            limpiar();
            actualizar();
            estado.setText((reactivar ? "Reactivado: " : "Desactivado: ") + p.nombre());
        } catch (RuntimeException e) {
            estado.setText(e.getMessage());
        }
    }

    private void editar(Producto p) {
        editando = p.id();
        nombre.setText(p.nombre());
        categoria.setSelectedItem(p.categoria());
        costo.setText(dinero(p.costo()));
        precio.setText(dinero(p.precio()));
        cantidad.setText(String.valueOf(p.cantidad()));
        cantidad.setEnabled(false); // las existencias se ajustan en Inventario (Kardex)
        minimo.setText(String.valueOf(p.minimo()));
        codigo.setText(p.codigo());
        guardar.setText("Actualizar (Enter)");
        nombre.requestFocusInWindow();
    }

    /** Conserva la categoría para cargar varios productos seguidos. */
    private void limpiar() {
        editando = 0;
        for (JTextField c : new JTextField[]{nombre, costo, precio, cantidad, codigo}) c.setText("");
        minimo.setText("0");
        cantidad.setEnabled(true);
        guardar.setText("Guardar (Enter)");
        estado.setText(" ");
        nombre.requestFocusInWindow();
    }

    private void deshacer() {
        if (ultimoNuevo == 0) { estado.setText("No hay nada que deshacer"); return; }
        if (JOptionPane.showConfirmDialog(this, "¿Deshacer el alta de " + nombreUltimo + "?", "Confirmar",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            servicio.deshacerAlta(ultimoNuevo);
            ultimoNuevo = 0;
            limpiar();
            actualizar();
            estado.setText("Se quitó: " + nombreUltimo);
        } catch (RuntimeException e) {
            estado.setText(e.getMessage());
        }
    }

    private void actualizar() {
        Object actual = categoria.getEditor().getItem();
        cargarCategorias(actual == null ? "" : actual.toString());
        refrescar();
    }

    private void cargarCategorias(String actual) {
        categoria.removeAllItems();
        servicio.categorias().forEach(categoria::addItem);
        categoria.setSelectedItem(actual.trim());
    }

    private void refrescar() {
        List<Producto> lista = verInactivos.isSelected()
                ? servicio.buscarInactivos(buscar.getText()) : servicio.buscar(buscar.getText());
        visibles = soloBajo.isSelected() ? lista.stream().filter(Producto::stockBajo).toList() : lista;
        modelo.setRowCount(0);
        for (Producto p : visibles)
            modelo.addRow(new Object[]{p.codigo(), p.nombre(), p.categoria(), dinero(p.costo()),
                    dinero(p.precio()), p.cantidad(), p.minimo()});
    }

    static String dinero(long c) {
        return String.format("%s%d,%02d", c < 0 ? "-" : "", Math.abs(c) / 100, Math.abs(c) % 100);
    }
}