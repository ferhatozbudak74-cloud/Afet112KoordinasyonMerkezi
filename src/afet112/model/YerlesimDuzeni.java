package afet112.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Her ilce icin kara sinirlari icinde kalacak sekilde deterministik
 * minyatur uydu bina/ev yerlesimi uretir.
 */
public final class YerlesimDuzeni {

    public record BinaSlot(double x, double y, int genislik, int yukseklik,
                           int katSayisi, boolean apartman, String ornekAd) {
    }

    private static final int ILCE_BINA_SAYISI = 18;
    private static final String[] BINA_ADLARI = {
            "Güneş Apt.", "Marmara Sitesi A", "Çınar Konutları", "Yıldız Plaza",
            "Deniz Evleri", "Ihlamur Apt.", "Kardelen Blok", "Zümrüt Apt.",
            "Boğaz Konakları", "Palmiye Sitesi", "Lalezar Apt.", "Sedir Evleri",
            "Akasya Apt.", "Poyraz İş Merkezi", "Martı Apt.", "Defne Sitesi",
            "Okyanus Apt.", "Meşe Konutları"
    };

    private static final Map<Integer, List<BinaSlot>> ONBELLEK = new ConcurrentHashMap<>();

    private YerlesimDuzeni() {
    }

    /** Verilen ilce icin 18 deterministik kara-ici bina koordinati dondurur. */
    public static List<BinaSlot> binaSlotlari(Bolge bolge) {
        if (bolge == null) return List.of();
        return ONBELLEK.computeIfAbsent(bolge.getId(), id -> uret(bolge));
    }

    private static List<BinaSlot> uret(Bolge bolge) {
        double[] sinir = karaSiniri(bolge.getId()); // {minDx, maxDx, minDy, maxDy}
        Random rnd = new Random(bolge.getId() * 7919L + 1337L);
        List<BinaSlot> liste = new ArrayList<>(ILCE_BINA_SAYISI);

        int deneme = 0;
        while (liste.size() < ILCE_BINA_SAYISI && deneme < 600) {
            deneme++;
            double dx = sinir[0] + rnd.nextDouble() * (sinir[1] - sinir[0]);
            double dy = sinir[2] + rnd.nextDouble() * (sinir[3] - sinir[2]);
            // Ilce merkez dairesine cok yakin olma
            if (Math.hypot(dx, dy) < 17.5) continue;

            double hx = bolge.getX() + dx;
            double hy = bolge.getY() + dy;

            boolean cakisiyor = false;
            for (BinaSlot s : liste) {
                if (Math.hypot(s.x() - hx, s.y() - hy) < 9.2) {
                    cakisiyor = true;
                    break;
                }
            }
            if (cakisiyor) continue;

            int idx = liste.size();
            boolean apartman = (idx % 3 != 0);
            int kat = apartman ? (4 + rnd.nextInt(5)) : (1 + rnd.nextInt(2));
            int w = apartman ? (6 + rnd.nextInt(3)) : 5;
            int h = apartman ? (6 + rnd.nextInt(3)) : 5;
            String ad = BINA_ADLARI[idx % BINA_ADLARI.length];
            liste.add(new BinaSlot(hx, hy, w, h, kat, apartman, ad));
        }

        // Emniyet agi: nadir sinirlarda eksik kalirsa gevsek aralikla tamamla
        while (liste.size() < ILCE_BINA_SAYISI) {
            double aci = (2 * Math.PI * liste.size()) / ILCE_BINA_SAYISI;
            double dx = Math.max(sinir[0], Math.min(sinir[1], Math.cos(aci) * 24.0));
            double dy = Math.max(sinir[2], Math.min(sinir[3], Math.sin(aci) * 20.0));
            int idx = liste.size();
            boolean apartman = (idx % 3 != 0);
            liste.add(new BinaSlot(
                    bolge.getX() + dx,
                    bolge.getY() + dy,
                    apartman ? 7 : 5,
                    apartman ? 7 : 5,
                    apartman ? 5 : 2,
                    apartman,
                    BINA_ADLARI[idx % BINA_ADLARI.length]));
        }
        return List.copyOf(liste);
    }

    /** Ilce merkezine gore denize/Bogaza tasmayan guvenli ofset dikdortgeni. */
    private static double[] karaSiniri(int bolgeId) {
        return switch (bolgeId) {
            case 1 -> new double[]{-44, 22, -10, 42};  // Sariyer
            case 2 -> new double[]{-56, 56, -44, 44};  // Basaksehir
            case 3 -> new double[]{-42, 42, -34, 36};  // Sisli
            case 4 -> new double[]{-36, 12, -28, 26};  // Besiktas
            case 5 -> new double[]{-30, 24, -32, 6};   // Beyoglu
            case 6 -> new double[]{-38, 34, -10, 26};  // Fatih
            case 7 -> new double[]{-46, 40, -38, 14};  // Bakirkoy
            case 8 -> new double[]{-30, 50, -44, 42};  // Esenyurt
            case 9 -> new double[]{-12, 48, -34, 34};  // Uskudar
            case 10 -> new double[]{-54, 54, -42, 42}; // Umraniye
            case 11 -> new double[]{-16, 48, -36, 18}; // Kadikoy
            case 12 -> new double[]{-50, 50, -38, 38}; // Atasehir
            case 13 -> new double[]{-38, 42, -38, 16}; // Maltepe
            case 14 -> new double[]{-38, 42, -36, 16}; // Kartal
            case 15 -> new double[]{-38, 42, -38, 16}; // Pendik
            default -> new double[]{-40, 40, -35, 35};
        };
    }
}
