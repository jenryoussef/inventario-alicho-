package inventario.repositorio;

import inventario.modelo.DetalleVenta;
import inventario.modelo.VentaResumen;
import java.time.LocalDate;
import java.util.List;

public interface HistorialRepository {
    List<VentaResumen> ventas(LocalDate desde, LocalDate hasta);
    List<DetalleVenta> detalle(long folio);
    void anular(long folio, String motivo);
}