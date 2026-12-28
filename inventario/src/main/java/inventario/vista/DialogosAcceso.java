package inventario.vista;

import inventario.servicio.AuthService;
import java.awt.Component;
import java.util.Arrays;
import javax.swing.*;

class DialogosAcceso {
    private final AuthService auth;

    DialogosAcceso(AuthService auth) { this.auth = auth; }

    /** Devuelve true si se puede abrir el panel de administrador. */
    boolean pedirAcceso(Component padre) {
        if (Boolean.getBoolean("sinClave")) return true; // solo para pruebas
        if (!auth.hayAdministrador()) return crearCuenta(padre);
        while (true) {
            Formulario f = new Formulario();
            JTextField usuario = f.texto("Usuario");
            JPasswordField clave = f.clave("Contraseña (revise Bloq Mayús)");
            int eleccion = f.mostrar(padre, "Entrar como admin", "Entrar", "Olvidé mi contraseña", "Cancelar");
            if (eleccion == 1) { recuperar(padre); return false; }
            if (eleccion != 0) return false;
            char[] c = clave.getPassword();
            try {
                if (auth.ingresar(usuario.getText(), c)) return true;
                avisar(padre, "Usuario o contraseña incorrectos");
            } catch (RuntimeException e) {
                avisar(padre, e.getMessage());
                return false;
            } finally {
                Arrays.fill(c, '\0');
            }
        }
    }

    private boolean crearCuenta(Component padre) {
        Formulario f = new Formulario();
        JTextField usuario = f.texto("Usuario del dueño");
        JPasswordField clave = f.clave("Contraseña (mínimo 6)");
        JPasswordField repetida = f.clave("Repita la contraseña");
        while (f.mostrar(padre, "Crear cuenta del dueño", "Crear", "Cancelar") == 0) {
            try {
                mostrarCodigo(padre, auth.crear(usuario.getText(), clave.getPassword(), repetida.getPassword()));
                return true;
            } catch (RuntimeException e) {
                avisar(padre, e.getMessage()); // el formulario conserva lo escrito
            }
        }
        return false;
    }

    private void recuperar(Component padre) {
        Formulario f = new Formulario();
        JTextField codigo = f.texto("Código de recuperación");
        JPasswordField clave = f.clave("Nueva contraseña");
        JPasswordField repetida = f.clave("Repita la contraseña");
        while (f.mostrar(padre, "Recuperar acceso", "Cambiar", "Cancelar") == 0) {
            try {
                mostrarCodigo(padre, auth.recuperar(codigo.getText(), clave.getPassword(), repetida.getPassword()));
                return;
            } catch (RuntimeException e) {
                avisar(padre, e.getMessage());
            }
        }
    }

    private void mostrarCodigo(Component padre, String codigo) {
        avisar(padre, "Anote este código en papel. No se volverá a mostrar:\n\n" + codigo);
    }

    private void avisar(Component padre, String mensaje) {
        JOptionPane.showMessageDialog(padre, mensaje);
    }
}