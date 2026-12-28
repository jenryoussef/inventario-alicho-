package inventario.servicio;

import inventario.repositorio.AbonoRepository;
import java.util.Set;

public class AbonoService {
    private static final Set<String> METODOS = Set.of("Efectivo", "Transferencia", "Tarjeta");
    private final AbonoRepository repo;

    public AbonoService(AbonoRepository repo) { this.repo = repo; }

    public long registrar(long clienteId, long monto, String metodo, String nota) {
        if (monto <= 0) throw new IllegalArgumentException("El monto debe ser mayor que cero");
        if (metodo == null || !METODOS.contains(metodo))
            throw new IllegalArgumentException("Método de abono inválido");
        return repo.registrar(clienteId, monto, metodo, nota == null ? "" : nota.trim());
    }

    public long cambio(long monto, long recibido) {
        if (recibido < monto) throw new IllegalArgumentException("El efectivo recibido no alcanza");
        return recibido - monto;
    }

    public boolean perteneceACorteCerrado(long abonoId) {
        return repo.perteneceACorteCerrado(abonoId);
    }

    public void anular(long abonoId, String motivo) {
        if (motivo == null || motivo.isBlank()) throw new IllegalArgumentException("Escriba el motivo");
        repo.anular(abonoId, motivo.trim());
    }
}
