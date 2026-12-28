package inventario.servicio;

import inventario.modelo.Producto;
import inventario.repositorio.ProductoRepository;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;

public class ProductoService {
    private final ProductoRepository repo;

    public ProductoService(ProductoRepository repo) { this.repo = repo; }

    /** Busca por nombre, categoría o código; el código exacto aparece primero. */
    public List<Producto> buscar(String texto) { return filtrar(repo.listar(), texto); }

    public List<Producto> buscarInactivos(String texto) { return filtrar(repo.listarInactivos(), texto); }

    private List<Producto> filtrar(List<Producto> lista, String texto) {
        String t = simple(texto);
        return lista.stream()
                .filter(p -> simple(p.nombre()).contains(t) || simple(p.categoria()).contains(t)
                        || p.codigo().startsWith(t))
                .sorted(Comparator.comparing((Producto p) -> !p.codigo().equals(t)))
                .toList();
    }

    public List<String> categorias() {
        return repo.listar().stream().map(Producto::categoria).distinct().sorted().toList();
    }

    public long guardar(Producto p) {
        if (p.nombre().isBlank()) throw new IllegalArgumentException("Falta el nombre");
        if (p.categoria().isBlank()) throw new IllegalArgumentException("Falta la categoría");
        if (p.precio() <= 0) throw new IllegalArgumentException("El precio debe ser mayor que cero");
        String codigo = p.codigo().trim();
        if (!codigo.isEmpty() && !codigo.matches("\\d{3,4}"))
            throw new IllegalArgumentException("El código debe tener 3 o 4 números");
        revisarRepetido(p.id(), p.nombre(), codigo);
        // Reutiliza la categoría existente aunque se escriba distinto
        String categoria = repo.categorias().stream().filter(c -> simple(c).equals(simple(p.categoria())))
                .findFirst().orElse(limpio(p.categoria()));
        return repo.guardar(new Producto(p.id(), limpio(p.nombre()), categoria,
                p.costo(), p.precio(), p.cantidad(), p.minimo(), codigo));
    }

    public void quitar(long id) { repo.desactivar(id); }

    public void deshacerAlta(long id) { repo.deshacerAlta(id); }

    public void reactivar(Producto p) {
        revisarRepetido(p.id(), p.nombre(), p.codigo());
        repo.reactivar(p.id());
    }

    private void revisarRepetido(long id, String nombre, String codigo) {
        for (Producto o : repo.listar()) {
            if (o.id() == id) continue;
            if (simple(o.nombre()).equals(simple(nombre)))
                throw new IllegalArgumentException("Ya existe un producto con ese nombre");
            if (!codigo.isEmpty() && o.codigo().equals(codigo))
                throw new IllegalArgumentException("El código " + codigo + " ya es de " + o.nombre());
        }
    }

    /** Acepta 2.5 o 2,50 (sin separador de miles). */
    public static long centavos(String texto, String campo) {
        String t = texto.trim().replace(',', '.');
        if (!t.matches("\\d{1,9}(\\.\\d{1,2})?"))
            throw new IllegalArgumentException(campo + ": escriba un número como 12,50");
        return new BigDecimal(t).movePointRight(2).longValueExact();
    }

    public static int entero(String texto, String campo) {
        if (!texto.trim().matches("\\d{1,7}"))
            throw new IllegalArgumentException(campo + ": escriba un número entero");
        return Integer.parseInt(texto.trim());
    }

    private static String limpio(String s) { return s.trim().replaceAll("\\s+", " "); }

    static String simple(String s) {
        return Normalizer.normalize(limpio(s), Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase();
    }
}