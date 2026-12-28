package inventario.vista;

import inventario.modelo.Producto;
import inventario.modelo.TipoMovimiento;
import inventario.servicio.MovimientoService;
import inventario.servicio.ProductoService;
import java.awt.*;
import java.awt.event.*;
import java.util.List;
import java.util.Set;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.*;
import javax.swing.table.DefaultTableModel;

public class PanelProductos extends JPanel {
    private static final String TOOLTIP_CODIGO = "3 o 4 números para buscar más rápido en caja";

    private final ProductoService servicio;
    private final MovimientoService movimientos;
    private final JTextField buscar = new JTextField(25);
    private final JLabel leyendaAgotados = insignia(Vistas.AGOTADO);
    private final JLabel leyendaBajo = insignia(Vistas.STOCK_BAJO);
    private final DefaultTableModel modelo = Vistas.modeloTipado(
            new Class<?>[]{String.class, String.class, String.class, Long.class, Long.class,
                    Long.class, Integer.class, Integer.class},
            "Código", "Nombre", "Categoría", "Costo", "Precio venta", "Ganancia", "Cantidad", "Stock mínimo");
    private final JTable tabla = new JTable(modelo);
    private final JButton nuevo = Vistas.estiloPrincipal(botonGrande("+ Nuevo producto")),
            editar = botonGrande("Editar producto"),
            ajustar = botonGrande("Ajustar inventario"),
            alternar = Vistas.estiloPeligro(botonGrande("Desactivar producto"));
    private final JCheckBox soloBajo = new JCheckBox("Solo stock bajo"),
            verInactivos = new JCheckBox("Ver desactivados");
    private List<Producto> visibles = List.of();
    private String ultimaCategoria = "";

    public PanelProductos(ProductoService servicio, MovimientoService movimientos) {
        super(new BorderLayout(8, 8));
        this.servicio = servicio;
        this.movimientos = movimientos;
        setBorder(new EmptyBorder(6, 6, 6, 6));

        nuevo.setToolTipText("Agregar un nuevo producto al catálogo");
        editar.setToolTipText("Modificar datos, precio o stock mínimo del producto seleccionado");
        ajustar.setToolTipText("Registrar entrada de mercancía, merma o conteo físico");
        alternar.setToolTipText("Ocultar este producto de Ventas sin borrar su historial");

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        botones.add(nuevo);
        botones.add(editar);
        botones.add(ajustar);
        botones.add(Vistas.separadorVertical());
        botones.add(alternar);

        JPanel filtros = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        for (JComponent c : new JComponent[]{new JLabel("Buscar:"), buscar, soloBajo, verInactivos})
            filtros.add(c);

        JPanel arriba = new JPanel(new GridLayout(0, 1, 0, 2));
        arriba.add(botones);
        arriba.add(filtros);

        JPanel leyenda = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        leyenda.add(leyendaAgotados);
        leyenda.add(leyendaBajo);

        add(arriba, BorderLayout.NORTH);
        add(new JScrollPane(tabla), BorderLayout.CENTER);
        add(leyenda, BorderLayout.SOUTH);

        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Vistas.configurarTabla(tabla, true, 75, 300, 135, 95, 105, 95, 85, 105);
        Vistas.aplicarRender(tabla, Vistas.renderColumna(Set.of(3, 4, 5), Set.of(6, 7), this::colorFila));

        nuevo.addActionListener(e -> abrirFormulario(null));
        editar.addActionListener(e -> editarSeleccionado());
        ajustar.addActionListener(e -> abrirAjusteStock());
        alternar.addActionListener(e -> alternarEstado());
        soloBajo.addActionListener(e -> refrescar());
        verInactivos.addActionListener(e -> {
            boolean inactivos = verInactivos.isSelected();
            alternar.setText(inactivos ? "Reactivar producto" : "Desactivar producto");
            alternar.setToolTipText(inactivos
                    ? "Volver a habilitar este producto en el catálogo de Ventas"
                    : "Ocultar este producto de Ventas sin borrar su historial");
            if (inactivos) Vistas.estiloPositivo(alternar);
            else Vistas.estiloPeligro(alternar);
            editar.setEnabled(!inactivos);
            ajustar.setEnabled(!inactivos);
            refrescar();
        });
        buscar.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { refrescar(); }
            public void removeUpdate(DocumentEvent e) { refrescar(); }
            public void changedUpdate(DocumentEvent e) { refrescar(); }
        });
        tabla.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && !verInactivos.isSelected())
                    editarSeleccionado();
            }
        });
        Vistas.alMostrar(this, this::refrescar);
        refrescar();
    }

    private static JButton botonGrande(String texto) {
        JButton b = new JButton(texto);
        b.setMargin(new Insets(7, 14, 7, 14));
        return b;
    }

    private static JLabel insignia(Color fondo) {
        JLabel l = new JLabel(" ");
        l.setOpaque(true);
        l.setBackground(fondo);
        l.setForeground(Color.BLACK);
        l.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(fondo.darker(), 1),
                new EmptyBorder(3, 8, 3, 8)));
        return l;
    }

    private Color colorFila(int filaModelo) {
        Producto p = visibles.get(filaModelo);
        if (!p.stockBajo()) return null;
        return p.cantidad() == 0 ? Vistas.AGOTADO : Vistas.STOCK_BAJO;
    }

    private Producto seleccionado() {
        int f = tabla.getSelectedRow();
        if (f < 0) return null;
        return visibles.get(tabla.convertRowIndexToModel(f));
    }

    private void editarSeleccionado() {
        Producto p = seleccionado();
        if (p == null) {
            Vistas.avisarInfo("Seleccione un producto de la tabla");
            return;
        }
        abrirFormulario(p);
    }

    private void abrirFormulario(Producto existente) {
        boolean esEdicion = existente != null;
        Window dueño = SwingUtilities.getWindowAncestor(this);
        JDialog dialogo = new JDialog(dueño, esEdicion ? "Editar producto" : "Nuevo producto",
                Dialog.ModalityType.APPLICATION_MODAL);

        JTextField nombre = new JTextField(18);
        JComboBox<String> categoria = new JComboBox<>();
        categoria.setEditable(true);
        servicio.categorias().forEach(categoria::addItem);
        JTextField codigo = new JTextField(18);
        codigo.setToolTipText(TOOLTIP_CODIGO);
        JTextField minimo = new JTextField(esEdicion ? String.valueOf(existente.minimo()) : "0", 18);
        JTextField costo = new JTextField(18);
        JTextField precio = new JTextField(18);
        JTextField cantidad = new JTextField(18);

        if (esEdicion) {
            nombre.setText(existente.nombre());
            categoria.setSelectedItem(existente.categoria());
            codigo.setText(existente.codigo());
            costo.setText(dinero(existente.costo()));
            precio.setText(dinero(existente.precio()));
            cantidad.setText(String.valueOf(existente.cantidad()));
            cantidad.setEnabled(false);
        } else {
            categoria.setSelectedItem(ultimaCategoria);
        }

        JLabel etiquetaCodigo = new JLabel("Código rápido");
        etiquetaCodigo.setToolTipText(TOOLTIP_CODIGO);
        JLabel notaStock = new JLabel("<html><i>Para cambiar existencias, usa <b>Ajustar inventario</b></i></html>");
        notaStock.setForeground(new Color(90, 95, 105));

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(new EmptyBorder(12, 14, 6, 14));
        agregarPar(form, 0, 0, new JLabel("Nombre"), nombre);
        agregarPar(form, 0, 1, new JLabel("Categoría"), categoria);
        agregarPar(form, 0, 2, etiquetaCodigo, codigo);
        agregarPar(form, 0, 3, new JLabel("Stock mínimo"), minimo);

        agregarPar(form, 1, 0, new JLabel("Costo"), costo);
        agregarPar(form, 1, 1, new JLabel("Precio venta"), precio);
        agregarPar(form, 1, 2, new JLabel("Cantidad"), cantidad);
        GridBagConstraints gcNota = gbc(1, 6);
        gcNota.gridheight = 2;
        gcNota.anchor = GridBagConstraints.WEST;
        gcNota.insets = new Insets(6, 14, 4, 4);
        form.add(notaStock, gcNota);

        JLabel error = new JLabel(" ");
        error.setForeground(new Color(185, 28, 28));
        error.setBorder(new EmptyBorder(0, 14, 4, 14));

        JButton cancelar = new JButton("Cancelar");
        JButton guardar = Vistas.estiloPrincipal(new JButton(esEdicion ? "Guardar cambios" : "Guardar producto"));
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        pie.add(cancelar);
        pie.add(guardar);

        JPanel inferior = new JPanel(new BorderLayout());
        inferior.add(error, BorderLayout.NORTH);
        inferior.add(pie, BorderLayout.SOUTH);

        dialogo.setLayout(new BorderLayout(0, 4));
        dialogo.add(form, BorderLayout.CENTER);
        dialogo.add(inferior, BorderLayout.SOUTH);
        dialogo.getRootPane().setDefaultButton(guardar);
        cerrarConEscape(dialogo);

        cancelar.addActionListener(e -> dialogo.dispose());
        guardar.addActionListener(e -> {
            try {
                String nom = nombre.getText();
                String cat = String.valueOf(categoria.getEditor().getItem());
                long co = ProductoService.centavos(costo.getText(), "Costo");
                long pr = ProductoService.centavos(precio.getText(), "Precio venta");
                int ca = ProductoService.entero(cantidad.getText(), "Cantidad");
                int mi = ProductoService.entero(minimo.getText(), "Stock mínimo");
                if (pr < co && JOptionPane.showConfirmDialog(dialogo,
                        "El precio venta es menor que el costo. ¿Guardar así?", "Revise",
                        JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION)
                    return;
                long id = esEdicion ? existente.id() : 0;
                servicio.guardar(new Producto(id, nom, cat, co, pr, ca, mi, codigo.getText()));
                ultimaCategoria = cat.trim();
                dialogo.dispose();
                refrescar();
                Vistas.avisarExito("Producto guardado: " + nom.trim());
            } catch (RuntimeException ex) {
                error.setText(ex.getMessage());
                Toolkit.getDefaultToolkit().beep();
            }
        });

        dialogo.pack();
        dialogo.setResizable(false);
        dialogo.setLocationRelativeTo(dueño);
        nombre.requestFocusInWindow();
        dialogo.setVisible(true);
    }

    private void abrirAjusteStock() {
        List<Producto> activos = servicio.buscar("");
        if (activos.isEmpty()) {
            Vistas.avisarInfo("No hay productos activos para ajustar");
            return;
        }
        Producto inicial = seleccionado();
        Window dueño = SwingUtilities.getWindowAncestor(this);
        JDialog dialogo = new JDialog(dueño, "Ajustar inventario", Dialog.ModalityType.APPLICATION_MODAL);

        JComboBox<Producto> comboProducto = new JComboBox<>(activos.toArray(Producto[]::new));
        comboProducto.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i,
                    boolean s, boolean f) {
                String texto = v instanceof Producto p ? p.nombre() + " (quedan " + p.cantidad() + ")" : "";
                return super.getListCellRendererComponent(l, texto, i, s, f);
            }
        });
        if (inicial != null) {
            for (int i = 0; i < activos.size(); i++) {
                if (activos.get(i).id() == inicial.id()) {
                    comboProducto.setSelectedIndex(i);
                    break;
                }
            }
        }

        JComboBox<TipoMovimiento> comboTipo = new JComboBox<>(TipoMovimiento.values());
        JTextField campoCantidad = new JTextField(18);
        JTextField campoMotivo = new JTextField(18);
        JLabel notaAjuste = new JLabel("<html><i>En <b>AJUSTE</b>, escriba la cantidad real contada</i></html>");
        notaAjuste.setForeground(new Color(90, 95, 105));

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(new EmptyBorder(12, 14, 6, 14));
        agregarPar(form, 0, 0, new JLabel("Producto"), comboProducto);
        agregarPar(form, 0, 1, new JLabel("Tipo de movimiento"), comboTipo);
        agregarPar(form, 1, 0, new JLabel("Cantidad"), campoCantidad);
        agregarPar(form, 1, 1, new JLabel("Motivo"), campoMotivo);
        GridBagConstraints gcNota = gbc(0, 4);
        gcNota.gridwidth = 2;
        gcNota.insets = new Insets(6, 4, 2, 4);
        form.add(notaAjuste, gcNota);

        JLabel error = new JLabel(" ");
        error.setForeground(new Color(185, 28, 28));
        error.setBorder(new EmptyBorder(0, 14, 4, 14));

        JButton cancelar = new JButton("Cancelar");
        JButton registrar = Vistas.estiloPrincipal(new JButton("Registrar ajuste"));
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        pie.add(cancelar);
        pie.add(registrar);

        JPanel inferior = new JPanel(new BorderLayout());
        inferior.add(error, BorderLayout.NORTH);
        inferior.add(pie, BorderLayout.SOUTH);

        dialogo.setLayout(new BorderLayout(0, 4));
        dialogo.add(form, BorderLayout.CENTER);
        dialogo.add(inferior, BorderLayout.SOUTH);
        dialogo.getRootPane().setDefaultButton(registrar);
        cerrarConEscape(dialogo);

        cancelar.addActionListener(e -> dialogo.dispose());
        registrar.addActionListener(e -> {
            try {
                Producto p = (Producto) comboProducto.getSelectedItem();
                if (p == null) throw new IllegalArgumentException("Elija un producto");
                TipoMovimiento t = (TipoMovimiento) comboTipo.getSelectedItem();
                int n = ProductoService.entero(campoCantidad.getText(), "Cantidad");
                if (JOptionPane.showConfirmDialog(dialogo,
                        t + " de " + n + " en " + p.nombre() + ". ¿Confirmar?", "Revise",
                        JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION)
                    return;
                movimientos.registrar(p.id(), t, n, campoMotivo.getText());
                dialogo.dispose();
                refrescar();
                Vistas.avisarExito("Stock actualizado: " + p.nombre());
            } catch (RuntimeException ex) {
                error.setText(ex.getMessage());
                Toolkit.getDefaultToolkit().beep();
            }
        });

        dialogo.pack();
        dialogo.setResizable(false);
        dialogo.setLocationRelativeTo(dueño);
        if (inicial != null) campoCantidad.requestFocusInWindow();
        dialogo.setVisible(true);
    }

    private static void agregarPar(JPanel panel, int col, int filaPar, JLabel etiqueta, JComponent campo) {
        GridBagConstraints gcLbl = gbc(col, filaPar * 2);
        gcLbl.insets = new Insets(4, col == 0 ? 4 : 14, 2, 4);
        panel.add(etiqueta, gcLbl);

        GridBagConstraints gcCampo = gbc(col, filaPar * 2 + 1);
        gcCampo.insets = new Insets(0, col == 0 ? 4 : 14, 8, 4);
        panel.add(campo, gcCampo);
    }

    private static GridBagConstraints gbc(int x, int y) {
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = x;
        gc.gridy = y;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.anchor = GridBagConstraints.WEST;
        gc.weightx = 1.0;
        return gc;
    }

    private static void cerrarConEscape(JDialog dialogo) {
        dialogo.getRootPane().registerKeyboardAction(
                e -> dialogo.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    private void alternarEstado() {
        Producto p = seleccionado();
        if (p == null) {
            Vistas.avisarInfo("Seleccione un producto de la tabla");
            return;
        }
        boolean reactivar = verInactivos.isSelected();
        String accion = reactivar ? "Reactivar" : "Desactivar";
        if (JOptionPane.showConfirmDialog(this, "¿" + accion + " " + p.nombre() + "?", "Confirmar",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION)
            return;
        try {
            if (reactivar) servicio.reactivar(p);
            else servicio.quitar(p.id());
            refrescar();
            Vistas.avisarExito((reactivar ? "Producto reactivado: " : "Producto desactivado: ") + p.nombre());
        } catch (RuntimeException e) {
            Vistas.avisarError(e.getMessage());
        }
    }

    private void refrescar() {
        List<Producto> lista = verInactivos.isSelected()
                ? servicio.buscarInactivos(buscar.getText()) : servicio.buscar(buscar.getText());
        visibles = soloBajo.isSelected() ? lista.stream().filter(Producto::stockBajo).toList() : lista;
        modelo.setRowCount(0);
        int agotados = 0, bajo = 0;
        for (Producto p : lista) {
            if (p.cantidad() == 0) agotados++;
            else if (p.stockBajo()) bajo++;
        }
        leyendaAgotados.setText("Rojo: Agotados (" + agotados + ")");
        leyendaBajo.setText("Amarillo: Stock bajo (" + bajo + ")");
        for (Producto p : visibles) {
            modelo.addRow(new Object[]{p.codigo(), p.nombre(), p.categoria(), p.costo(),
                    p.precio(), p.precio() - p.costo(), p.cantidad(), p.minimo()});
        }
    }

    static String dinero(long c) {
        return Vistas.dinero(c);
    }
}
