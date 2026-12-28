package inventario.vista;

import inventario.modelo.*;
import inventario.servicio.*;
import java.awt.*;
import java.time.LocalDate;
import java.util.Set;
import javax.swing.*;
import javax.swing.event.*;
import javax.swing.table.DefaultTableModel;

public class PanelMovimientos extends JPanel {
    private final ProductoService productos;
    private final MovimientoService servicio;
    private final JTextField buscar = new JTextField(12), cantidad = new JTextField(5), motivo = new JTextField(18),
            desde = new JTextField(LocalDate.now().toString(), 10),
            hasta = new JTextField(LocalDate.now().toString(), 10);
    private final JComboBox<Producto> producto = new JComboBox<>();
    private final JComboBox<TipoMovimiento> tipo = new JComboBox<>(TipoMovimiento.values());
    private final JComboBox<String> filtroTipo =
            new JComboBox<>(new String[]{"Todos", "ENTRADA", "MERMA", "AJUSTE", "VENTA", "ANULACION", "DEVOLUCION"});
    private final JLabel estado = new JLabel(" ");
    private final DefaultTableModel modelo = Vistas.modeloTipado(
            new Class<?>[]{String.class, String.class, String.class, Integer.class, String.class},
            "Fecha", "Producto", "Tipo", "Cantidad", "Motivo");
    private final JTable tabla = new JTable(modelo);

    public PanelMovimientos(ProductoService productos, MovimientoService servicio) {
        super(new BorderLayout(8, 8));
        this.productos = productos;
        this.servicio = servicio;
        producto.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean s, boolean f) {
                String texto = v instanceof Producto p ? p.nombre() + " (quedan " + p.cantidad() + ")" : "";
                return super.getListCellRendererComponent(l, texto, i, s, f);
            }
        });
        JButton registrar = new JButton("Registrar"), consultar = new JButton("Filtrar");

        JPanel registro = new JPanel(new FlowLayout(FlowLayout.LEFT));
        for (JComponent c : new JComponent[]{new JLabel("Buscar producto:"), buscar, producto})
            registro.add(c);
        producto.setPreferredSize(new Dimension(300, producto.getPreferredSize().height));
        JPanel datos = new JPanel(new FlowLayout(FlowLayout.LEFT));
        for (JComponent c : new JComponent[]{tipo, new JLabel("Cantidad:"), cantidad,
                new JLabel("Motivo:"), motivo, registrar})
            datos.add(c);
        JPanel filtro = new JPanel(new FlowLayout(FlowLayout.LEFT));
        for (JComponent c : new JComponent[]{new JLabel("Desde:"), desde, new JLabel("Hasta:"), hasta, consultar,
                new JLabel("Ver:"), filtroTipo,
                new JLabel("(AJUSTE: escriba la cantidad real contada)")})
            filtro.add(c);
        JPanel arriba = new JPanel(new GridLayout(0, 1));
        arriba.add(registro);
        arriba.add(datos);
        arriba.add(filtro);

        Vistas.configurarTabla(tabla, true, 155, 240, 100, 85, 240);
        Vistas.aplicarRender(tabla, Vistas.renderColumna(Set.of(), Set.of(3), null));
        add(arriba, BorderLayout.NORTH);
        add(new JScrollPane(tabla), BorderLayout.CENTER);
        add(estado, BorderLayout.SOUTH);

        buscar.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { refrescar(); }
            public void removeUpdate(DocumentEvent e) { refrescar(); }
            public void changedUpdate(DocumentEvent e) { refrescar(); }
        });
        registrar.addActionListener(e -> registrar());
        consultar.addActionListener(e -> refrescar());
        filtroTipo.addActionListener(e -> refrescar());
        Vistas.alMostrar(this, this::refrescar);
    }

    private void refrescar() {
        try {
            producto.removeAllItems();
            productos.buscar(buscar.getText()).forEach(producto::addItem);
            modelo.setRowCount(0);
            String soloTipo = filtroTipo.getSelectedIndex() == 0 ? null : (String) filtroTipo.getSelectedItem();
            for (Movimiento m : servicio.listar(Fechas.leer(desde.getText()), Fechas.leer(hasta.getText()),
                    buscar.getText(), soloTipo))
                modelo.addRow(new Object[]{m.fecha(), m.producto(), m.tipo(), m.cantidad(), m.motivo()});
        } catch (RuntimeException e) {
            estado.setText(e.getMessage());
        }
    }

    private void registrar() {
        try {
            Producto p = (Producto) producto.getSelectedItem();
            if (p == null) throw new IllegalArgumentException("Elija un producto");
            TipoMovimiento t = (TipoMovimiento) tipo.getSelectedItem();
            int n = ProductoService.entero(cantidad.getText(), "Cantidad");
            if (JOptionPane.showConfirmDialog(this, t + " de " + n + " en " + p.nombre() + ". ¿Confirmar?",
                    "Revise", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            servicio.registrar(p.id(), t, n, motivo.getText());
            cantidad.setText("");
            motivo.setText("");
            refrescar();
            estado.setText("Registrado: " + p.nombre());
        } catch (RuntimeException e) {
            estado.setText(e.getMessage());
        }
    }
}