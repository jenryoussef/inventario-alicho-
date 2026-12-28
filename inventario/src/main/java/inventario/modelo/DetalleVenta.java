package inventario.modelo;

/** Una línea de una venta ya guardada. Dinero en centavos. */
public record DetalleVenta(String producto, int cantidad, long precio, long costo) {
    public long subtotal() { return precio * cantidad; }
    public long ganancia() { return (precio - costo) * cantidad; }
}