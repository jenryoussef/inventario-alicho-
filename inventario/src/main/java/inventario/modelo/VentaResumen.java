package inventario.modelo;

/** Dinero en centavos. total y ganancia son netos (descontando devoluciones). */
public record VentaResumen(long folio, String fecha, String metodo, String estado,
                           String cliente, long total, long ganancia) {}
