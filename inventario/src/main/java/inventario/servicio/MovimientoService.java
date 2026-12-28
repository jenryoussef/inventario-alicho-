package inventario.servicio;

import inventario.modelo.Movimiento;
import inventario.modelo.TipoMovimiento;
import inventario.repositorio.MovimientoRepository;
import java.time.LocalDate;
import java.util.List;

public class MovimientoService {
    private final MovimientoRepository repo;

    public MovimientoService(MovimientoRepository repo) { this.repo = repo; }

    /** Filtra por nombre, categoría o código (también de productos desactivados). tipo null = todos. */
    public List<Movimiento> listar(LocalDate desde, LocalDate hasta, String texto, String tipo) {
        String t = ProductoService.simple(texto);
        return repo.listar(desde, hasta).stream()
                .filter(m -> tipo == null || m.tipo().equals(tipo))
                .filter(m -> ProductoService.simple(m.producto()).contains(t)
                        || ProductoService.simple(m.categoria()).contains(t) || m.codigo().startsWith(t))
                .toList();
    }

    public void registrar(long productoId, TipoMovimiento tipo, int cantidad, String motivo) {
        if (cantidad <= 0 && tipo != TipoMovimiento.AJUSTE)
            throw new IllegalArgumentException("La cantidad debe ser mayor que cero");
        if (motivo.isBlank()) throw new IllegalArgumentException("Escriba el motivo");
        repo.registrar(productoId, tipo, cantidad, motivo.trim());
    }
}