package inventario.servicio;

import inventario.modelo.LineaVenta;
import inventario.modelo.Producto;
import inventario.repositorio.VentaRepository;
import java.util.ArrayList;
import java.util.List;

/** Reglas de venta. */
public class VentaService {
    private final VentaRepository repo;

    public VentaService(VentaRepository repo) { this.repo = repo; }

    /** Agrega al carrito; si el producto ya está, suma la cantidad. */
    public void agregar(List<LineaVenta> carrito, Producto p, int cantidad) {
        if (cantidad <= 0) throw new IllegalArgumentException("La cantidad debe ser mayor que cero");
        int posicion = -1, total = cantidad;
        for (int i = 0; i < carrito.size(); i++)
            if (carrito.get(i).producto().id() == p.id()) {
                posicion = i;
                total += carrito.get(i).cantidad();
            }
        if (total > p.cantidad())
            throw new IllegalArgumentException("Solo quedan " + p.cantidad() + " de " + p.nombre());
        LineaVenta linea = new LineaVenta(p, total);
        if (posicion < 0) carrito.add(linea);
        else carrito.set(posicion, linea);
    }

    public void sumarUno(List<LineaVenta> carrito, int posicion) {
        agregar(carrito, carrito.get(posicion).producto(), 1);
    }

    /** No baja de 1: para eliminar la línea está "Quitar línea". */
    public void restarUno(List<LineaVenta> carrito, int posicion) {
        LineaVenta l = carrito.get(posicion);
        if (l.cantidad() == 1) throw new IllegalArgumentException("Para eliminarlo use Quitar línea");
        carrito.set(posicion, new LineaVenta(l.producto(), l.cantidad() - 1));
    }

    /** Pone el carrito al día con precios y existencias actuales. Devuelve lo que cambió. */
    public List<String> actualizar(List<LineaVenta> carrito, List<Producto> vigentes) {
        List<String> avisos = new ArrayList<>();
        for (int i = carrito.size() - 1; i >= 0; i--) {
            LineaVenta l = carrito.get(i);
            Producto p = vigentes.stream().filter(x -> x.id() == l.producto().id()).findFirst().orElse(null);
            if (p == null || p.cantidad() == 0) {
                carrito.remove(i);
                avisos.add(l.producto().nombre() + ": ya no está disponible");
                continue;
            }
            int cantidad = Math.min(l.cantidad(), p.cantidad());
            if (cantidad < l.cantidad()) avisos.add(p.nombre() + ": solo quedan " + cantidad);
            if (p.precio() != l.producto().precio()) avisos.add(p.nombre() + ": cambió el precio");
            carrito.set(i, new LineaVenta(p, cantidad));
        }
        return avisos;
    }

    public long total(List<LineaVenta> carrito) {
        return carrito.stream().mapToLong(LineaVenta::subtotal).sum();
    }

    public long cambio(long total, long recibido) {
        if (recibido < total) throw new IllegalArgumentException("El efectivo recibido no alcanza");
        return recibido - total;
    }

    public long cobrar(List<LineaVenta> carrito, String metodo) {
        return cobrar(carrito, metodo, null);
    }

    public long cobrar(List<LineaVenta> carrito, String metodo, Long clienteId) {
        if (carrito.isEmpty()) throw new IllegalArgumentException("No hay productos en la venta");
        if ("Fiado".equals(metodo) && clienteId == null)
            throw new IllegalArgumentException("Seleccione un cliente para registrar el fiado");
        return repo.registrar(List.copyOf(carrito), metodo, "Fiado".equals(metodo) ? clienteId : null);
    }
}