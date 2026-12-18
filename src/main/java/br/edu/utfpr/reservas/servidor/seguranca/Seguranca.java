package br.edu.utfpr.reservas.servidor.seguranca;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Geracao de tokens e senhas com salt e PBKDF2; formato anterior preservado. */
public final class Seguranca {
    private Seguranca() {}

    private static final SecureRandom RANDOM = new SecureRandom();

    public static String tokenAleatorio() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    public static String hash(String password) {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return HexFormat.of().formatHex(salt)
                + ":"
                + HexFormat.of().formatHex(derive(password, salt));
    }

    public static boolean confere(String password, String stored) {
        String[] parts = stored.split(":");
        return MessageDigest.isEqual(
                HexFormat.of().parseHex(parts[1]),
                derive(password, HexFormat.of().parseHex(parts[0])));
    }

    public static byte[] derive(String password, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 120_000, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec)
                    .getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        } finally {
            spec.clearPassword();
        }
    }
}
