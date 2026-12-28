package inventario.vista;

import inventario.modelo.*;
import inventario.servicio.AbonoService;
import inventario.servicio.ClienteService;
import inventario.servicio.ProductoService;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/** Módulo de fiados. En modo vendedor nunca muestra costos ni ganancias. */
public class PanelFiados extends JPanel {
    private static final Color ANULADO_FONDO = new Color(236, 236, 236);
    private static final Color ANULADO_TEXTO = new Color(115, 115, 115);

    private final ClienteService clientes;
    private final AbonoService abonos;
    private final BooleanSupplier hayCajaAbierta;
    private final Consumer<Cliente> alFiarCliente;
    private final boolean esAdmin;
    private Boolean cajaAbiertaLocal;

    private final JTextField buscar = new JTextField(22);
    private final JCheckBox soloDeuda = new JCheckBox("Solo con deuda");
    private final JCheckBox verInactivos = new JCheckBox("Ver desactivados");
    private final JLabel avisoCaja = new JLabel(" ");
    private final JLabel lblTotalCobrar = new JLabel();
    private final JLabel lblClientesDeuda = new JLabel();

    private final DefaultTableModel modelo = Vistas.modeloTipado(
            new Class<?>[]{String.class, String.class, Long.class, Long.class, Long.class, String.class, String.class},
            "Cliente", "Teléfono", "Saldo", "Límite", "Disponible", "Debe desde", "Último abono");
    private final JTable tabla = new JTable(modelo);
    private List<Cliente> visibles = List.of();

    private JButton btnEditar, btnFiar, btnSaldoInicial, btnAbono, btnDevolucion, btnIncobrable, btnAlternar;

    public PanelFiados(ClienteService clientes, AbonoService abonos,
                       BooleanSupplier hayCajaAbierta, Consumer<Cliente> alFiarCliente, boolean esAdmin) {
        super(new BorderLayout(8, 8));
        this.clientes = clientes;
        this.abonos = abonos;
        this.hayCajaAbierta = hayCajaAbierta;
        this.alFiarCliente = alFiarCliente;
        this.esAdmin = esAdmin;
        setBorder(new EmptyBorder(6, 6, 6, 6));

        JPanel arriba = new JPanel();
        arriba.setLayout(new BoxLayout(arriba, BoxLayout.Y_AXIS));

        if (esAdmin) {
            JPanel resumen = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 4));
            lblTotalCobrar.setFont(lblTotalCobrar.getFont().deriveFont(Font.BOLD));
            lblClientesDeuda.setFont(lblClientesDeuda.getFont().deriveFont(Font.BOLD));
            resumen.add(lblTotalCobrar);
            resumen.add(lblClientesDeuda);
            arriba.add(resumen);
        }

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        JButton btnNuevo = Vistas.estiloPrincipal(botonGrande("+ Nuevo cliente"));
        btnNuevo.setToolTipText("Registrar un nuevo cliente para poder fiarle");

        btnFiar = botonGrande("Fiar a este cliente");
        btnFiar.setToolTipText("Ir a Ventas con este cliente seleccionado para registrar un fiado");

        btnAbono = Vistas.estiloDestacado(botonGrande("Cobrar abono"));
        btnAbono.setToolTipText("Registrar un pago del cliente para bajar su deuda");

        JButton btnEstado = botonGrande("Ver cuenta y productos");
        btnEstado.setToolTipText("Ver historial de fiados, abonos, productos llevados y anular movimientos");

        // Grupo 1: Acciones del cliente
        botones.add(btnNuevo);
        if (esAdmin) {
            btnEditar = botonGrande("Editar datos");
            btnEditar.setToolTipText("Cambiar nombre, teléfono, notas o límite de crédito del cliente");
            btnAlternar = Vistas.estiloPeligro(botonGrande("Desactivar cliente"));
            btnAlternar.setToolTipText("Desactivar este cliente sin borrar su historial (solo si no debe nada)");
            botones.add(btnEditar);
            botones.add(btnAlternar);
        }

        botones.add(Vistas.separadorVertical());

        // Grupo 2: Acciones de crédito y deuda
        botones.add(btnFiar);
        botones.add(btnAbono);
        botones.add(btnEstado);

        if (esAdmin) {
            botones.add(Vistas.separadorVertical());

            btnSaldoInicial = botonGrande("Cargar deuda previa");
            btnSaldoInicial.setToolTipText(
                    "Anotar lo que el cliente ya debía antes de usar el sistema; no mueve caja ni stock");
            btnDevolucion = botonGrande("Devolver productos");
            btnDevolucion.setToolTipText(
                    "Devolver artículos de un fiado: rebaja la deuda y repone el inventario");
            btnIncobrable = Vistas.estiloPeligro(botonGrande("Dar por perdida"));
            btnIncobrable.setToolTipText("Cancelar una deuda incobrable; no ingresa dinero a caja");

            botones.add(btnSaldoInicial);
            botones.add(btnDevolucion);
            botones.add(btnIncobrable);

            btnEditar.addActionListener(e -> editarSeleccionado());
            btnSaldoInicial.addActionListener(e -> ajustarSeleccionado(true));
            btnDevolucion.addActionListener(e -> devolverSeleccionado());
            btnIncobrable.addActionListener(e -> ajustarSeleccionado(false));
            btnAlternar.addActionListener(e -> alternarEstadoCliente());
        }
        arriba.add(botones);

        JPanel filtros = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        filtros.add(new JLabel("Buscar:"));
        filtros.add(buscar);
        if (esAdmin) {
            filtros.add(soloDeuda);
            filtros.add(verInactivos);
        } else {
            avisoCaja.setForeground(new Color(180, 83, 9));
            filtros.add(avisoCaja);
        }
        arriba.add(filtros);

        add(arriba, BorderLayout.NORTH);
        add(new JScrollPane(tabla), BorderLayout.CENTER);

        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Vistas.configurarTabla(tabla, true, 220, 120, 105, 110, 110, 150, 150);
        Vistas.aplicarRender(tabla, renderClientes());

        btnNuevo.addActionListener(e -> {
            if (esAdmin) abrirFormularioAdmin(null);
            else {
                Cliente creado = abrirNuevoClienteVendedor(this, clientes);
                if (creado != null) {
                    refrescar();
                    Vistas.avisarExito("Cliente registrado: " + creado.nombre());
                }
            }
        });
        btnFiar.addActionListener(e -> fiarSeleccionado());
        btnAbono.addActionListener(e -> abonarSeleccionado());
        btnEstado.addActionListener(e -> estadoCuentaSeleccionado());
        soloDeuda.addActionListener(e -> refrescar());
        verInactivos.addActionListener(e -> {
            boolean inactivos = verInactivos.isSelected();
            btnAlternar.setText(inactivos ? "Reactivar cliente" : "Desactivar cliente");
            btnAlternar.setToolTipText(inactivos
                    ? "Volver a activar este cliente para poder venderle fiado"
                    : "Desactivar este cliente sin borrar su historial (solo si no debe nada)");
            if (inactivos) Vistas.estiloPositivo(btnAlternar);
            else Vistas.estiloPeligro(btnAlternar);
            btnEditar.setEnabled(!inactivos);
            btnFiar.setEnabled(!inactivos);
            btnSaldoInicial.setEnabled(!inactivos);
            btnAbono.setEnabled(!inactivos);
            btnDevolucion.setEnabled(!inactivos);
            btnIncobrable.setEnabled(!inactivos);
            refrescar();
        });
        buscar.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { refrescar(); }
            public void removeUpdate(DocumentEvent e) { refrescar(); }
            public void changedUpdate(DocumentEvent e) { refrescar(); }
        });
        tabla.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) estadoCuentaSeleccionado();
            }
        });
        Vistas.alMostrar(this, this::refrescar);
        actualizarAvisoCaja();
        refrescar();
    }

    public void setCajaAbierta(boolean abierta) {
        cajaAbiertaLocal = abierta;
        actualizarAvisoCaja();
    }

    private boolean cajaAbierta() {
        return cajaAbiertaLocal != null ? cajaAbiertaLocal : hayCajaAbierta.getAsBoolean();
    }

    private void actualizarAvisoCaja() {
        if (esAdmin) return;
        boolean abierta = cajaAbierta();
        avisoCaja.setText(abierta
                ? " "
                : "Caja cerrada: solo se permiten abonos por Transferencia o Tarjeta");
    }

    private static JButton botonGrande(String texto) {
        JButton b = new JButton(texto);
        b.setMargin(new Insets(6, 11, 6, 11));
        return b;
    }

    private DefaultTableCellRenderer renderClientes() {
        return new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                    boolean foco, int fila, int col) {
                super.getTableCellRendererComponent(t, v, sel, foco, fila, col);
                int colMod = t.convertColumnIndexToModel(col);
                int filaMod = t.convertRowIndexToModel(fila);
                if (colMod == 2) {
                    setHorizontalAlignment(SwingConstants.RIGHT);
                    setText(v instanceof Number n ? Vistas.dinero(n.longValue()) : "");
                } else if (colMod == 3 || colMod == 4) {
                    setHorizontalAlignment(SwingConstants.RIGHT);
                    setText(v == null ? "Sin límite" : Vistas.dinero(((Number) v).longValue()));
                } else {
                    setHorizontalAlignment(SwingConstants.LEFT);
                }
                if (!sel) {
                    Cliente c = visibles.get(filaMod);
                    if (c.saldo() > 0 && c.limiteCredito() != null && c.saldo() > c.limiteCredito()) {
                        setBackground(Vistas.AGOTADO);
                        setForeground(Color.BLACK);
                    } else if (c.saldo() > 0 && c.limiteCredito() != null
                            && c.limiteCredito() > 0 && c.saldo() == c.limiteCredito()) {
                        setBackground(Vistas.STOCK_BAJO);
                        setForeground(Color.BLACK);
                    } else {
                        setBackground(t.getBackground());
                        setForeground(t.getForeground());
                    }
                }
                return this;
            }
        };
    }

    private Cliente seleccionado() {
        int f = tabla.getSelectedRow();
        if (f < 0) return null;
        return visibles.get(tabla.convertRowIndexToModel(f));
    }

    private void refrescar() {
        boolean inactivos = esAdmin && verInactivos.isSelected();
        List<Cliente> lista = inactivos
                ? clientes.buscarInactivos(buscar.getText()) : clientes.buscar(buscar.getText());
        visibles = (esAdmin && soloDeuda.isSelected())
                ? lista.stream().filter(c -> c.saldo() > 0).toList() : lista;

        modelo.setRowCount(0);
        for (Cliente c : visibles) {
            modelo.addRow(new Object[]{c.nombre(), c.telefono(), c.saldo(),
                    c.limiteCredito(), c.disponible(), c.debeDesde(), c.ultimoAbono()});
        }

        if (esAdmin) {
            List<Cliente> activos = clientes.buscar("");
            long totalCobrar = activos.stream().mapToLong(Cliente::saldo).sum();
            long conDeuda = activos.stream().filter(c -> c.saldo() > 0).count();
            lblTotalCobrar.setText("Total por cobrar: " + Vistas.dinero(totalCobrar));
            lblClientesDeuda.setText("Clientes con deuda: " + conDeuda);
        }
        actualizarAvisoCaja();
    }

    private void fiarSeleccionado() {
        Cliente c = seleccionado();
        if (c == null) {
            Vistas.avisarInfo("Seleccione un cliente de la tabla");
            return;
        }
        if (c.limiteCredito() != null && c.limiteCredito() == 0) {
            Vistas.avisarError(c.nombre() + " tiene el crédito bloqueado (límite en 0)");
            return;
        }
        if (alFiarCliente != null) alFiarCliente.accept(c);
    }

    /** Reutilizable desde PanelVentas: todo cliente creado por el vendedor nace sin límite (NULL). */
    static Cliente abrirNuevoClienteVendedor(Component padre, ClienteService clientes) {
        Window dueño = SwingUtilities.getWindowAncestor(padre);
        JDialog dialogo = new JDialog(dueño, "Nuevo cliente", Dialog.ModalityType.APPLICATION_MODAL);

        JTextField nombre = new JTextField(22);
        JTextField telefono = new JTextField(22);
        JTextField notas = new JTextField(22);
        JLabel nota = new JLabel(
                "<html><i>Se creará sin límite de crédito. El dueño puede fijar uno luego si lo desea.</i></html>");
        nota.setForeground(new Color(90, 95, 105));

        JPanel form = new JPanel(new GridLayout(0, 1, 0, 4));
        form.setBorder(new EmptyBorder(12, 14, 6, 14));
        form.add(new JLabel("Nombre"));
        form.add(nombre);
        form.add(new JLabel("Teléfono (opcional)"));
        form.add(telefono);
        form.add(new JLabel("Notas (opcional)"));
        form.add(notas);
        form.add(Box.createVerticalStrut(4));
        form.add(nota);

        JLabel error = new JLabel(" ");
        error.setForeground(new Color(185, 28, 28));
        error.setBorder(new EmptyBorder(0, 14, 4, 14));

        JButton cancelar = new JButton("Cancelar");
        JButton guardar = Vistas.estiloPrincipal(new JButton("Guardar cliente"));
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        pie.add(cancelar);
        pie.add(guardar);

        JPanel inferior = new JPanel(new BorderLayout());
        inferior.add(error, BorderLayout.NORTH);
        inferior.add(pie, BorderLayout.SOUTH);

        Cliente[] creado = {null};
        dialogo.setLayout(new BorderLayout());
        dialogo.add(form, BorderLayout.CENTER);
        dialogo.add(inferior, BorderLayout.SOUTH);
        dialogo.getRootPane().setDefaultButton(guardar);
        cerrarConEscape(dialogo);

        cancelar.addActionListener(e -> dialogo.dispose());
        guardar.addActionListener(e -> {
            try {
                long id = clientes.crearComoVendedor(nombre.getText(), telefono.getText(), notas.getText());
                creado[0] = clientes.buscarPorId(id);
                dialogo.dispose();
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
        return creado[0];
    }

    private void editarSeleccionado() {
        Cliente c = seleccionado();
        if (c == null) { Vistas.avisarInfo("Seleccione un cliente de la tabla"); return; }
        abrirFormularioAdmin(c);
    }

    private void abrirFormularioAdmin(Cliente existente) {
        boolean esEdicion = existente != null;
        Window dueño = SwingUtilities.getWindowAncestor(this);
        JDialog dialogo = new JDialog(dueño, esEdicion ? "Editar datos del cliente" : "Nuevo cliente",
                Dialog.ModalityType.APPLICATION_MODAL);

        JTextField nombre = new JTextField(22);
        JTextField telefono = new JTextField(22);
        JTextField notas = new JTextField(22);
        JTextField limite = new JTextField(12);
        JCheckBox sinLimite = new JCheckBox("Sin límite de crédito");

        if (esEdicion) {
            nombre.setText(existente.nombre());
            telefono.setText(existente.telefono());
            notas.setText(existente.notas());
            if (existente.sinLimite()) {
                sinLimite.setSelected(true);
                limite.setEnabled(false);
            } else {
                limite.setText(Vistas.dinero(existente.limiteCredito()));
            }
        } else {
            // Por defecto, todo cliente nuevo nace sin límite de crédito (NULL)
            sinLimite.setSelected(true);
            limite.setEnabled(false);
        }
        sinLimite.addActionListener(e -> limite.setEnabled(!sinLimite.isSelected()));

        JPanel filaLimite = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        filaLimite.add(limite);
        filaLimite.add(Box.createHorizontalStrut(10));
        filaLimite.add(sinLimite);

        JPanel form = new JPanel(new GridLayout(0, 1, 0, 4));
        form.setBorder(new EmptyBorder(12, 14, 6, 14));
        form.add(new JLabel("Nombre"));
        form.add(nombre);
        form.add(new JLabel("Teléfono (opcional)"));
        form.add(telefono);
        form.add(new JLabel("Notas (opcional)"));
        form.add(notas);
        form.add(new JLabel("Límite de crédito (desmarque para fijar tope; 0 = bloquear fiados)"));
        form.add(filaLimite);

        JLabel error = new JLabel(" ");
        error.setForeground(new Color(185, 28, 28));
        error.setBorder(new EmptyBorder(0, 14, 4, 14));

        JButton cancelar = new JButton("Cancelar");
        JButton guardar = Vistas.estiloPrincipal(new JButton(esEdicion ? "Guardar cambios" : "Guardar cliente"));
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        pie.add(cancelar);
        pie.add(guardar);

        JPanel inferior = new JPanel(new BorderLayout());
        inferior.add(error, BorderLayout.NORTH);
        inferior.add(pie, BorderLayout.SOUTH);

        dialogo.setLayout(new BorderLayout());
        dialogo.add(form, BorderLayout.CENTER);
        dialogo.add(inferior, BorderLayout.SOUTH);
        dialogo.getRootPane().setDefaultButton(guardar);
        cerrarConEscape(dialogo);

        cancelar.addActionListener(e -> dialogo.dispose());
        guardar.addActionListener(e -> {
            try {
                Long lim = sinLimite.isSelected() ? null
                        : ProductoService.centavos(limite.getText(), "Límite de crédito");
                long id = esEdicion ? existente.id() : 0;
                clientes.guardarComoAdmin(id, nombre.getText(), telefono.getText(), notas.getText(), lim);
                dialogo.dispose();
                refrescar();
                Vistas.avisarExito("Cliente guardado: " + nombre.getText().trim());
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

    private void alternarEstadoCliente() {
        Cliente c = seleccionado();
        if (c == null) { Vistas.avisarInfo("Seleccione un cliente de la tabla"); return; }
        boolean reactivar = verInactivos.isSelected();
        String accion = reactivar ? "Reactivar" : "Desactivar";
        if (JOptionPane.showConfirmDialog(this, "¿" + accion + " a " + c.nombre() + "?",
                "Confirmar", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            if (reactivar) clientes.reactivar(c);
            else clientes.desactivar(c.id());
            refrescar();
            Vistas.avisarExito((reactivar ? "Cliente reactivado: " : "Cliente desactivado: ") + c.nombre());
        } catch (RuntimeException e) {
            Vistas.avisarError(e.getMessage());
        }
    }

    private void abonarSeleccionado() {
        Cliente c = seleccionado();
        if (c == null) { Vistas.avisarInfo("Seleccione un cliente de la tabla"); return; }
        if (c.saldo() <= 0) {
            Vistas.avisarInfo(c.nombre() + " no tiene deuda pendiente");
            return;
        }
        boolean abierta = cajaAbierta();
        Window dueño = SwingUtilities.getWindowAncestor(this);
        JDialog dialogo = new JDialog(dueño, "Cobrar abono - " + c.nombre(),
                Dialog.ModalityType.APPLICATION_MODAL);

        JComboBox<String> metodo = new JComboBox<>(abierta
                ? new String[]{"Efectivo", "Transferencia", "Tarjeta"}
                : new String[]{"Transferencia", "Tarjeta"});
        JTextField monto = new JTextField(14);
        JTextField recibido = new JTextField(14);
        JTextField nota = new JTextField(20);
        recibido.setEnabled(abierta);

        metodo.addActionListener(e -> recibido.setEnabled("Efectivo".equals(metodo.getSelectedItem())));

        JPanel form = new JPanel(new GridLayout(0, 1, 0, 4));
        form.setBorder(new EmptyBorder(12, 14, 6, 14));
        JLabel info = new JLabel("Saldo actual de " + c.nombre() + ": " + Vistas.dinero(c.saldo()));
        info.setFont(info.getFont().deriveFont(Font.BOLD));
        form.add(info);
        if (!abierta) {
            JLabel aviso = new JLabel(
                    "<html><i>Caja cerrada: para cobrar abonos en Efectivo, abra la caja primero.</i></html>");
            aviso.setForeground(new Color(180, 83, 9));
            form.add(aviso);
        }
        form.add(Box.createVerticalStrut(4));
        form.add(new JLabel("Método de pago"));
        form.add(metodo);
        form.add(new JLabel("Monto del abono"));
        form.add(monto);
        form.add(new JLabel("Efectivo recibido (solo si es Efectivo)"));
        form.add(recibido);
        form.add(new JLabel("Nota (opcional)"));
        form.add(nota);

        JLabel error = new JLabel(" ");
        error.setForeground(new Color(185, 28, 28));
        error.setBorder(new EmptyBorder(0, 14, 4, 14));

        JButton cancelar = new JButton("Cancelar");
        JButton guardar = Vistas.estiloDestacado(new JButton("Cobrar abono"));
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        pie.add(cancelar);
        pie.add(guardar);

        JPanel inferior = new JPanel(new BorderLayout());
        inferior.add(error, BorderLayout.NORTH);
        inferior.add(pie, BorderLayout.SOUTH);

        dialogo.setLayout(new BorderLayout());
        dialogo.add(form, BorderLayout.CENTER);
        dialogo.add(inferior, BorderLayout.SOUTH);
        dialogo.getRootPane().setDefaultButton(guardar);
        cerrarConEscape(dialogo);

        cancelar.addActionListener(e -> dialogo.dispose());
        guardar.addActionListener(e -> {
            try {
                String met = (String) metodo.getSelectedItem();
                long m = ProductoService.centavos(monto.getText(), "Monto");
                if (m <= 0) throw new IllegalArgumentException("El monto debe ser mayor que cero");
                long cambio = 0;
                if ("Efectivo".equals(met))
                    cambio = abonos.cambio(m, ProductoService.centavos(recibido.getText(), "Recibido"));
                if (JOptionPane.showConfirmDialog(dialogo,
                        "¿Registrar abono de " + Vistas.dinero(m) + " (" + met + ") a " + c.nombre() + "?",
                        "Confirmar abono", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION)
                    return;
                abonos.registrar(c.id(), m, met, nota.getText());
                Cliente actualizado = clientes.buscarPorId(c.id());
                long nuevoSaldo = actualizado != null ? actualizado.saldo() : 0;
                dialogo.dispose();
                refrescar();
                Vistas.avisarExito("Abono registrado: " + c.nombre()
                        + " (nuevo saldo: " + Vistas.dinero(nuevoSaldo) + ")");
                String html = "<html>Abono registrado a <b>" + c.nombre() + "</b><br>"
                        + "Monto: " + Vistas.dinero(m) + " (" + met + ")<br>"
                        + "Nuevo saldo: <b>" + Vistas.dinero(nuevoSaldo) + "</b>"
                        + ("Efectivo".equals(met)
                                ? "<br><br><span style='font-size:28px'><b>Cambio: "
                                        + Vistas.dinero(cambio) + "</b></span>"
                                : "")
                        + "</html>";
                JOptionPane.showMessageDialog(this, html, "Abono registrado", JOptionPane.INFORMATION_MESSAGE);
            } catch (RuntimeException ex) {
                error.setText(ex.getMessage());
                Toolkit.getDefaultToolkit().beep();
            }
        });

        dialogo.pack();
        dialogo.setResizable(false);
        dialogo.setLocationRelativeTo(dueño);
        monto.requestFocusInWindow();
        dialogo.setVisible(true);
    }

    private void ajustarSeleccionado(boolean esInicial) {
        Cliente c = seleccionado();
        if (c == null) { Vistas.avisarInfo("Seleccione un cliente de la tabla"); return; }
        if (!esInicial && c.saldo() <= 0) {
            Vistas.avisarInfo(c.nombre() + " no tiene deuda pendiente para dar por perdida");
            return;
        }
        Window dueño = SwingUtilities.getWindowAncestor(this);
        String titulo = esInicial ? "Cargar deuda previa - " + c.nombre() : "Dar por perdida - " + c.nombre();
        JDialog dialogo = new JDialog(dueño, titulo, Dialog.ModalityType.APPLICATION_MODAL);

        JTextField monto = new JTextField(14);
        JTextField motivo = new JTextField(22);

        JPanel form = new JPanel(new GridLayout(0, 1, 0, 4));
        form.setBorder(new EmptyBorder(12, 14, 6, 14));
        JLabel info = new JLabel("Cliente: " + c.nombre() + "  |  Saldo actual: " + Vistas.dinero(c.saldo()));
        info.setFont(info.getFont().deriveFont(Font.BOLD));
        form.add(info);
        JLabel nota = new JLabel("<html><i>No mueve la caja ni el inventario.</i></html>");
        nota.setForeground(new Color(90, 95, 105));
        form.add(nota);
        form.add(Box.createVerticalStrut(4));
        form.add(new JLabel("Monto"));
        form.add(monto);
        form.add(new JLabel("Motivo (obligatorio)"));
        form.add(motivo);

        JLabel error = new JLabel(" ");
        error.setForeground(new Color(185, 28, 28));
        error.setBorder(new EmptyBorder(0, 14, 4, 14));

        JButton cancelar = new JButton("Cancelar");
        JButton registrar = esInicial
                ? Vistas.estiloPrincipal(new JButton("Cargar deuda previa"))
                : Vistas.estiloPeligro(new JButton("Dar por perdida"));
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        pie.add(cancelar);
        pie.add(registrar);

        JPanel inferior = new JPanel(new BorderLayout());
        inferior.add(error, BorderLayout.NORTH);
        inferior.add(pie, BorderLayout.SOUTH);

        dialogo.setLayout(new BorderLayout());
        dialogo.add(form, BorderLayout.CENTER);
        dialogo.add(inferior, BorderLayout.SOUTH);
        dialogo.getRootPane().setDefaultButton(registrar);
        cerrarConEscape(dialogo);

        cancelar.addActionListener(e -> dialogo.dispose());
        registrar.addActionListener(e -> {
            try {
                long m = ProductoService.centavos(monto.getText(), "Monto");
                String msg = esInicial
                        ? "¿Cargar deuda previa de " + Vistas.dinero(m) + " a " + c.nombre() + "?"
                        : "¿Dar por perdida la deuda de " + Vistas.dinero(m) + " de " + c.nombre() + "?";
                if (JOptionPane.showConfirmDialog(dialogo, msg, "Confirmar",
                        JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
                if (esInicial) clientes.registrarSaldoInicial(c.id(), m, motivo.getText());
                else clientes.registrarIncobrable(c.id(), m, motivo.getText());
                dialogo.dispose();
                refrescar();
                Vistas.avisarExito((esInicial ? "Deuda previa cargada: " : "Deuda dada por perdida: ")
                        + c.nombre());
            } catch (RuntimeException ex) {
                error.setText(ex.getMessage());
                Toolkit.getDefaultToolkit().beep();
            }
        });

        dialogo.pack();
        dialogo.setResizable(false);
        dialogo.setLocationRelativeTo(dueño);
        monto.requestFocusInWindow();
        dialogo.setVisible(true);
    }

    private void devolverSeleccionado() {
        Cliente c = seleccionado();
        if (c == null) { Vistas.avisarInfo("Seleccione un cliente de la tabla"); return; }
        List<VentaResumen> ventas = clientes.ventasFiadasRetornables(c.id());
        if (ventas.isEmpty()) {
            Vistas.avisarInfo(c.nombre() + " no tiene ventas fiadas con unidades disponibles para devolver");
            return;
        }
        Window dueño = SwingUtilities.getWindowAncestor(this);
        JDialog dialogo = new JDialog(dueño, "Devolver productos - " + c.nombre(),
                Dialog.ModalityType.APPLICATION_MODAL);

        JComboBox<VentaResumen> comboVentas = new JComboBox<>(ventas.toArray(VentaResumen[]::new));
        comboVentas.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i,
                    boolean s, boolean f) {
                String txt = v instanceof VentaResumen vr
                        ? "Folio " + vr.folio() + "  |  " + vr.fecha() + "  |  Neto: " + Vistas.dinero(vr.total())
                        : "";
                return super.getListCellRendererComponent(l, txt, i, s, f);
            }
        });

        DefaultTableModel modLineas = new DefaultTableModel(
                new String[]{"Producto", "Vendida", "Ya devuelta", "Disponible", "Precio", "Devolver"}, 0) {
            @Override public boolean isCellEditable(int f, int col) { return col == 5; }
            @Override public Class<?> getColumnClass(int col) {
                return switch (col) {
                    case 1, 2, 3 -> Integer.class;
                    case 4 -> Long.class;
                    default -> String.class;
                };
            }
        };
        JTable tLineas = new JTable(modLineas);
        tLineas.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        Vistas.configurarTabla(tLineas, false, 240, 80, 95, 85, 95, 90);
        Vistas.aplicarRender(tLineas, Vistas.renderColumna(Set.of(4), Set.of(1, 2, 3, 5), null));

        List<LineaDevolucion> lineasActuales = new ArrayList<>();
        JLabel lblTotal = new JLabel("Total a devolver: 0,00");
        lblTotal.setFont(lblTotal.getFont().deriveFont(Font.BOLD));
        JTextField motivo = new JTextField(28);
        JLabel error = new JLabel(" ");
        error.setForeground(new Color(185, 28, 28));

        Runnable recalcularTotal = () -> {
            long suma = 0;
            for (int i = 0; i < lineasActuales.size(); i++) {
                String raw = String.valueOf(modLineas.getValueAt(i, 5)).trim();
                if (raw.matches("\\d{1,7}"))
                    suma += lineasActuales.get(i).precio() * Integer.parseInt(raw);
            }
            lblTotal.setText("Total a devolver: " + Vistas.dinero(suma)
                    + "   (Saldo actual: " + Vistas.dinero(c.saldo()) + ")");
        };

        Runnable cargarLineas = () -> {
            VentaResumen vr = (VentaResumen) comboVentas.getSelectedItem();
            lineasActuales.clear();
            modLineas.setRowCount(0);
            if (vr == null) return;
            lineasActuales.addAll(clientes.lineasVenta(vr.folio()));
            for (LineaDevolucion ld : lineasActuales) {
                modLineas.addRow(new Object[]{ld.producto(), ld.vendida(), ld.yaDevuelta(),
                        ld.disponible(), ld.precio(), "0"});
            }
            recalcularTotal.run();
        };

        modLineas.addTableModelListener(e -> {
            if (e.getColumn() == 5) recalcularTotal.run();
        });
        comboVentas.addActionListener(e -> cargarLineas.run());
        cargarLineas.run();

        JPanel arriba = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        arriba.add(new JLabel("Venta fiada:"));
        arriba.add(comboVentas);

        JScrollPane scroll = new JScrollPane(tLineas);
        scroll.setPreferredSize(new Dimension(720, 210));

        JPanel formPie = new JPanel(new BorderLayout(8, 6));
        formPie.setBorder(new EmptyBorder(6, 10, 6, 10));
        JPanel filaMotivo = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        filaMotivo.add(new JLabel("Motivo (obligatorio):"));
        filaMotivo.add(motivo);
        filaMotivo.add(lblTotal);
        formPie.add(filaMotivo, BorderLayout.NORTH);
        formPie.add(error, BorderLayout.CENTER);

        JButton cancelar = new JButton("Cancelar");
        JButton registrar = Vistas.estiloPrincipal(new JButton("Registrar devolución"));
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        botones.add(cancelar);
        botones.add(registrar);
        formPie.add(botones, BorderLayout.SOUTH);

        dialogo.setLayout(new BorderLayout(6, 6));
        dialogo.add(arriba, BorderLayout.NORTH);
        dialogo.add(scroll, BorderLayout.CENTER);
        dialogo.add(formPie, BorderLayout.SOUTH);
        dialogo.getRootPane().setDefaultButton(registrar);
        cerrarConEscape(dialogo);

        cancelar.addActionListener(e -> dialogo.dispose());
        registrar.addActionListener(e -> {
            try {
                if (tLineas.isEditing()) tLineas.getCellEditor().stopCellEditing();
                VentaResumen vr = (VentaResumen) comboVentas.getSelectedItem();
                if (vr == null) throw new IllegalArgumentException("Elija una venta fiada");
                Map<Long, Integer> cantidades = new LinkedHashMap<>();
                long total = 0;
                int unidades = 0;
                for (int i = 0; i < lineasActuales.size(); i++) {
                    LineaDevolucion ld = lineasActuales.get(i);
                    int cant = ProductoService.entero(
                            String.valueOf(modLineas.getValueAt(i, 5)), ld.producto());
                    if (cant > ld.disponible())
                        throw new IllegalArgumentException(
                                ld.producto() + ": máximo " + ld.disponible() + " para devolver");
                    if (cant > 0) {
                        cantidades.put(ld.detalleVentaId(), cant);
                        total += ld.precio() * cant;
                        unidades += cant;
                    }
                }
                if (cantidades.isEmpty())
                    throw new IllegalArgumentException("Indique al menos una unidad para devolver");
                if (JOptionPane.showConfirmDialog(dialogo,
                        "¿Devolver " + unidades + " unidad(es) del Folio " + vr.folio()
                                + " por " + Vistas.dinero(total) + "?\n"
                                + "Se repondrán al inventario y se descontarán de la deuda de " + c.nombre() + ".",
                        "Confirmar devolución", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION)
                    return;
                clientes.registrarDevolucion(vr.folio(), cantidades, motivo.getText());
                dialogo.dispose();
                refrescar();
                Vistas.avisarExito("Devolución registrada en Folio " + vr.folio()
                        + " (" + Vistas.dinero(total) + ")");
            } catch (RuntimeException ex) {
                error.setText(ex.getMessage());
                Toolkit.getDefaultToolkit().beep();
            }
        });

        dialogo.pack();
        dialogo.setLocationRelativeTo(dueño);
        dialogo.setVisible(true);
    }

    private void estadoCuentaSeleccionado() {
        Cliente c = seleccionado();
        if (c == null) { Vistas.avisarInfo("Seleccione un cliente de la tabla"); return; }
        abrirEstadoCuenta(c.id());
    }

    private void abrirEstadoCuenta(long clienteId) {
        Cliente inicial = clientes.buscarPorId(clienteId);
        if (inicial == null) return;
        Window dueño = SwingUtilities.getWindowAncestor(this);
        JDialog dialogo = new JDialog(dueño, "Cuenta y productos - " + inicial.nombre(),
                Dialog.ModalityType.APPLICATION_MODAL);

        JLabel cabecera = new JLabel();
        cabecera.setBorder(new EmptyBorder(10, 12, 6, 12));
        cabecera.setFont(cabecera.getFont().deriveFont(Font.BOLD));

        DefaultTableModel modMov = Vistas.modeloTipado(
                new Class<?>[]{String.class, String.class, Long.class, String.class,
                        Long.class, Long.class, String.class},
                "Fecha", "Tipo", "Ref.", "Detalle", "Monto", "Saldo", "Estado");
        JTable tMov = new JTable(modMov);
        tMov.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Vistas.configurarTabla(tMov, false, 150, 115, 65, 290, 105, 105, 125);

        List<MovimientoCuenta> movs = new ArrayList<>();
        DefaultTableCellRenderer render = renderCuenta(movs);
        tMov.setDefaultRenderer(Object.class, render);
        tMov.setDefaultRenderer(Number.class, render);
        tMov.setDefaultRenderer(Long.class, render);

        JButton btnVerProductos = new JButton("Ver productos");
        btnVerProductos.setToolTipText("Ver los artículos de la venta fiada o devolución seleccionada");
        JButton btnAnularAbono = Vistas.estiloPeligro(new JButton("Anular abono"));
        btnAnularAbono.setToolTipText("Anular el abono seleccionado (el saldo del cliente volverá a subir)");
        JButton btnAnularAjuste = Vistas.estiloPeligro(new JButton("Anular ajuste"));
        btnAnularAjuste.setToolTipText("Anular la deuda previa o pérdida seleccionada");
        JButton btnCerrar = new JButton("Cerrar");
        btnVerProductos.setEnabled(false);
        btnAnularAbono.setEnabled(false);
        btnAnularAjuste.setEnabled(false);

        Runnable actualizarBotones = () -> {
            int f = tMov.getSelectedRow();
            if (f < 0 || f >= movs.size()) {
                btnVerProductos.setEnabled(false);
                btnAnularAbono.setEnabled(false);
                btnAnularAjuste.setEnabled(false);
                return;
            }
            MovimientoCuenta m = movs.get(f);
            btnVerProductos.setEnabled(m.permiteDetalle());
            btnAnularAbono.setEnabled(esAdmin && m.tipo().equals("ABONO") && m.permiteAnular());
            btnAnularAjuste.setEnabled(esAdmin && m.permiteAnular()
                    && (m.tipo().equals("SALDO INICIAL") || m.tipo().equals("INCOBRABLE")));
        };

        Runnable recargar = () -> {
            Cliente actual = clientes.buscarPorId(clienteId);
            if (actual != null) {
                String lim = actual.sinLimite() ? "Sin límite" : Vistas.dinero(actual.limiteCredito());
                String disp = actual.disponible() == null ? "Sin límite" : Vistas.dinero(actual.disponible());
                cabecera.setText(actual.nombre()
                        + "   |   Saldo: " + Vistas.dinero(actual.saldo())
                        + "   |   Límite: " + lim
                        + "   |   Disponible: " + disp
                        + (actual.debeDesde().isEmpty() ? "" : "   |   Debe desde: " + actual.debeDesde()));
            }
            movs.clear();
            movs.addAll(clientes.estadoCuenta(clienteId));
            modMov.setRowCount(0);
            for (MovimientoCuenta m : movs) {
                modMov.addRow(new Object[]{m.fecha(), m.tipo(), m.referenciaId(), m.detalle(),
                        m.monto(), m.saldoAcumulado(), m.estado()});
            }
            actualizarBotones.run();
            refrescar();
        };

        tMov.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) actualizarBotones.run();
        });

        Runnable verProductos = () -> {
            int f = tMov.getSelectedRow();
            if (f < 0 || f >= movs.size()) return;
            MovimientoCuenta m = movs.get(f);
            if (!m.permiteDetalle()) return;
            abrirDetalleProductos(dialogo, m);
        };

        tMov.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) verProductos.run();
            }
        });
        btnVerProductos.addActionListener(e -> verProductos.run());

        btnAnularAbono.addActionListener(e -> {
            int f = tMov.getSelectedRow();
            if (f < 0 || f >= movs.size()) return;
            MovimientoCuenta m = movs.get(f);
            if (!m.tipo().equals("ABONO") || !m.permiteAnular()) return;
            if (abonos.perteneceACorteCerrado(m.referenciaId())) {
                int resp = JOptionPane.showConfirmDialog(dialogo,
                        "ADVERTENCIA: Este abono pertenece a un corte de caja YA CERRADO.\n"
                                + "Anularlo actualizará el saldo del cliente, pero no modificará ese corte cerrado.\n\n"
                                + "¿Desea continuar con la anulación?",
                        "Corte cerrado", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                if (resp != JOptionPane.YES_OPTION) return;
            }
            String motivo = JOptionPane.showInputDialog(dialogo,
                    "Motivo para anular el abono #" + m.referenciaId()
                            + " (" + Vistas.dinero(Math.abs(m.monto())) + "):");
            if (motivo == null) return;
            try {
                abonos.anular(m.referenciaId(), motivo);
                recargar.run();
            } catch (RuntimeException ex) {
                JOptionPane.showMessageDialog(dialogo, ex.getMessage());
            }
        });

        btnAnularAjuste.addActionListener(e -> {
            int f = tMov.getSelectedRow();
            if (f < 0 || f >= movs.size()) return;
            MovimientoCuenta m = movs.get(f);
            if (!m.permiteAnular()) return;
            String motivo = JOptionPane.showInputDialog(dialogo,
                    "Motivo para anular " + m.tipo() + " #" + m.referenciaId()
                            + " (" + Vistas.dinero(Math.abs(m.monto())) + "):");
            if (motivo == null) return;
            try {
                clientes.anularAjuste(m.referenciaId(), motivo);
                recargar.run();
            } catch (RuntimeException ex) {
                JOptionPane.showMessageDialog(dialogo, ex.getMessage());
            }
        });

        btnCerrar.addActionListener(e -> dialogo.dispose());
        cerrarConEscape(dialogo);

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        botones.add(btnVerProductos);
        if (esAdmin) {
            botones.add(btnAnularAbono);
            botones.add(btnAnularAjuste);
        }
        botones.add(btnCerrar);

        JScrollPane scroll = new JScrollPane(tMov);
        scroll.setPreferredSize(new Dimension(960, 360));

        dialogo.setLayout(new BorderLayout(6, 6));
        dialogo.add(cabecera, BorderLayout.NORTH);
        dialogo.add(scroll, BorderLayout.CENTER);
        dialogo.add(botones, BorderLayout.SOUTH);

        recargar.run();
        dialogo.pack();
        dialogo.setLocationRelativeTo(dueño);
        dialogo.setVisible(true);
    }

    private DefaultTableCellRenderer renderCuenta(List<MovimientoCuenta> movs) {
        return new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                    boolean foco, int fila, int col) {
                super.getTableCellRendererComponent(t, v, sel, foco, fila, col);
                if (col == 2) {
                    setHorizontalAlignment(SwingConstants.RIGHT);
                } else if (col == 4 && v instanceof Number n) {
                    setHorizontalAlignment(SwingConstants.RIGHT);
                    long val = n.longValue();
                    setText((val > 0 ? "+" : "") + Vistas.dinero(val));
                } else if (col == 5 && v instanceof Number n) {
                    setHorizontalAlignment(SwingConstants.RIGHT);
                    setText(Vistas.dinero(n.longValue()));
                } else {
                    setHorizontalAlignment(SwingConstants.LEFT);
                }
                if (!sel && fila >= 0 && fila < movs.size()) {
                    MovimientoCuenta m = movs.get(fila);
                    boolean inactivo = m.ventaAnulada()
                            || m.estado().equals("ANULADO") || m.estado().equals("ANULADA");
                    if (inactivo) {
                        setBackground(ANULADO_FONDO);
                        setForeground(ANULADO_TEXTO);
                    } else {
                        setBackground(t.getBackground());
                        setForeground(t.getForeground());
                    }
                }
                return this;
            }
        };
    }

    /** Nunca muestra costo ni ganancia. */
    private void abrirDetalleProductos(Dialog padre, MovimientoCuenta m) {
        JDialog d = new JDialog(padre,
                m.tipo().equals("DEVOLUCION")
                        ? "Productos devueltos - Devolución #" + m.referenciaId()
                        : "Productos de la venta - Folio " + m.referenciaId(),
                Dialog.ModalityType.APPLICATION_MODAL);

        JTable tDet;
        if (m.tipo().equals("DEVOLUCION")) {
            DefaultTableModel mod = Vistas.modeloTipado(
                    new Class<?>[]{String.class, Integer.class, Long.class, Long.class},
                    "Producto", "Cantidad devuelta", "Precio", "Subtotal");
            for (DetalleVenta det : clientes.detalleDevolucion(m.referenciaId()))
                mod.addRow(new Object[]{det.producto(), det.cantidad(), det.precio(), det.subtotal()});
            tDet = new JTable(mod);
            Vistas.configurarTabla(tDet, false, 240, 120, 95, 105);
            Vistas.aplicarRender(tDet, Vistas.renderColumna(Set.of(2, 3), Set.of(1), null));
        } else {
            DefaultTableModel mod = Vistas.modeloTipado(
                    new Class<?>[]{String.class, Integer.class, Integer.class, Long.class, Long.class},
                    "Producto", "Cantidad", "Devuelta", "Precio", "Subtotal");
            for (LineaDevolucion ld : clientes.lineasVenta(m.referenciaId()))
                mod.addRow(new Object[]{ld.producto(), ld.vendida(), ld.yaDevuelta(),
                        ld.precio(), ld.subtotalVendido()});
            tDet = new JTable(mod);
            Vistas.configurarTabla(tDet, false, 240, 85, 85, 95, 105);
            Vistas.aplicarRender(tDet, Vistas.renderColumna(Set.of(3, 4), Set.of(1, 2), null));
        }

        JScrollPane scroll = new JScrollPane(tDet);
        scroll.setPreferredSize(new Dimension(620, 230));
        JButton cerrar = new JButton("Cerrar");
        cerrar.addActionListener(e -> d.dispose());
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        pie.add(cerrar);

        d.setLayout(new BorderLayout(6, 6));
        d.add(scroll, BorderLayout.CENTER);
        d.add(pie, BorderLayout.SOUTH);
        cerrarConEscape(d);
        d.pack();
        d.setLocationRelativeTo(padre);
        d.setVisible(true);
    }

    private static void cerrarConEscape(JDialog dialogo) {
        dialogo.getRootPane().registerKeyboardAction(
                e -> dialogo.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
    }
}
