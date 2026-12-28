package inventario.modelo;

/** Ajuste de cuenta (SALDO_INICIAL o INCOBRABLE). Dinero en centavos. */
public record AjusteCuenta(long id, long clienteId, String fecha, String tipo, long monto,
                           String motivo, String estado, String motivoAnulacion) {}
