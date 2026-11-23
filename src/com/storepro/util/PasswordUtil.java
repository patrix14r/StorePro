package com.storepro.util;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Hash de contraseñas con PBKDF2-HMAC-SHA256 + sal aleatoria.
 * Formato almacenado: {@code pbkdf2_sha256$iteraciones$salBase64$hashBase64}.
 */
public final class PasswordUtil {

    private static final String PREFIJO = "pbkdf2_sha256";
    private static final int ITERACIONES = 120_000;
    private static final int LONGITUD_BITS = 256;
    private static final int LONGITUD_SAL = 16;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordUtil() {
    }

    public static String hash(String password) {
        byte[] sal = new byte[LONGITUD_SAL];
        RANDOM.nextBytes(sal);
        byte[] h = pbkdf2(password.toCharArray(), sal, ITERACIONES);
        Base64.Encoder b64 = Base64.getEncoder();
        return PREFIJO + "$" + ITERACIONES + "$" + b64.encodeToString(sal) + "$" + b64.encodeToString(h);
    }

    public static boolean esHash(String almacenado) {
        return almacenado != null && almacenado.startsWith(PREFIJO + "$");
    }

    /**
     * Verifica una contraseña contra el valor almacenado. Si el valor almacenado
     * es texto plano (datos heredados), se compara en tiempo constante; el llamador
     * debe migrarlo a hash tras un login exitoso.
     */
    public static boolean verificar(String password, String almacenado) {
        if (password == null || almacenado == null) {
            return false;
        }
        if (!esHash(almacenado)) {
            return MessageDigest.isEqual(password.getBytes(StandardCharsets.UTF_8),
                    almacenado.getBytes(StandardCharsets.UTF_8));
        }
        String[] partes = almacenado.split("\\$");
        if (partes.length != 4) {
            return false;
        }
        try {
            int iteraciones = Integer.parseInt(partes[1]);
            byte[] sal = Base64.getDecoder().decode(partes[2]);
            byte[] esperado = Base64.getDecoder().decode(partes[3]);
            byte[] calculado = pbkdf2(password.toCharArray(), sal, iteraciones);
            return MessageDigest.isEqual(esperado, calculado);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static byte[] pbkdf2(char[] password, byte[] sal, int iteraciones) {
        PBEKeySpec spec = new PBEKeySpec(password, sal, iteraciones, LONGITUD_BITS);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2 no disponible en esta JVM", e);
        } finally {
            spec.clearPassword();
        }
    }
}
