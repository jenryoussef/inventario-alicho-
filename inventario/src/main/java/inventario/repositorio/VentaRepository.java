package inventario.repositorio;

import inventario.modelo.LineaVenta;
import java.util.List;

public interface VentaRepository {
    /** Guarda la venta completa o nada. clienteId solo se usa cuando metodo = "Fiado". Devuelve el folio. */
    long registrar(List<LineaVenta> lineas, String metodo, Long clienteId);
}
