import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Utility per crittografia AES-256-GCM.
 * GCM fornisce sia riservatezza che autenticità (a differenza di ECB).
 * 
 * Formato output: [IV (12 bytes)] + [ciphertext + tag (16 bytes)]
 * Tutto codificato in Base64.
 */
public class AES {
    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int GCM_IV_LENGTH = 12;     // 96 bit raccomandato
    private static final int GCM_TAG_LENGTH = 128;   // 128 bit di autenticazione
    private static final SecureRandom RANDOM = new SecureRandom();

    private AES() {} // Utility class

    /**
     * Deriva una chiave AES-256 da una stringa usando SHA-256.
     */
    private static SecretKey deriveKey(String password) {
        try {
            byte[] hash = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(password.getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(hash, "AES");
        } catch (Exception e) {
            throw new RuntimeException("Errore nella derivazione della chiave", e);
        }
    }

    public static String encrypt(String plaintext, String secret) {
        try {
            SecretKey key = deriveKey(secret);
            byte[] iv = new byte[GCM_IV_LENGTH];
            RANDOM.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_LENGTH, iv));

            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));

            // Concatena IV + ciphertext
            byte[] combined = new byte[iv.length + ciphertext.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(ciphertext, 0, combined, iv.length, ciphertext.length);

            return Base64.getEncoder().encodeToString(combined);
        } catch (Exception e) {
            throw new RuntimeException("Errore in encrypt", e);
        }
    }

    public static String decrypt(String encryptedBase64, String secret) {
        try {
            byte[] combined = Base64.getDecoder().decode(encryptedBase64);
            if (combined.length < GCM_IV_LENGTH) {
                throw new IllegalArgumentException("Dati cifrati troppo corti");
            }

            SecretKey key = deriveKey(secret);

            // Estrai IV e ciphertext
            byte[] iv = new byte[GCM_IV_LENGTH];
            byte[] ciphertext = new byte[combined.length - GCM_IV_LENGTH];
            System.arraycopy(combined, 0, iv, 0, GCM_IV_LENGTH);
            System.arraycopy(combined, GCM_IV_LENGTH, ciphertext, 0, ciphertext.length);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_LENGTH, iv));

            byte[] plaintext = cipher.doFinal(ciphertext);
            return new String(plaintext, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("Errore in decrypt (chiave sbagliata o dati corrotti)", e);
        }
    }
}