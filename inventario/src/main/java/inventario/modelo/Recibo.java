package inventario.modelo;

import java.util.List;

/** Lo que ve el cliente de una venta cobrada: sin costos ni ganancias. */
public record Recibo(long folio, String metodo, List<LineaVenta> lineas, long total, long cambio) {}