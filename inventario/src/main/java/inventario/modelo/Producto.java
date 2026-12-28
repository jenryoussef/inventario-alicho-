package inventario.modelo;

/** Dinero en centavos. id = 0 significa producto nuevo. codigo vacío = sin código corto. */
public record Producto(long id, String nombre, String categoria, long costo, long precio,
                       int cantidad, int minimo, String codigo) {
    public boolean stockBajo() { return cantidad <= minimo; }
}