package inventario.modelo;

public record Movimiento(String fecha, String producto, String categoria, String codigo,
                         String tipo, int cantidad, String motivo) {}