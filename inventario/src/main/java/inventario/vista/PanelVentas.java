package inventario.vista;

import inventario.modelo.LineaVenta;
import inventario.modelo.Producto;
import inventario.modelo.Recibo;
import inventario.servicio.ProductoService;
import inventario.servicio.VentaService;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.event.*;
import javax.swing.table.DefaultTableModel;

/** Panel del vendedor: nunca muestra costos. */
public class PanelVentas extends JPanel {
    private final ProductoService productos;
    private final VentaService ventas;
    private final JTextField buscar = new JTextField(20), cantidad = new JTextField("1", 4),
            recibido = new JTextField(8);
    private final JComboBox<String> metodo = new JComboBox<>(new String[]{"Efectivo", "Transferencia", "Tarjeta"});
    private final JLabel total = new JLabel(), estado = new JLabel(" ");
    private final DefaultTableModel modeloProductos = modelo("Código", "Producto", "Categoría", "Precio", "Quedan");
    private final DefaultTableModel modeloCarrito = modelo("Producto", "Cantidad", "Precio", "Subtotal");
    private final JTable tablaProductos = new JTable(modeloProductos), tablaCarrito = new JTable(modeloCarrito);
    private final List<LineaVenta> carrito = new ArrayList<>();
    private List<Producto> visibles = List.of();
    private boolean cajaAbierta;
    private Recibo ultimo; // última venta desde que se abrió el programa
    private final JButton botonCobrar = new JButton("Cobrar");

    public PanelVentas(ProductoService productos, VentaService ventas) {
        super(new BorderLayout(8, 8));
        this.productos = productos;
        this.ventas = ventas;

        JPanel arriba = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton agregar = new JButton("Agregar (Enter)");
        for (JComponent c : new JComponent[]{new JLabel("Buscar:"), buscar, new JLabel("Cantidad:"), cantidad, agregar})
            arriba.add(c);

        JPanel centro = new JPanel(new GridLayout(2, 1, 0, 8));
        centro.add(new JScrollPane(tablaProductos));
        centro.add(new JScrollPane(tablaCarrito));

        JButton menos = new JButton("-1"), mas = new JButton("+1"), quitar = new JButton("Quitar línea"),
                vaciar = new JButton("Vaciar"), verUltimo = new JButton("Último folio");
        JPanel edicion = new JPanel(new FlowLayout(FlowLayout.LEFT));
        for (JComponent c : new JComponent[]{menos, mas, quitar, vaciar, verUltimo})
            edicion.add(c);
        JPanel cobro = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        for (JComponent c : new JComponent[]{total, metodo, new JLabel("Recibido:"), recibido, botonCobrar})
            cobro.add(c);
        JPanel abajo = new JPanel(new GridLayout(0, 1));
        abajo.add(edicion);
        abajo.add(cobro);
        abajo.add(estado);

        add(arriba, BorderLayout.NORTH);
        add(centro, BorderLayout.CENTER);
        add(abajo, BorderLayout.SOUTH);

        tablaProductos.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tablaCarrito.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        agregar.addActionListener(e -> agregar());
        buscar.addActionListener(e -> agregar());
        cantidad.addActionListener(e -> agregar());
        tablaProductos.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) agregar();
            }
        });
        buscar.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { refrescar(); }
            public void removeUpdate(DocumentEvent e) { refrescar(); }
            public void changedUpdate(DocumentEvent e) { refrescar(); }
        });
        quitar.addActionListener(e -> {
            int f = tablaCarrito.getSelectedRow();
            if (f >= 0) { carrito.remove(f); mostrarCarrito(); }
        });
        vaciar.addActionListener(e -> vaciar());
        mas.addActionListener(e -> cambiarCantidad(true));
        menos.addActionListener(e -> cambiarCantidad(false));
        verUltimo.addActionListener(e -> mostrarUltimo());
        botonCobrar.addActionListener(e -> cobrar());
        recibido.addActionListener(e -> cobrar());
        metodo.addActionListener(e -> recibido.setEnabled(esEfectivo()));

        // Recarga los productos cada vez que se vuelve a esta pantalla
        addAncestorListener(new AncestorListener() {
            public void ancestorAdded(AncestorEvent e) {
                refrescar();
                revisarCarrito();
                buscar.requestFocusInWindow();
            }
            public void ancestorRemoved(AncestorEvent e) {}
            public void ancestorMoved(AncestorEvent e) {}
        });
        refrescar();
        mostrarCarrito();
    }

    public boolean hayVentaPendiente() { return !carrito.isEmpty(); }

    public void setCajaAbierta(boolean abierta) {
        cajaAbierta = abierta;
        botonCobrar.setEnabled(abierta);
        estado.setText(abierta ? " " : "Caja cerrada: ábrala para poder cobrar");
    }

    /** Tras pasar por el modo admin pueden haber cambiado precios o existencias. */
    private void revisarCarrito() {
        List<String> avisos = ventas.actualizar(carrito, productos.buscar(""));
        mostrarCarrito();
        if (!avisos.isEmpty()) avisar("Revise la venta. " + String.join("; ", avisos));
    }

    private void agregar() {
        if (visibles.isEmpty()) { avisar("No se encontró ningún producto"); return; }
        int f = Math.max(tablaProductos.getSelectedRow(), 0); // sin selección: el primero
        try {
            ventas.agregar(carrito, visibles.get(f), ProductoService.entero(cantidad.getText(), "Cantidad"));
            mostrarCarrito();
            cantidad.setText("1");
            buscar.setText("");
            buscar.requestFocusInWindow();
            estado.setText(" ");
        } catch (RuntimeException e) {
            avisar(e.getMessage());
        }
    }

    private void cobrar() {
        if (!cajaAbierta) { avisar("Caja cerrada: ábrala para poder cobrar"); return; }
        if (!botonCobrar.isEnabled()) return; // ya hay un cobro en curso
        botonCobrar.setEnabled(false);
        try {
            long suma = ventas.total(carrito);
            long vuelto = 0;
            if (esEfectivo() && !carrito.isEmpty())
                vuelto = ventas.cambio(suma, ProductoService.centavos(recibido.getText(), "Recibido"));
            if (!carrito.isEmpty() && JOptionPane.showConfirmDialog(this,
                    "¿Cobrar " + PanelProductos.dinero(suma) + "?", "Confirmar venta",
                    JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            String forma = (String) metodo.getSelectedItem();
            List<LineaVenta> vendidas = List.copyOf(carrito);
            long folio = ventas.cobrar(carrito, forma);
            ultimo = new Recibo(folio, forma, vendidas, suma, vuelto);
            carrito.clear();
            recibido.setText("");
            cantidad.setText("1");
            buscar.setText("");
            metodo.setSelectedIndex(0);
            mostrarCarrito();
            refrescar();
            estado.setText("Venta registrada. Folio " + folio);
            JOptionPane.showMessageDialog(this, "<html>Folio " + folio + "<br>Total: " + PanelProductos.dinero(suma)
                    + "<br><br><span style='font-size:32px'><b>Cambio: " + PanelProductos.dinero(vuelto)
                    + "</b></span></html>", "Venta registrada", JOptionPane.INFORMATION_MESSAGE);
            buscar.requestFocusInWindow();
        } catch (RuntimeException e) {
            refrescar();
            avisar(e.getMessage());
        } finally {
            botonCobrar.setEnabled(cajaAbierta);
        }
    }

    private void vaciar() {
        if (carrito.isEmpty() || JOptionPane.showConfirmDialog(this, "¿Borrar toda la venta?", "Vaciar",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        carrito.clear();
        mostrarCarrito();
        estado.setText(" ");
    }

    private void cambiarCantidad(boolean sumar) {
        int f = tablaCarrito.getSelectedRow();
        if (f < 0) { avisar("Seleccione una línea de la venta"); return; }
        try {
            if (sumar) ventas.sumarUno(carrito, f);
            else ventas.restarUno(carrito, f);
            mostrarCarrito();
            tablaCarrito.setRowSelectionInterval(f, f); // permite pulsar varias veces seguidas
            estado.setText(" ");
        } catch (RuntimeException e) {
            avisar(e.getMessage());
        }
    }

    private void mostrarUltimo() {
        if (ultimo == null) { avisar("Aún no hay ventas desde que se abrió el programa"); return; }
        DefaultTableModel detalle = modelo("Producto", "Cantidad", "Precio", "Subtotal");
        for (LineaVenta l : ultimo.lineas()) detalle.addRow(fila(l));
        JScrollPane lista = new JScrollPane(new JTable(detalle));
        lista.setPreferredSize(new Dimension(450, 200));
        String pie = ultimo.metodo() + "   Total: " + PanelProductos.dinero(ultimo.total())
                + "   Cambio: " + PanelProductos.dinero(ultimo.cambio());
        JOptionPane.showMessageDialog(this, new Object[]{lista, pie}, "Folio " + ultimo.folio(),
                JOptionPane.PLAIN_MESSAGE);
    }

    private static Object[] fila(LineaVenta l) {
        return new Object[]{l.producto().nombre(), l.cantidad(),
                PanelProductos.dinero(l.producto().precio()), PanelProductos.dinero(l.subtotal())};
    }

    private boolean esEfectivo() { return metodo.getSelectedIndex() == 0; }

    private void refrescar() {
        visibles = productos.buscar(buscar.getText());
        modeloProductos.setRowCount(0);
        for (Producto p : visibles)
            modeloProductos.addRow(new Object[]{p.codigo(), p.nombre(), p.categoria(),
                    PanelProductos.dinero(p.precio()), p.cantidad()});
    }

    private void mostrarCarrito() {
        modeloCarrito.setRowCount(0);
        for (LineaVenta l : carrito) modeloCarrito.addRow(fila(l));
        total.setText("TOTAL: " + PanelProductos.dinero(ventas.total(carrito)));
    }

    private void avisar(String mensaje) {
        estado.setText(mensaje);
        Toolkit.getDefaultToolkit().beep();
    }

    private static DefaultTableModel modelo(String... columnas) {
        return new DefaultTableModel(columnas, 0) {
            @Override public boolean isCellEditable(int f, int c) { return false; }
        };
    }
}