package inventario.modelo;

/** Fila cronológica del estado de cuenta de un cliente. Dinero en centavos. */
public record MovimientoCuenta(String fecha, String tipo, long referenciaId, String detalle,
                               long monto, long saldoAcumulado, String estado,
                               boolean ventaAnulada, boolean permiteDetalle, boolean permiteAnular) {}
