package inventario.repositorio;

public interface AbonoRepository {
    long registrar(long clienteId, long monto, String metodo, String nota);
    void anular(long abonoId, String motivo);
    boolean perteneceACorteCerrado(long abonoId);
}
