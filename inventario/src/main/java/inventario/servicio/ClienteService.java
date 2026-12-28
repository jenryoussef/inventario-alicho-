package inventario.servicio;

import inventario.modelo.*;
import inventario.repositorio.ClienteRepository;
import java.util.List;
import java.util.Map;

public class ClienteService {
    private final ClienteRepository repo;

    public ClienteService(ClienteRepository repo) { this.repo = repo; }

    public List<Cliente> buscar(String texto) { return filtrar(repo.listar(false), texto); }

    public List<Cliente> buscarInactivos(String texto) { return filtrar(repo.listar(true), texto); }

    private List<Cliente> filtrar(List<Cliente> lista, String texto) {
        String t = ProductoService.simple(texto == null ? "" : texto);
        if (t.isEmpty()) return lista;
        return lista.stream()
                .filter(c -> ProductoService.simple(c.nombre()).contains(t)
                        || ProductoService.simple(c.telefono()).contains(t))
                .toList();
    }

    public Cliente buscarPorId(long id) { return repo.buscarPorId(id); }

    public long obtenerLimiteDefecto() { return repo.obtenerLimiteDefecto(); }

    public void guardarLimiteDefecto(long limiteCentavos) {
        if (limiteCentavos < 0)
            throw new IllegalArgumentException("El límite por defecto no puede ser negativo");
        repo.guardarLimiteDefecto(limiteCentavos);
    }

    /** El vendedor solo puede crear clientes nuevos con el límite por defecto. */
    public long crearComoVendedor(String nombre, String telefono, String notas) {
        return guardarInterno(0, nombre, telefono, notas, repo.obtenerLimiteDefecto());
    }

    /** Solo el administrador puede editar datos o elegir límite (null = sin límite). */
    public long guardarComoAdmin(long id, String nombre, String telefono, String notas, Long limiteCredito) {
        if (limiteCredito != null && limiteCredito < 0)
            throw new IllegalArgumentException("El límite de crédito no puede ser negativo");
        return guardarInterno(id, nombre, telefono, notas, limiteCredito);
    }

    private long guardarInterno(long id, String nombre, String telefono, String notas, Long limiteCredito) {
        String nom = nombre == null ? "" : nombre.trim().replaceAll("\\s+", " ");
        if (nom.isBlank()) throw new IllegalArgumentException("Falta el nombre del cliente");
        revisarNombreRepetido(id, nom);
        String tel = telefono == null ? "" : telefono.trim();
        String not = notas == null ? "" : notas.trim();
        return repo.guardar(id, nom, tel, not, limiteCredito);
    }

    public void desactivar(long id) { repo.desactivar(id); }

    public void reactivar(Cliente c) {
        revisarNombreRepetido(c.id(), c.nombre());
        repo.reactivar(c.id());
    }

    private void revisarNombreRepetido(long id, String nombre) {
        String clave = ProductoService.simple(nombre);
        for (Cliente otro : repo.listar(false)) {
            if (otro.id() == id) continue;
            if (ProductoService.simple(otro.nombre()).equals(clave))
                throw new IllegalArgumentException("Ya existe un cliente activo con ese nombre");
        }
    }

    public void registrarSaldoInicial(long clienteId, long monto, String motivo) {
        validarAjuste(monto, motivo);
        repo.registrarAjuste(clienteId, "SALDO_INICIAL", monto, motivo.trim());
    }

    public void registrarIncobrable(long clienteId, long monto, String motivo) {
        validarAjuste(monto, motivo);
        repo.registrarAjuste(clienteId, "INCOBRABLE", monto, motivo.trim());
    }

    private void validarAjuste(long monto, String motivo) {
        if (monto <= 0) throw new IllegalArgumentException("El monto debe ser mayor que cero");
        if (motivo == null || motivo.isBlank()) throw new IllegalArgumentException("Escriba el motivo");
    }

    public void anularAjuste(long ajusteId, String motivo) {
        if (motivo == null || motivo.isBlank()) throw new IllegalArgumentException("Escriba el motivo");
        repo.anularAjuste(ajusteId, motivo.trim());
    }

    public List<VentaResumen> ventasFiadasRetornables(long clienteId) {
        return repo.ventasFiadasRetornables(clienteId);
    }

    public List<LineaDevolucion> lineasVenta(long ventaId) { return repo.lineasVenta(ventaId); }

    public List<DetalleVenta> detalleDevolucion(long devolucionId) {
        return repo.detalleDevolucion(devolucionId);
    }

    public long registrarDevolucion(long ventaId, Map<Long, Integer> cantidadesPorDetalle, String motivo) {
        if (motivo == null || motivo.isBlank()) throw new IllegalArgumentException("Escriba el motivo");
        if (cantidadesPorDetalle == null || cantidadesPorDetalle.values().stream().noneMatch(c -> c != null && c > 0))
            throw new IllegalArgumentException("Indique al menos una unidad para devolver");
        return repo.registrarDevolucion(ventaId, cantidadesPorDetalle, motivo.trim());
    }

    public List<MovimientoCuenta> estadoCuenta(long clienteId) { return repo.estadoCuenta(clienteId); }
}
