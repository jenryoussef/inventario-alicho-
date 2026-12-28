package inventario.modelo;

public record LineaVenta(Producto producto, int cantidad) {
    public long subtotal() { return producto.precio() * cantidad; }
}
