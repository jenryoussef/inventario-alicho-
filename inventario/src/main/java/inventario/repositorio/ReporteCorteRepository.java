package inventario.repositorio;

import inventario.modelo.CorteCaja;
import java.util.List;

/** Lo que usa el dueño. */
public interface ReporteCorteRepository {
    List<CorteCaja> listar();
}