package afet112.util;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Tarih / saat bicimlendirme yardimcilari. */
public final class ZamanUtil {

    public static final DateTimeFormatter TARIH_SAAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    public static final DateTimeFormatter SAAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    public static final DateTimeFormatter DOSYA = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private ZamanUtil() {
    }

    public static String tarihSaat(LocalDateTime t) {
        return t == null ? "-" : t.format(TARIH_SAAT);
    }

    public static String saat(LocalDateTime t) {
        return t == null ? "-" : t.format(SAAT);
    }

    /** "5 dk once", "2 sa once" gibi okunabilir gecen sure. */
    public static String gecenSure(LocalDateTime t) {
        if (t == null) return "-";
        Duration d = Duration.between(t, LocalDateTime.now());
        long sn = Math.max(0, d.getSeconds());
        if (sn < 60) return sn + " sn önce";
        if (sn < 3600) return (sn / 60) + " dk önce";
        if (sn < 86400) return (sn / 3600) + " sa önce";
        return (sn / 86400) + " gün önce";
    }
}
