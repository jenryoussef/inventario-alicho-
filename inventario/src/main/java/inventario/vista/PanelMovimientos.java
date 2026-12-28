package inventario.vista;

import inventario.modelo.*;
import inventario.servicio.*;
import java.awt.*;
import java.time.LocalDate;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.event.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

public class PanelMovimientos extends JPanel {
    private static final Color COLOR_EXITO = new Color(22, 101, 52);
    private static final Color COLOR_ERROR = new Color(185, 28, 28);
    private static final Color COLOR_NOTA = new Color(95, 100, 110);

    private record FiltroTipo(String etiqueta, String valorBd) {
        @Override public String toString() { return etiqueta; }
    }

    private final ProductoService productos;
    private final MovimientoService servicio;

    // Sección 1: Registro manual
    private final JTextField buscarProducto = new JTextField(14);
    private final JComboBox<Producto> producto = new JComboBox<>();
    private final JComboBox<TipoMovimiento> tipo = new JComboBox<>(TipoMovimiento.values());
    private final JLabel lblCantidad = new JLabel();
    private final JTextField cantidad = new JTextField(6);
    private final JTextField motivo = new JTextField(22);
    private final JLabel vistaPrevia = new JLabel(" ");
    private boolean actualizandoProductos;

    // Sección 2: Historial de movimientos
    private final JTextField buscarHistorial = new JTextField(16);
    private final JTextField desde = new JTextField(LocalDate.now().toString(), 9);
    private final JTextField hasta = new JTextField(LocalDate.now().toString(), 9);
    private final JComboBox<FiltroTipo> filtroTipo = new JComboBox<>(new FiltroTipo[]{
        new FiltroTipo("Todos", null),
        new FiltroTipo("Entradas", "ENTRADA"),
        new FiltroTipo("Mermas", "MERMA"),
        new FiltroTipo("Ajustes", "AJUSTE"),
        new FiltroTipo("Ventas (auto)", "VENTA"),
        new FiltroTipo("Anulaciones (auto)", "ANULACION"),
        new FiltroTipo("Devoluciones (auto)", "DEVOLUCION")
    });
    private final DefaultTableModel modelo = Vistas.modeloTipado(
            new Class<?>[]{String.class, String.class, String.class, Integer.class, String.class},
            "Fecha", "Producto", "Tipo", "Cantidad", "Motivo");
    private final JTable tabla = new JTable(modelo);

    public PanelMovimientos(ProductoService productos, MovimientoService servicio) {
        super(new BorderLayout(8, 12));
        this.productos = productos;
        this.servicio = servicio;
        setBorder(new EmptyBorder(8, 8, 8, 8));

        producto.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean s, boolean f) {
                String texto = v instanceof Producto p ? p.nombre() + " (quedan " + p.cantidad() + ")" : "";
                return super.getListCellRendererComponent(l, texto, i, s, f);
            }
        });
        producto.setPreferredSize(new Dimension(290, producto.getPreferredSize().height));

        tipo.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean s, boolean f) {
                String texto = v instanceof TipoMovimiento t ? etiquetaTipoCombo(t) : "";
                return super.getListCellRendererComponent(l, texto, i, s, f);
            }
        });

        // ===== 1. Registrar movimiento manual =====
        JPanel secRegistro = new JPanel();
        secRegistro.setLayout(new BoxLayout(secRegistro, BoxLayout.Y_AXIS));
        secRegistro.setBorder(bordeSeccion("1. Registrar movimiento manual"));

        JPanel filaProd = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filaProd.add(new JLabel("Buscar producto:"));
        filaProd.add(buscarProducto);
        filaProd.add(producto);
        filaProd.add(Box.createHorizontalStrut(8));
        filaProd.add(new JLabel("Tipo:"));
        filaProd.add(tipo);

        JButton registrar = Vistas.estiloPrincipal(new JButton("Guardar movimiento"));
        registrar.setMargin(new Insets(5, 14, 5, 14));
        registrar.setToolTipText("Guardar la entrada, merma o ajuste de inventario");
        JPanel filaDatos = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filaDatos.add(lblCantidad);
        filaDatos.add(cantidad);
        filaDatos.add(Box.createHorizontalStrut(6));
        filaDatos.add(new JLabel("Motivo:"));
        filaDatos.add(motivo);
        filaDatos.add(Box.createHorizontalStrut(6));
        filaDatos.add(registrar);

        vistaPrevia.setBorder(new EmptyBorder(2, 10, 4, 10));
        JPanel filaPreview = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        filaPreview.add(vistaPrevia);

        secRegistro.add(filaProd);
        secRegistro.add(filaDatos);
        secRegistro.add(filaPreview);

        // ===== 2. Historial de movimientos =====
        JPanel secHistorial = new JPanel(new BorderLayout(6, 6));
        secHistorial.setBorder(bordeSeccion("2. Historial de movimientos"));

        JButton consultar = new JButton("Filtrar");
        consultar.setToolTipText("Buscar movimientos entre las fechas indicadas");
        JButton hoy = new JButton("Hoy");
        hoy.setToolTipText("Mostrar movimientos de hoy");
        JButton semana = new JButton("7 días");
        semana.setToolTipText("Mostrar movimientos de los últimos 7 días");
        JButton mes = new JButton("Este mes");
        mes.setToolTipText("Mostrar movimientos desde el primer día del mes");

        JPanel filaFechas = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 3));
        filaFechas.add(new JLabel("Desde:"));
        filaFechas.add(desde);
        filaFechas.add(new JLabel("Hasta:"));
        filaFechas.add(hasta);
        filaFechas.add(consultar);
        filaFechas.add(hoy);
        filaFechas.add(semana);
        filaFechas.add(mes);

        JPanel filaFiltro = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 3));
        filaFiltro.add(new JLabel("Buscar en historial:"));
        filaFiltro.add(buscarHistorial);
        filaFiltro.add(Box.createHorizontalStrut(10));
        filaFiltro.add(new JLabel("Ver:"));
        filaFiltro.add(filtroTipo);

        JPanel cabeceraHist = new JPanel(new GridLayout(0, 1, 0, 2));
        cabeceraHist.add(filaFechas);
        cabeceraHist.add(filaFiltro);

        Vistas.configurarTabla(tabla, true, 155, 250, 145, 90, 260);
        DefaultTableCellRenderer render = renderMovimientos();
        Vistas.aplicarRender(tabla, render);

        JLabel notaAuto = new JLabel("Las ventas, anulaciones y devoluciones se registran automáticamente.");
        notaAuto.setForeground(COLOR_NOTA);
        notaAuto.setFont(notaAuto.getFont().deriveFont(Font.ITALIC));
        notaAuto.setBorder(new EmptyBorder(4, 4, 2, 4));

        secHistorial.add(cabeceraHist, BorderLayout.NORTH);
        secHistorial.add(new JScrollPane(tabla), BorderLayout.CENTER);
        secHistorial.add(notaAuto, BorderLayout.SOUTH);

        add(secRegistro, BorderLayout.NORTH);
        add(secHistorial, BorderLayout.CENTER);

        // Eventos desacoplados
        buscarProducto.getDocument().addDocumentListener(alCambiar(this::refrescarProductos));
        buscarHistorial.getDocument().addDocumentListener(alCambiar(this::refrescarHistorial));
        cantidad.getDocument().addDocumentListener(alCambiar(this::actualizarVistaPrevia));
        producto.addActionListener(e -> {
            if (!actualizandoProductos) actualizarVistaPrevia();
        });
        tipo.addActionListener(e -> {
            actualizarAyudaTipo();
            actualizarVistaPrevia();
        });
        registrar.addActionListener(e -> registrar());
        consultar.addActionListener(e -> refrescarHistorial());
        hoy.addActionListener(e -> rango(LocalDate.now()));
        semana.addActionListener(e -> rango(LocalDate.now().minusDays(6)));
        mes.addActionListener(e -> rango(LocalDate.now().withDayOfMonth(1)));
        filtroTipo.addActionListener(e -> refrescarHistorial());

        Vistas.alMostrar(this, this::refrescar);
        actualizarAyudaTipo();
        refrescar();
    }

    private static Border bordeSeccion(String titulo) {
        TitledBorder tb = BorderFactory.createTitledBorder(titulo);
        tb.setTitleFont(tb.getTitleFont().deriveFont(Font.BOLD));
        return BorderFactory.createCompoundBorder(tb, new EmptyBorder(6, 8, 6, 8));
    }

    private static DocumentListener alCambiar(Runnable accion) {
        return new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { accion.run(); }
            public void removeUpdate(DocumentEvent e) { accion.run(); }
            public void changedUpdate(DocumentEvent e) { accion.run(); }
        };
    }

    private static String etiquetaTipoCombo(TipoMovimiento t) {
        return switch (t) {
            case ENTRADA -> "Entrada (llegó mercancía)";
            case MERMA -> "Merma (dañado, vencido o perdido)";
            case AJUSTE -> "Ajuste (conteo físico real)";
        };
    }

    private static String etiquetaTipoTabla(String tipoBd) {
        if (tipoBd == null) return "";
        return switch (tipoBd) {
            case "ENTRADA" -> "Entrada";
            case "MERMA" -> "Merma";
            case "AJUSTE" -> "Ajuste";
            case "VENTA" -> "Venta (auto)";
            case "ANULACION" -> "Anulación (auto)";
            case "DEVOLUCION" -> "Devolución (auto)";
            default -> tipoBd;
        };
    }

    private void actualizarAyudaTipo() {
        TipoMovimiento t = (TipoMovimiento) tipo.getSelectedItem();
        if (t == null) return;
        switch (t) {
            case ENTRADA -> {
                lblCantidad.setText("Unidades que entran:");
                motivo.putClientProperty("JTextField.placeholderText", "Ej: Compra al proveedor");
            }
            case MERMA -> {
                lblCantidad.setText("Unidades que salen:");
                motivo.putClientProperty("JTextField.placeholderText", "Ej: Producto vencido o roto");
            }
            case AJUSTE -> {
                lblCantidad.setText("Cantidad real contada:");
                motivo.putClientProperty("JTextField.placeholderText", "Ej: Conteo físico en estante");
            }
        }
    }

    private String textoVistaPrevia(Producto p, TipoMovimiento t, int n) {
        int cambio = calcularCambio(p, t, n);
        int nuevo = p.cantidad() + cambio;
        String delta = (cambio > 0 ? "+" : "") + cambio;
        return "Producto: " + p.nombre() + " | Stock actual: " + p.cantidad()
                + " -> Nuevo stock: " + nuevo + " (" + delta + ")";
    }

    private static int calcularCambio(Producto p, TipoMovimiento t, int n) {
        return switch (t) {
            case ENTRADA -> n;
            case MERMA -> -n;
            case AJUSTE -> n - p.cantidad();
        };
    }

    private void actualizarVistaPrevia() {
        Producto p = (Producto) producto.getSelectedItem();
        TipoMovimiento t = (TipoMovimiento) tipo.getSelectedItem();
        if (p == null || t == null) {
            vistaPrevia.setForeground(COLOR_NOTA);
            vistaPrevia.setText("Seleccione un producto para ver el cambio de stock.");
            return;
        }
        String raw = cantidad.getText().trim();
        if (raw.isEmpty()) {
            vistaPrevia.setForeground(COLOR_NOTA);
            vistaPrevia.setText("Producto: " + p.nombre() + " | Stock actual: " + p.cantidad());
            return;
        }
        if (!raw.matches("\\d{1,7}")) {
            vistaPrevia.setForeground(COLOR_ERROR);
            vistaPrevia.setText("Cantidad inválida: escriba un número entero.");
            return;
        }
        int n = Integer.parseInt(raw);
        int cambio = calcularCambio(p, t, n);
        int nuevo = p.cantidad() + cambio;
        vistaPrevia.setText(textoVistaPrevia(p, t, n));
        if (nuevo < 0) {
            vistaPrevia.setForeground(COLOR_ERROR);
        } else if (cambio > 0) {
            vistaPrevia.setForeground(COLOR_EXITO);
        } else if (cambio < 0) {
            vistaPrevia.setForeground(COLOR_ERROR);
        } else {
            vistaPrevia.setForeground(COLOR_NOTA);
        }
    }

    private DefaultTableCellRenderer renderMovimientos() {
        return new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                    boolean foco, int fila, int col) {
                super.getTableCellRendererComponent(t, v, sel, foco, fila, col);
                int colMod = t.convertColumnIndexToModel(col);
                setHorizontalAlignment(colMod == 3 ? SwingConstants.RIGHT : SwingConstants.LEFT);
                if (!sel) {
                    setBackground(t.getBackground());
                    setForeground(t.getForeground());
                }
                if (colMod == 2) {
                    setText(etiquetaTipoTabla(v == null ? "" : v.toString()));
                } else if (colMod == 3 && v instanceof Number n) {
                    int val = n.intValue();
                    setText((val > 0 ? "+" : "") + val);
                    if (!sel) {
                        if (val > 0) setForeground(COLOR_EXITO);
                        else if (val < 0) setForeground(COLOR_ERROR);
                    }
                }
                return this;
            }
        };
    }

    private void rango(LocalDate inicio) {
        desde.setText(inicio.toString());
        hasta.setText(LocalDate.now().toString());
        refrescarHistorial();
    }

    private void refrescar() {
        refrescarProductos();
        refrescarHistorial();
    }

    private void refrescarProductos() {
        Producto previo = (Producto) producto.getSelectedItem();
        long idPrevio = previo != null ? previo.id() : -1L;

        actualizandoProductos = true;
        try {
            producto.removeAllItems();
            int indiceSeleccion = -1;
            int i = 0;
            for (Producto p : productos.buscar(buscarProducto.getText())) {
                producto.addItem(p);
                if (p.id() == idPrevio) indiceSeleccion = i;
                i++;
            }
            if (indiceSeleccion >= 0) producto.setSelectedIndex(indiceSeleccion);
            else if (producto.getItemCount() > 0) producto.setSelectedIndex(0);
        } catch (RuntimeException e) {
            mostrarError(e.getMessage());
        } finally {
            actualizandoProductos = false;
        }
        actualizarVistaPrevia();
    }

    private void refrescarHistorial() {
        try {
            modelo.setRowCount(0);
            FiltroTipo sel = (FiltroTipo) filtroTipo.getSelectedItem();
            String soloTipo = sel == null ? null : sel.valorBd();
            for (Movimiento m : servicio.listar(Fechas.leer(desde.getText()), Fechas.leer(hasta.getText()),
                    buscarHistorial.getText(), soloTipo)) {
                modelo.addRow(new Object[]{m.fecha(), m.producto(), m.tipo(), m.cantidad(), m.motivo()});
            }
            limpiarErrorSiHabia();
        } catch (RuntimeException e) {
            mostrarError(e.getMessage());
        }
    }

    private void registrar() {
        try {
            Producto p = (Producto) producto.getSelectedItem();
            if (p == null) throw new IllegalArgumentException("Elija un producto");
            TipoMovimiento t = (TipoMovimiento) tipo.getSelectedItem();
            int n = ProductoService.entero(cantidad.getText(), "Cantidad");
            if (n <= 0 && t != TipoMovimiento.AJUSTE)
                throw new IllegalArgumentException("La cantidad debe ser mayor que cero");
            if (motivo.getText().isBlank())
                throw new IllegalArgumentException("Escriba el motivo");
            int cambio = calcularCambio(p, t, n);
            if (p.cantidad() + cambio < 0)
                throw new IllegalArgumentException("No hay tantas unidades en stock (quedan " + p.cantidad() + ")");

            String resumen = textoVistaPrevia(p, t, n);
            if (JOptionPane.showConfirmDialog(this,
                    resumen + "\n\n¿Confirmar " + etiquetaTipoCombo(t).toLowerCase() + "?",
                    "Confirmar movimiento", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION)
                return;

            servicio.registrar(p.id(), t, n, motivo.getText());
            cantidad.setText("");
            motivo.setText("");
            refrescar();
            mostrarExito("Registrado: " + p.nombre() + " (" + (cambio > 0 ? "+" : "") + cambio + ")");
        } catch (RuntimeException e) {
            mostrarError(e.getMessage());
        }
    }

    private void mostrarError(String mensaje) {
        Vistas.avisarError(mensaje);
    }

    private void mostrarExito(String mensaje) {
        Vistas.avisarExito(mensaje);
    }

    private void limpiarErrorSiHabia() {
        // El banner global se oculta automáticamente a los 4 segundos.
    }
}
