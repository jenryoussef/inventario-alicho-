package inventario.servicio;

import inventario.modelo.CorteCaja;
import inventario.repositorio.ReporteCorteRepository;
import java.util.List;

public class ReporteCorteService {
    private final ReporteCorteRepository repo;

    public ReporteCorteService(ReporteCorteRepository repo) { this.repo = repo; }

    public List<CorteCaja> listar() { return repo.listar(); }
}