package inventario.repositorio;

import inventario.modelo.Administrador;
import java.util.Optional;

public interface AdminRepository {
    Optional<Administrador> buscar();
    void guardar(Administrador admin);
}
