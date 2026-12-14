package afet112.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Sifreler veritabaninda acik metin olarak degil, SHA-256 hash olarak saklanir. */
public final class SifreUtil {

    private SifreUtil() {
    }

    public static String hashle(String sifre) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(sifre.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algoritması bulunamadı", e);
        }
    }

    public static boolean dogrula(String sifre, String hash) {
        return hashle(sifre).equalsIgnoreCase(hash);
    }
}
