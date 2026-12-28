package inventario.vista;

import inventario.servicio.CorteService;
import inventario.servicio.ProductoService;
import java.awt.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import javax.swing.*;

/** Apertura y cierre de caja del vendedor. Nunca muestra cuánto debería haber. */
public class PanelCaja extends JPanel {
    private final CorteService servicio;
    private final JLabel estado = new JLabel();
    private final JButton boton = new JButton();

    private final BooleanSupplier ventaPendiente;
    private final Consumer<Boolean> alCambiar;

    public PanelCaja(CorteService servicio, BooleanSupplier ventaPendiente, Consumer<Boolean> alCambiar) {
        super(new FlowLayout(FlowLayout.LEFT));
        this.servicio = servicio;
        this.ventaPendiente = ventaPendiente;
        this.alCambiar = alCambiar;
        add(estado);
        add(boton);
        boton.addActionListener(e -> alternar());
        actualizar();
    }

    private void alternar() {
        try {
            boolean abierta = servicio.hayAbierta();
            if (abierta && ventaPendiente.getAsBoolean()) {
                JOptionPane.showMessageDialog(this, "Hay una venta sin cobrar. Cóbrela o vacíela antes de cerrar.");
                return;
            }
            String texto = JOptionPane.showInputDialog(this, abierta
                    ? "Cuente el efectivo de la caja y escriba el total:"
                    : "Efectivo inicial (fondo de caja):");
            if (texto == null) return;
            long monto = ProductoService.centavos(texto, abierta ? "Efectivo contado" : "Fondo");
            if (JOptionPane.showConfirmDialog(this,
                    (abierta ? "¿Cerrar la caja con " : "¿Abrir la caja con ") + PanelProductos.dinero(monto) + "?",
                    "Confirmar", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            if (abierta) servicio.cerrar(monto);
            else servicio.abrir(monto);
            JOptionPane.showMessageDialog(this, abierta ? "Caja cerrada" : "Caja abierta");
        } catch (RuntimeException e) {
            JOptionPane.showMessageDialog(this, e.getMessage());
        }
        actualizar();
    }

    private void actualizar() {
        boolean abierta = servicio.hayAbierta();
        estado.setText(abierta ? "Caja ABIERTA" : "Caja CERRADA");
        boton.setText(abierta ? "Cerrar caja" : "Abrir caja");
        alCambiar.accept(abierta);
    }
}