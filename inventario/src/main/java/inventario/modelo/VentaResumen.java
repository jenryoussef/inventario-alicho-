package inventario.modelo;

/** Dinero en centavos. */
public record VentaResumen(long folio, String fecha, String metodo, String estado, long total, long ganancia) {}
