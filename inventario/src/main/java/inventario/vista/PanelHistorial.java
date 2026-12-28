package inventario.vista;

import inventario.modelo.DetalleVenta;
import inventario.modelo.VentaResumen;
import inventario.servicio.Fechas;
import inventario.servicio.HistorialService;
import java.awt.*;
import java.awt.event.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

public class PanelHistorial extends JPanel {
    private final HistorialService servicio;
    private final JTextField desde = new JTextField(LocalDate.now().toString(), 10),
            hasta = new JTextField(LocalDate.now().toString(), 10);
    private final JLabel resumen = new JLabel(" "), ganancias = new JLabel(" "), metodos = new JLabel(" ");
    private final DefaultTableModel modelo = Vistas.modeloTipado(
            new Class<?>[]{Long.class, String.class, String.class, String.class,
                    String.class, Long.class, Long.class},
            "Folio", "Fecha", "Método", "Estado", "Cliente", "Total", "Ganancia");
    private final JTable tabla = new JTable(modelo);
    private List<VentaResumen> visibles = List.of();

    public PanelHistorial(HistorialService servicio) {
        super(new BorderLayout(8, 8));
        this.servicio = servicio;
        setBorder(new EmptyBorder(6, 6, 6, 6));

        JButton consultar = new JButton("Consultar"), hoy = new JButton("Hoy"), semana = new JButton("7 días"),
                mes = new JButton("Este mes"), detalle = new JButton("Ver productos"),
                anular = Vistas.estiloPeligro(new JButton("Anular venta"));
        consultar.setToolTipText("Buscar ventas entre las fechas indicadas");
        hoy.setToolTipText("Mostrar las ventas de hoy");
        semana.setToolTipText("Mostrar las ventas de los últimos 7 días");
        mes.setToolTipText("Mostrar las ventas desde el primer día del mes");
        detalle.setToolTipText("Ver productos, precios y ganancias de la venta");
        anular.setToolTipText("Anular la venta completa y devolver sus productos al inventario");

        JPanel arriba = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        for (JComponent c : new JComponent[]{new JLabel("Desde:"), desde, new JLabel("Hasta:"), hasta,
                consultar, hoy, semana, mes})
            arriba.add(c);
        arriba.add(Vistas.separadorVertical());
        arriba.add(detalle);
        arriba.add(anular);
        JPanel abajo = new JPanel(new GridLayout(0, 1, 0, 2));
        resumen.setFont(resumen.getFont().deriveFont(Font.BOLD));
        ganancias.setFont(ganancias.getFont().deriveFont(Font.BOLD));
        abajo.add(resumen);
        abajo.add(ganancias);
        abajo.add(metodos);
        add(arriba, BorderLayout.NORTH);
        add(new JScrollPane(tabla), BorderLayout.CENTER);
        add(abajo, BorderLayout.SOUTH);

        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        Vistas.configurarTabla(tabla, true, 70, 155, 110, 100, 180, 105, 105);
        Vistas.aplicarRender(tabla, Vistas.renderColumna(Set.of(5, 6), Set.of(0), null));
        tabla.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) verDetalle();
            }
        });
        consultar.addActionListener(e -> refrescar());
        hoy.addActionListener(e -> rango(LocalDate.now()));
        semana.addActionListener(e -> rango(LocalDate.now().minusDays(6)));
        mes.addActionListener(e -> rango(LocalDate.now().withDayOfMonth(1)));
        detalle.addActionListener(e -> verDetalle());
        anular.addActionListener(e -> anular());
        Vistas.alMostrar(this, this::refrescar);
    }

    /** Desde la fecha dada hasta hoy. */
    private void rango(LocalDate inicio) {
        desde.setText(inicio.toString());
        hasta.setText(LocalDate.now().toString());
        refrescar();
    }

    private void refrescar() {
        try {
            LocalDate fDesde = Fechas.leer(desde.getText());
            LocalDate fHasta = Fechas.leer(hasta.getText());
            visibles = servicio.ventas(fDesde, fHasta);
            modelo.setRowCount(0);
            for (VentaResumen v : visibles)
                modelo.addRow(new Object[]{v.folio(), v.fecha(), v.metodo(), v.estado(),
                        v.cliente(), v.total(), v.ganancia()});

            long abonos = servicio.abonosPeriodo(fDesde, fHasta);
            long incobrables = servicio.incobrablesPeriodo(fDesde, fHasta);
            long cobradoVentas = servicio.cobradoVentas(visibles);
            long cobradoTotal = cobradoVentas + abonos;
            long fiadoNeto = servicio.vendidoFiado(visibles);
            long gCobrada = servicio.gananciaCobrada(visibles);
            long gFiados = servicio.gananciaFiados(visibles);

            resumen.setText("Cobrado: " + Vistas.dinero(cobradoTotal)
                    + " (Ventas: " + Vistas.dinero(cobradoVentas)
                    + " + Abonos: " + Vistas.dinero(abonos) + ")"
                    + "     Vendido fiado: " + Vistas.dinero(fiadoNeto)
                    + "     Incobrables: " + Vistas.dinero(incobrables));
            ganancias.setText("Ganancia cobrada: " + Vistas.dinero(gCobrada)
                    + "     Ganancia en fiados: " + Vistas.dinero(gFiados));

            var totales = servicio.porMetodo(visibles);
            StringBuilder texto = new StringBuilder();
            totales.forEach((m, t) -> texto.append(m).append(": ").append(Vistas.dinero(t)).append("    "));
            metodos.setText(texto.toString());
        } catch (RuntimeException e) {
            Vistas.avisarError(e.getMessage());
        }
    }

    private VentaResumen seleccionada() {
        int f = tabla.getSelectedRow();
        if (f < 0) { Vistas.avisarInfo("Seleccione una venta"); return null; }
        return visibles.get(tabla.convertRowIndexToModel(f));
    }

    private void verDetalle() {
        VentaResumen v = seleccionada();
        if (v == null) return;
        try {
            DefaultTableModel lineas = Vistas.modeloTipado(
                    new Class<?>[]{String.class, Integer.class, Long.class, Long.class, Long.class, Long.class},
                    "Producto", "Cantidad", "Precio", "Costo", "Subtotal", "Ganancia");
            for (DetalleVenta d : servicio.detalle(v.folio()))
                lineas.addRow(new Object[]{d.producto(), d.cantidad(), d.precio(),
                        d.costo(), d.subtotal(), d.ganancia()});
            JTable tDetalle = new JTable(lineas);
            Vistas.configurarTabla(tDetalle, false, 220, 75, 90, 90, 95, 95);
            Vistas.aplicarRender(tDetalle, Vistas.renderColumna(Set.of(2, 3, 4, 5), Set.of(1), null));
            JScrollPane lista = new JScrollPane(tDetalle);
            lista.setPreferredSize(new Dimension(650, 250));
            JOptionPane.showMessageDialog(this, lista,
                    "Folio " + v.folio() + " - " + v.fecha() + " - " + v.estado()
                            + (v.cliente().isEmpty() ? "" : " - Cliente: " + v.cliente()),
                    JOptionPane.PLAIN_MESSAGE);
        } catch (RuntimeException e) {
            Vistas.avisarError(e.getMessage());
        }
    }

    private void anular() {
        VentaResumen v = seleccionada();
        if (v == null) return;
        String motivo = JOptionPane.showInputDialog(this, "Motivo para anular el folio " + v.folio() + ":");
        if (motivo == null) return;
        try {
            servicio.anular(v.folio(), motivo);
            refrescar();
            Vistas.avisarExito("Venta anulada: Folio " + v.folio());
        } catch (RuntimeException e) {
            Vistas.avisarError(e.getMessage());
        }
    }
}
