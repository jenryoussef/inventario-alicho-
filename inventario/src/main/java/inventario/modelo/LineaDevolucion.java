package inventario.modelo;

/** Línea de una venta fiada con cantidades vendida, ya devuelta y disponible para devolver. */
public record LineaDevolucion(long detalleVentaId, long productoId, String producto,
                              int vendida, int yaDevuelta, long precio, long costo) {
    public int disponible() { return vendida - yaDevuelta; }
    public long subtotalVendido() { return precio * vendida; }
}
