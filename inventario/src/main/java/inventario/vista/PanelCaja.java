package inventario.vista;

import inventario.servicio.CorteService;
import inventario.servicio.ProductoService;
import java.awt.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import javax.swing.*;

/** Apertura y cierre de caja del vendedor. Nunca muestra cuánto debería haber. */
public class PanelCaja extends JPanel {
    private static final Color ABIERTA_BG = new Color(220, 252, 231);
    private static final Color ABIERTA_FG = new Color(22, 101, 52);
    private static final Color ABIERTA_BD = new Color(134, 239, 172);

    private static final Color CERRADA_BG = new Color(254, 226, 226);
    private static final Color CERRADA_FG = new Color(153, 27, 27);
    private static final Color CERRADA_BD = new Color(252, 165, 165);

    private final CorteService servicio;
    private final JLabel estado = new JLabel();
    private final JButton boton = new JButton();

    private final BooleanSupplier ventaPendiente;
    private final Consumer<Boolean> alCambiar;

    public PanelCaja(CorteService servicio, BooleanSupplier ventaPendiente, Consumer<Boolean> alCambiar) {
        super(new FlowLayout(FlowLayout.LEFT, 10, 6));
        this.servicio = servicio;
        this.ventaPendiente = ventaPendiente;
        this.alCambiar = alCambiar;
        estado.setFont(estado.getFont().deriveFont(Font.BOLD));
        boton.setMargin(new Insets(5, 14, 5, 14));
        add(estado);
        add(boton);
        boton.addActionListener(e -> alternar());
        actualizar();
    }

    private void alternar() {
        try {
            boolean abierta = servicio.hayAbierta();
            if (abierta && ventaPendiente.getAsBoolean()) {
                Vistas.avisarInfo("Hay una venta sin cobrar en el carrito. Cóbrela o vacíela antes de cerrar.");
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
            Vistas.avisarExito(abierta ? "Caja cerrada" : "Caja abierta");
        } catch (RuntimeException e) {
            Vistas.avisarError(e.getMessage());
        }
        actualizar();
    }

    private void actualizar() {
        boolean abierta = servicio.hayAbierta();
        estado.setText(abierta ? "Caja ABIERTA" : "Caja CERRADA");
        if (abierta) {
            Vistas.estilizarInsignia(estado, ABIERTA_BG, ABIERTA_FG, ABIERTA_BD);
            boton.setText("Cerrar caja");
            boton.setToolTipText("Contar el efectivo y cerrar el turno actual de caja");
            Vistas.estiloPeligro(boton);
        } else {
            Vistas.estilizarInsignia(estado, CERRADA_BG, CERRADA_FG, CERRADA_BD);
            boton.setText("Abrir caja");
            boton.setToolTipText("Ingresar el efectivo inicial para comenzar a cobrar ventas y abonos");
            Vistas.estiloPositivo(boton);
        }
        alCambiar.accept(abierta);
    }
}
