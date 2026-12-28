package inventario.repositorio;

import inventario.modelo.Producto;
import java.util.List;

public interface ProductoRepository {
    List<Producto> listar();
    List<Producto> listarInactivos();
    /** Todas, aunque sus productos estén desactivados. */
    List<String> categorias();
    long guardar(Producto p);
    /** Deshace un producto recién creado: retira sus existencias y lo desactiva. */
    void deshacerAlta(long id);
    void desactivar(long id);
    void reactivar(long id);
}