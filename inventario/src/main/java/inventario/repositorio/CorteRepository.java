package inventario.repositorio;

/** Lo que usa el vendedor: no permite leer cuánto debería haber en caja. */
public interface CorteRepository {
    boolean hayAbierta();
    void abrir(long fondo);
    void cerrar(long contado);
}