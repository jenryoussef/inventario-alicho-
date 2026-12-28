package inventario.modelo;

/** Un turno de caja. Dinero en centavos. cierre null = caja todavía abierta. */
public record CorteCaja(String apertura, String cierre, long fondo, long abonosEfectivo,
                        long esperado, long contado) {
    public boolean abierta() { return cierre == null; }
    public long diferencia() { return contado - esperado; }
}
