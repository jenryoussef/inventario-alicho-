package inventario.servicio;

import inventario.modelo.Administrador;
import inventario.repositorio.AdminRepository;
import inventario.seguridad.PasswordHasher;
import java.security.SecureRandom;

/** Reglas de acceso. No sabe nada de pantallas ni de SQL. */
public class AuthService {
    private static final int MAX_INTENTOS = 5;
    private static final long ESPERA_MS = 30_000;
    private static final String LETRAS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"; // sin 0/O ni 1/I/L

    private final AdminRepository repo;
    private final PasswordHasher hasher;
    private int fallos;
    private long bloqueadoHasta;

    public AuthService(AdminRepository repo, PasswordHasher hasher) {
        this.repo = repo;
        this.hasher = hasher;
    }

    public boolean hayAdministrador() { return repo.buscar().isPresent(); }

    /** Crea la cuenta y devuelve el código de recuperación. */
    public String crear(String usuario, char[] clave, char[] repetida) {
        if (hayAdministrador()) throw new IllegalStateException("La cuenta ya existe");
        if (usuario.isBlank()) throw new IllegalArgumentException("Escriba un usuario");
        validar(clave, repetida);
        return guardar(usuario.trim(), clave);
    }

    public boolean ingresar(String usuario, char[] clave) {
        revisarBloqueo();
        boolean ok = repo.buscar()
                .map(a -> a.usuario().equalsIgnoreCase(usuario.trim()) && hasher.coincide(clave, a.hashClave()))
                .orElse(false);
        contar(ok);
        return ok;
    }

    /** Cambia la contraseña y entrega un código nuevo. */
    public String recuperar(String codigo, char[] nueva, char[] repetida) {
        revisarBloqueo();
        validar(nueva, repetida);
        Administrador a = repo.buscar().orElseThrow();
        char[] limpio = codigo.replaceAll("[\\s-]", "").toUpperCase().toCharArray();
        boolean ok = hasher.coincide(limpio, a.hashRecuperacion());
        contar(ok);
        if (!ok) throw new IllegalArgumentException("Código incorrecto");
        return guardar(a.usuario(), nueva);
    }

    private String guardar(String usuario, char[] clave) {
        SecureRandom azar = new SecureRandom();
        StringBuilder codigo = new StringBuilder();
        for (int i = 0; i < 12; i++) codigo.append(LETRAS.charAt(azar.nextInt(LETRAS.length())));
        repo.guardar(new Administrador(usuario, hasher.cifrar(clave),
                hasher.cifrar(codigo.toString().toCharArray())));
        return codigo.toString();
    }

    private void validar(char[] clave, char[] repetida) {
        if (clave.length < 6) throw new IllegalArgumentException("La contraseña debe tener 6 caracteres o más");
        if (!java.util.Arrays.equals(clave, repetida))
            throw new IllegalArgumentException("Las contraseñas no coinciden");
    }

    private void revisarBloqueo() {
        long resta = bloqueadoHasta - System.currentTimeMillis();
        if (resta > 0)
            throw new IllegalStateException("Demasiados intentos. Espere " + ((resta + 999) / 1000) + " segundos");
    }

    private void contar(boolean ok) {
        fallos = ok ? 0 : fallos + 1;
        if (fallos >= MAX_INTENTOS) {
            bloqueadoHasta = System.currentTimeMillis() + ESPERA_MS;
            fallos = 0;
        }
    }
}
