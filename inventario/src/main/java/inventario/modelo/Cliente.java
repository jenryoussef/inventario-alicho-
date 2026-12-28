package inventario.modelo;

/** Dinero en centavos. limiteCredito == null significa sin límite; 0 = no puede fiar. */
public record Cliente(long id, String nombre, String telefono, String notas,
                      Long limiteCredito, boolean activo,
                      long saldo, String debeDesde, String ultimoAbono) {
    public boolean sinLimite() { return limiteCredito == null; }

    /** null cuando no tiene límite. */
    public Long disponible() {
        return limiteCredito == null ? null : limiteCredito - saldo;
    }
}
