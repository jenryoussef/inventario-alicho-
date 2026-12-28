package inventario.repositorio;

import inventario.modelo.*;
import java.util.List;
import java.util.Map;

public interface ClienteRepository {
    List<Cliente> listar(boolean soloInactivos);
    Cliente buscarPorId(long id);
    long obtenerLimiteDefecto();
    void guardarLimiteDefecto(long limiteCentavos);
    /** id = 0 inserta; id > 0 actualiza. limiteCredito null = sin límite. */
    long guardar(long id, String nombre, String telefono, String notas, Long limiteCredito);
    void desactivar(long id);
    void reactivar(long id);
    void registrarAjuste(long clienteId, String tipo, long monto, String motivo);
    void anularAjuste(long ajusteId, String motivo);
    List<VentaResumen> ventasFiadasRetornables(long clienteId);
    List<LineaDevolucion> lineasVenta(long ventaId);
    List<DetalleVenta> detalleDevolucion(long devolucionId);
    long registrarDevolucion(long ventaId, Map<Long, Integer> cantidadesPorDetalle, String motivo);
    List<MovimientoCuenta> estadoCuenta(long clienteId);
}
