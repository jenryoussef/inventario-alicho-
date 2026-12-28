package inventario.seguridad;

public interface PasswordHasher {
    String cifrar(char[] clave);
    boolean coincide(char[] clave, String guardado);
}
