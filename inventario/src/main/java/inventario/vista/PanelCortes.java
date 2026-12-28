package inventario.vista;

import inventario.modelo.CorteCaja;
import inventario.servicio.ReporteCorteService;
import java.awt.*;
import java.util.Set;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public class PanelCortes extends JPanel {
    private final ReporteCorteService servicio;
    private final DefaultTableModel modelo = Vistas.modelo(
            "Apertura", "Cierre", "Fondo", "Abonos efec.", "Esperado", "Contado", "Diferencia", "Resultado");

    public PanelCortes(ReporteCorteService servicio) {
        super(new BorderLayout());
        this.servicio = servicio;
        JTable tabla = new JTable(modelo);
        Vistas.configurarTabla(tabla, true, 155, 155, 100, 105, 105, 105, 105, 100);
        Vistas.aplicarRender(tabla, Vistas.renderColumna(Set.of(), Set.of(2, 3, 4, 5, 6), null));
        add(new JScrollPane(tabla), BorderLayout.CENTER);
        Vistas.alMostrar(this, this::refrescar);
    }

    private void refrescar() {
        modelo.setRowCount(0);
        for (CorteCaja c : servicio.listar()) {
            if (c.abierta()) {
                modelo.addRow(new Object[]{c.apertura(), "", PanelProductos.dinero(c.fondo()),
                        PanelProductos.dinero(c.abonosEfectivo()), "", "", "", "Abierta"});
                continue;
            }
            long d = c.diferencia();
            modelo.addRow(new Object[]{c.apertura(), c.cierre(), PanelProductos.dinero(c.fondo()),
                    PanelProductos.dinero(c.abonosEfectivo()), PanelProductos.dinero(c.esperado()),
                    PanelProductos.dinero(c.contado()), PanelProductos.dinero(d),
                    d == 0 ? "Exacto" : d > 0 ? "SOBRANTE" : "FALTANTE"});
        }
    }
}
