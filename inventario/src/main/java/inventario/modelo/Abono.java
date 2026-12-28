package inventario.modelo;

/** Pago/abono registrado a la cuenta de un cliente. Dinero en centavos. */
public record Abono(long id, long clienteId, String fecha, long monto, String metodo,
                    Long corteId, String nota, String estado, String motivoAnulacion) {}
