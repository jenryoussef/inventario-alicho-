package inventario.vista;

import inventario.modelo.DetalleVenta;
import inventario.modelo.VentaResumen;
import inventario.servicio.Fechas;
import inventario.servicio.HistorialService;
import java.awt.*;
import java.awt.event.*;
import java.time.LocalDate;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public class PanelHistorial extends JPanel {
    private final HistorialService servicio;
    private final JTextField desde = new JTextField(LocalDate.now().toString(), 10),
            hasta = new JTextField(LocalDate.now().toString(), 10);
    private final JLabel resumen = new JLabel(" "), metodos = new JLabel(" ");
    private final DefaultTableModel modelo =
            Vistas.modelo("Folio", "Fecha", "Método", "Estado", "Total", "Ganancia");
    private final JTable tabla = new JTable(modelo);
    private List<VentaResumen> visibles = List.of();

    public PanelHistorial(HistorialService servicio) {
        super(new BorderLayout(8, 8));
        this.servicio = servicio;
        JButton consultar = new JButton("Consultar"), hoy = new JButton("Hoy"), semana = new JButton("7 días"),
                mes = new JButton("Este mes"), detalle = new JButton("Ver detalle"),
                anular = new JButton("Anular venta");
        JPanel arriba = new JPanel(new FlowLayout(FlowLayout.LEFT));
        for (JComponent c : new JComponent[]{new JLabel("Desde:"), desde, new JLabel("Hasta:"), hasta,
                consultar, hoy, semana, mes, detalle, anular})
            arriba.add(c);
        JPanel abajo = new JPanel(new GridLayout(0, 1));
        abajo.add(resumen);
        abajo.add(metodos);
        add(arriba, BorderLayout.NORTH);
        add(new JScrollPane(tabla), BorderLayout.CENTER);
        add(abajo, BorderLayout.SOUTH);

        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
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
            visibles = servicio.ventas(Fechas.leer(desde.getText()), Fechas.leer(hasta.getText()));
            modelo.setRowCount(0);
            for (VentaResumen v : visibles)
                modelo.addRow(new Object[]{v.folio(), v.fecha(), v.metodo(), v.estado(),
                        PanelProductos.dinero(v.total()), PanelProductos.dinero(v.ganancia())});
            var totales = servicio.porMetodo(visibles);
            long vendido = totales.values().stream().mapToLong(Long::longValue).sum();
            resumen.setText("Vendido: " + PanelProductos.dinero(vendido)
                    + "    Ganancia: " + PanelProductos.dinero(servicio.ganancia(visibles)));
            StringBuilder texto = new StringBuilder();
            totales.forEach((m, t) -> texto.append(m).append(": ").append(PanelProductos.dinero(t)).append("    "));
            metodos.setText(texto.toString());
        } catch (RuntimeException e) {
            resumen.setText(e.getMessage());
            metodos.setText(" ");
        }
    }

    private VentaResumen seleccionada() {
        int f = tabla.getSelectedRow();
        if (f < 0) { resumen.setText("Seleccione una venta"); return null; }
        return visibles.get(f);
    }

    private void verDetalle() {
        VentaResumen v = seleccionada();
        if (v == null) return;
        try {
            DefaultTableModel lineas =
                    Vistas.modelo("Producto", "Cantidad", "Precio", "Costo", "Subtotal", "Ganancia");
            for (DetalleVenta d : servicio.detalle(v.folio()))
                lineas.addRow(new Object[]{d.producto(), d.cantidad(), PanelProductos.dinero(d.precio()),
                        PanelProductos.dinero(d.costo()), PanelProductos.dinero(d.subtotal()),
                        PanelProductos.dinero(d.ganancia())});
            JScrollPane lista = new JScrollPane(new JTable(lineas));
            lista.setPreferredSize(new Dimension(650, 250));
            JOptionPane.showMessageDialog(this, lista,
                    "Folio " + v.folio() + " - " + v.fecha() + " - " + v.estado(), JOptionPane.PLAIN_MESSAGE);
        } catch (RuntimeException e) {
            resumen.setText(e.getMessage());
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
        } catch (RuntimeException e) {
            JOptionPane.showMessageDialog(this, e.getMessage());
        }
    }
}