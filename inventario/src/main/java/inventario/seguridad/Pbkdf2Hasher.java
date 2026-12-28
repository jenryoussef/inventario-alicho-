package inventario.seguridad;

import java.security.*;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class Pbkdf2Hasher implements PasswordHasher {
    private static final int VUELTAS = 210_000;

    @Override
    public String cifrar(char[] clave) {
        byte[] sal = new byte[16];
        new SecureRandom().nextBytes(sal);
        Base64.Encoder b = Base64.getEncoder();
        return b.encodeToString(sal) + ":" + b.encodeToString(derivar(clave, sal));
    }

    @Override
    public boolean coincide(char[] clave, String guardado) {
        String[] p = guardado.split(":");
        Base64.Decoder b = Base64.getDecoder();
        return MessageDigest.isEqual(b.decode(p[1]), derivar(clave, b.decode(p[0])));
    }

    private byte[] derivar(char[] clave, byte[] sal) {
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(new PBEKeySpec(clave, sal, VUELTAS, 256)).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
