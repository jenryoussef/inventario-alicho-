package inventario.vista;

import inventario.modelo.Cliente;
import inventario.modelo.LineaVenta;
import inventario.modelo.Producto;
import inventario.modelo.Recibo;
import inventario.servicio.ClienteService;
import inventario.servicio.ProductoService;
import inventario.servicio.VentaService;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.*;
import javax.swing.table.DefaultTableModel;

/** Panel del vendedor: nunca muestra costos ni ganancias. */
public class PanelVentas extends JPanel {
    private final ProductoService productos;
    private final VentaService ventas;
    private final ClienteService clientes;
    private final JTextField buscar = new JTextField(20), cantidad = new JTextField("1", 4),
            recibido = new JTextField(8), buscarCliente = new JTextField(12);
    private final JComboBox<String> metodo =
            new JComboBox<>(new String[]{"Efectivo", "Transferencia", "Tarjeta", "Fiado"});
    private final JComboBox<Cliente> comboCliente = new JComboBox<>();
    private final JPanel panelCliente = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
    private final JLabel lblDeudaCliente = new JLabel(), lblDispCliente = new JLabel();
    private final JLabel total = new JLabel();
    private final DefaultTableModel modeloProductos = Vistas.modeloTipado(
            new Class<?>[]{String.class, String.class, String.class, Long.class, Integer.class},
            "Código", "Producto", "Categoría", "Precio venta", "Quedan");
    private final DefaultTableModel modeloCarrito = Vistas.modeloTipado(
            new Class<?>[]{String.class, Integer.class, Long.class, Long.class},
            "Producto", "Cantidad", "Precio", "Subtotal");
    private final JTable tablaProductos = new JTable(modeloProductos), tablaCarrito = new JTable(modeloCarrito);
    private final List<LineaVenta> carrito = new ArrayList<>();
    private List<Producto> visibles = List.of();
    private boolean cajaAbierta;
    private Recibo ultimo; // última venta desde que se abrió el programa
    private final JButton botonCobrar = Vistas.estiloDestacado(new JButton("Cobrar venta"));

    public PanelVentas(ProductoService productos, VentaService ventas, ClienteService clientes) {
        super(new BorderLayout(8, 8));
        this.productos = productos;
        this.ventas = ventas;
        this.clientes = clientes;
        setBorder(new EmptyBorder(6, 6, 6, 6));

        JPanel arriba = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        JButton agregar = Vistas.estiloPrincipal(new JButton("Agregar al carrito (Enter)"));
        agregar.setToolTipText("Agregar el producto seleccionado con la cantidad indicada");
        for (JComponent c : new JComponent[]{new JLabel("Buscar:"), buscar, new JLabel("Cantidad:"), cantidad, agregar})
            arriba.add(c);

        JPanel centro = new JPanel(new GridLayout(2, 1, 0, 10));
        centro.add(seccion("1. Catálogo", tablaProductos));
        centro.add(seccion("2. Carrito actual", tablaCarrito));

        JButton menos = new JButton("-1"), mas = new JButton("+1"),
                quitar = new JButton("Quitar producto"),
                vaciar = Vistas.estiloPeligro(new JButton("Vaciar carrito")),
                verUltimo = new JButton("Ver último recibo");
        menos.setToolTipText("Restar 1 unidad a la línea seleccionada");
        mas.setToolTipText("Sumar 1 unidad a la línea seleccionada");
        quitar.setToolTipText("Quitar la línea seleccionada del carrito");
        vaciar.setToolTipText("Quitar todos los productos del carrito actual (no anula ventas ya cobradas)");
        verUltimo.setToolTipText("Mostrar el resumen de la última venta registrada en esta sesión");

        JPanel edicion = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        edicion.add(menos);
        edicion.add(mas);
        edicion.add(quitar);
        edicion.add(Vistas.separadorVertical());
        edicion.add(vaciar);
        edicion.add(Vistas.separadorVertical());
        edicion.add(verUltimo);

        comboCliente.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i,
                    boolean s, boolean f) {
                String txt = v instanceof Cliente c ? c.nombre() : "";
                return super.getListCellRendererComponent(l, txt, i, s, f);
            }
        });
        comboCliente.setPreferredSize(new Dimension(210, comboCliente.getPreferredSize().height));
        JButton nuevoCliente = Vistas.estiloPrincipal(new JButton("+ Nuevo cliente"));
        nuevoCliente.setToolTipText("Registrar un nuevo cliente sin límite para poder fiarle de inmediato");
        lblDeudaCliente.setFont(lblDeudaCliente.getFont().deriveFont(Font.BOLD));
        lblDispCliente.setFont(lblDispCliente.getFont().deriveFont(Font.BOLD));
        for (JComponent c : new JComponent[]{new JLabel("Cliente:"), buscarCliente, comboCliente,
                nuevoCliente, lblDeudaCliente, lblDispCliente})
            panelCliente.add(c);
        panelCliente.setVisible(false);

        botonCobrar.setMargin(new Insets(7, 16, 7, 16));
        JPanel cobro = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        for (JComponent c : new JComponent[]{total, metodo, new JLabel("Recibido:"), recibido, botonCobrar})
            cobro.add(c);
        JPanel abajo = new JPanel();
        abajo.setLayout(new BoxLayout(abajo, BoxLayout.Y_AXIS));
        abajo.add(edicion);
        abajo.add(panelCliente);
        abajo.add(cobro);

        add(arriba, BorderLayout.NORTH);
        add(centro, BorderLayout.CENTER);
        add(abajo, BorderLayout.SOUTH);

        tablaProductos.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Vistas.configurarTabla(tablaProductos, true, 75, 300, 140, 105, 85);
        Vistas.aplicarRender(tablaProductos, Vistas.renderColumna(Set.of(3), Set.of(4),
                filaModelo -> visibles.get(filaModelo).cantidad() == 0 ? Vistas.AGOTADO : null));

        tablaCarrito.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Vistas.configurarTabla(tablaCarrito, false, 320, 90, 105, 115);
        Vistas.aplicarRender(tablaCarrito, Vistas.renderColumna(Set.of(2, 3), Set.of(1), null));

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
        buscarCliente.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { cargarClientes(null); }
            public void removeUpdate(DocumentEvent e) { cargarClientes(null); }
            public void changedUpdate(DocumentEvent e) { cargarClientes(null); }
        });
        comboCliente.addActionListener(e -> mostrarInfoCliente());
        nuevoCliente.addActionListener(e -> {
            Cliente creado = PanelFiados.abrirNuevoClienteVendedor(this, clientes);
            if (creado != null) {
                buscarCliente.setText("");
                cargarClientes(creado.id());
                Vistas.avisarExito("Cliente creado: " + creado.nombre());
            }
        });
        quitar.addActionListener(e -> {
            int f = tablaCarrito.getSelectedRow();
            if (f >= 0) { carrito.remove(f); mostrarCarrito(); }
            else Vistas.avisarInfo("Seleccione un producto del carrito");
        });
        vaciar.addActionListener(e -> vaciarCarrito());
        mas.addActionListener(e -> cambiarCantidad(true));
        menos.addActionListener(e -> cambiarCantidad(false));
        verUltimo.addActionListener(e -> mostrarUltimo());
        botonCobrar.addActionListener(e -> cobrar());
        recibido.addActionListener(e -> cobrar());
        metodo.addActionListener(e -> actualizarModoPago());

        // Recarga productos y clientes cada vez que se vuelve a esta pantalla
        addAncestorListener(new AncestorListener() {
            public void ancestorAdded(AncestorEvent e) {
                refrescar();
                revisarCarrito();
                Cliente sel = (Cliente) comboCliente.getSelectedItem();
                cargarClientes(sel != null ? sel.id() : null);
                buscar.requestFocusInWindow();
            }
            public void ancestorRemoved(AncestorEvent e) {}
            public void ancestorMoved(AncestorEvent e) {}
        });
        refrescar();
        cargarClientes(null);
        mostrarCarrito();
        actualizarModoPago();
    }

    private static JPanel seccion(String titulo, JTable tabla) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        JLabel l = new JLabel(titulo);
        l.setFont(l.getFont().deriveFont(Font.BOLD));
        p.add(l, BorderLayout.NORTH);
        p.add(new JScrollPane(tabla), BorderLayout.CENTER);
        return p;
    }

    public boolean hayVentaPendiente() { return !carrito.isEmpty(); }

    public void setCajaAbierta(boolean abierta) {
        cajaAbierta = abierta;
        botonCobrar.setEnabled(abierta);
    }

    /** Prepara la pantalla para registrar un fiado al cliente indicado. */
    public void prepararFiado(Cliente cliente) {
        buscarCliente.setText("");
        metodo.setSelectedItem("Fiado");
        cargarClientes(cliente.id());
        buscar.requestFocusInWindow();
        Vistas.avisarInfo("Cliente seleccionado para fiado: " + cliente.nombre());
    }

    private void actualizarModoPago() {
        boolean efectivo = esEfectivo();
        boolean fiado = esFiado();
        recibido.setEnabled(efectivo);
        if (!efectivo) recibido.setText("");
        panelCliente.setVisible(fiado);
        botonCobrar.setText(fiado ? "Registrar fiado" : "Cobrar venta");
        botonCobrar.setToolTipText(fiado
                ? "Registrar la venta a crédito para el cliente seleccionado"
                : "Finalizar y registrar la venta actual");
        if (fiado) {
            Cliente sel = (Cliente) comboCliente.getSelectedItem();
            cargarClientes(sel != null ? sel.id() : null);
        }
        revalidate();
        repaint();
    }

    private void cargarClientes(Long seleccionarId) {
        List<Cliente> lista = clientes.buscar(buscarCliente.getText());
        comboCliente.removeAllItems();
        int idx = 0;
        for (int i = 0; i < lista.size(); i++) {
            comboCliente.addItem(lista.get(i));
            if (seleccionarId != null && lista.get(i).id() == seleccionarId) idx = i;
        }
        if (!lista.isEmpty()) comboCliente.setSelectedIndex(idx);
        mostrarInfoCliente();
    }

    private void mostrarInfoCliente() {
        Cliente c = (Cliente) comboCliente.getSelectedItem();
        if (c == null) {
            lblDeudaCliente.setText("Sin clientes");
            lblDispCliente.setText("");
            lblDispCliente.setForeground(new Color(185, 28, 28));
            return;
        }
        lblDeudaCliente.setText("Deuda actual: " + Vistas.dinero(c.saldo()));
        if (c.sinLimite()) {
            lblDispCliente.setText("Disponible: Sin límite");
            lblDispCliente.setForeground(new Color(22, 101, 52));
        } else if (c.limiteCredito() == 0) {
            lblDispCliente.setText("No puede fiar (límite en 0)");
            lblDispCliente.setForeground(new Color(185, 28, 28));
        } else {
            long disp = c.disponible();
            lblDispCliente.setText("Disponible: " + Vistas.dinero(disp));
            lblDispCliente.setForeground(disp > 0 ? new Color(22, 101, 52) : new Color(185, 28, 28));
        }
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
        Producto elegido = visibles.get(tablaProductos.convertRowIndexToModel(f));
        try {
            ventas.agregar(carrito, elegido, ProductoService.entero(cantidad.getText(), "Cantidad"));
            mostrarCarrito();
            cantidad.setText("1");
            buscar.setText("");
            buscar.requestFocusInWindow();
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
            String forma = (String) metodo.getSelectedItem();
            boolean fiado = esFiado();
            Cliente clienteSel = fiado ? (Cliente) comboCliente.getSelectedItem() : null;
            if (fiado && !carrito.isEmpty() && clienteSel == null)
                throw new IllegalArgumentException("Seleccione un cliente para registrar el fiado");
            if (esEfectivo() && !carrito.isEmpty())
                vuelto = ventas.cambio(suma, ProductoService.centavos(recibido.getText(), "Recibido"));
            if (!carrito.isEmpty()) {
                String pregunta = fiado
                        ? "¿Registrar fiado de " + Vistas.dinero(suma) + " a " + clienteSel.nombre() + "?"
                        : "¿Cobrar " + Vistas.dinero(suma) + "?";
                if (JOptionPane.showConfirmDialog(this, pregunta,
                        fiado ? "Confirmar fiado" : "Confirmar venta",
                        JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            }
            List<LineaVenta> vendidas = List.copyOf(carrito);
            long folio = ventas.cobrar(carrito, forma, clienteSel != null ? clienteSel.id() : null);
            Long nuevoSaldo = null;
            String nombreCliente = "";
            if (fiado && clienteSel != null) {
                Cliente actualizado = clientes.buscarPorId(clienteSel.id());
                nombreCliente = clienteSel.nombre();
                nuevoSaldo = actualizado != null ? actualizado.saldo() : null;
            }
            ultimo = new Recibo(folio, forma, vendidas, suma, vuelto, nombreCliente, nuevoSaldo);
            carrito.clear();
            recibido.setText("");
            cantidad.setText("1");
            buscar.setText("");
            metodo.setSelectedIndex(0);
            actualizarModoPago();
            mostrarCarrito();
            refrescar();
            cargarClientes(clienteSel != null ? clienteSel.id() : null);
            Vistas.avisarExito((fiado ? "Fiado registrado. Folio " : "Venta registrada. Folio ") + folio);
            if (fiado) {
                JOptionPane.showMessageDialog(this,
                        "<html>Folio " + folio
                                + "<br>Cliente: <b>" + nombreCliente + "</b>"
                                + "<br>Total fiado: " + Vistas.dinero(suma)
                                + (nuevoSaldo != null
                                        ? "<br><br><span style='font-size:26px'><b>Nuevo saldo: "
                                                + Vistas.dinero(nuevoSaldo) + "</b></span>"
                                        : "")
                                + "</html>",
                        "Fiado registrado", JOptionPane.INFORMATION_MESSAGE);
            } else {
                JOptionPane.showMessageDialog(this, "<html>Folio " + folio + "<br>Total: " + Vistas.dinero(suma)
                        + "<br><br><span style='font-size:32px'><b>Cambio: " + Vistas.dinero(vuelto)
                        + "</b></span></html>", "Venta registrada", JOptionPane.INFORMATION_MESSAGE);
            }
            buscar.requestFocusInWindow();
        } catch (RuntimeException e) {
            refrescar();
            if (esFiado()) {
                Cliente sel = (Cliente) comboCliente.getSelectedItem();
                cargarClientes(sel != null ? sel.id() : null);
            }
            avisar(e.getMessage());
        } finally {
            botonCobrar.setEnabled(cajaAbierta);
        }
    }

    private void vaciarCarrito() {
        if (carrito.isEmpty() || JOptionPane.showConfirmDialog(this, "¿Vaciar todos los productos del carrito?",
                "Vaciar carrito", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        carrito.clear();
        mostrarCarrito();
        Vistas.avisarInfo("Carrito vaciado");
    }

    private void cambiarCantidad(boolean sumar) {
        int f = tablaCarrito.getSelectedRow();
        if (f < 0) { avisar("Seleccione una línea de la venta"); return; }
        try {
            if (sumar) ventas.sumarUno(carrito, f);
            else ventas.restarUno(carrito, f);
            mostrarCarrito();
            tablaCarrito.setRowSelectionInterval(f, f); // permite pulsar varias veces seguidas
        } catch (RuntimeException e) {
            avisar(e.getMessage());
        }
    }

    private void mostrarUltimo() {
        if (ultimo == null) { avisar("Aún no hay ventas desde que se abrió el programa"); return; }
        DefaultTableModel detalle = Vistas.modeloTipado(
                new Class<?>[]{String.class, Integer.class, Long.class, Long.class},
                "Producto", "Cantidad", "Precio", "Subtotal");
        for (LineaVenta l : ultimo.lineas()) detalle.addRow(fila(l));
        JTable tDetalle = new JTable(detalle);
        Vistas.configurarTabla(tDetalle, false, 220, 75, 90, 95);
        Vistas.aplicarRender(tDetalle, Vistas.renderColumna(Set.of(2, 3), Set.of(1), null));
        JScrollPane lista = new JScrollPane(tDetalle);
        lista.setPreferredSize(new Dimension(480, 220));
        String pie = "Fiado".equals(ultimo.metodo())
                ? "Fiado   Cliente: " + ultimo.cliente()
                        + "   Total: " + Vistas.dinero(ultimo.total())
                        + (ultimo.nuevoSaldo() != null
                                ? "   Nuevo saldo: " + Vistas.dinero(ultimo.nuevoSaldo()) : "")
                : ultimo.metodo() + "   Total: " + Vistas.dinero(ultimo.total())
                        + "   Cambio: " + Vistas.dinero(ultimo.cambio());
        JOptionPane.showMessageDialog(this, new Object[]{lista, pie}, "Folio " + ultimo.folio(),
                JOptionPane.PLAIN_MESSAGE);
    }

    private static Object[] fila(LineaVenta l) {
        return new Object[]{l.producto().nombre(), l.cantidad(),
                l.producto().precio(), l.subtotal()};
    }

    private boolean esEfectivo() { return "Efectivo".equals(metodo.getSelectedItem()); }

    private boolean esFiado() { return "Fiado".equals(metodo.getSelectedItem()); }

    private void refrescar() {
        visibles = productos.buscar(buscar.getText());
        modeloProductos.setRowCount(0);
        for (Producto p : visibles)
            modeloProductos.addRow(new Object[]{p.codigo(), p.nombre(), p.categoria(),
                    p.precio(), p.cantidad()});
    }

    private void mostrarCarrito() {
        modeloCarrito.setRowCount(0);
        for (LineaVenta l : carrito) modeloCarrito.addRow(fila(l));
        total.setText("TOTAL: " + Vistas.dinero(ventas.total(carrito)));
    }

    private void avisar(String mensaje) {
        Vistas.avisarError(mensaje);
    }
}
