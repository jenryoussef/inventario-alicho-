package inventario.servicio;

import inventario.repositorio.CorteRepository;

public class CorteService {
    private final CorteRepository repo;

    public CorteService(CorteRepository repo) { this.repo = repo; }

    public boolean hayAbierta() { return repo.hayAbierta(); }

    public void abrir(long fondo) { repo.abrir(fondo); }

    public void cerrar(long contado) { repo.cerrar(contado); }
}