package inventario.repositorio;

import inventario.modelo.Movimiento;
import inventario.modelo.TipoMovimiento;
import java.time.LocalDate;
import java.util.List;

public interface MovimientoRepository {
    List<Movimiento> listar(LocalDate desde, LocalDate hasta);
    /** En AJUSTE, cantidad es la existencia real contada; en los demás, las unidades que entran o salen. */
    void registrar(long productoId, TipoMovimiento tipo, int cantidad, String motivo);
}
