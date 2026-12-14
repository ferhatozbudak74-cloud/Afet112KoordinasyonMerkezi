package afet112.model;

import java.util.Locale;

/**
 * Orman yanginlarinin cikis sebebi ve sebebe bagli operasyonel ozellikler.
 */
public enum YanginSebebi {

    KUNDAKLAMA("Kundaklama (Sabotaj Şüphesi)", true,
            "Kundaklama şüphesi — olay yeri güvenliği ve tahkikat için Polis sevk edilir."),
    MANGAL_PIKNIK("Mangal / Piknik Ateşi", false,
            "Kontrolsüz piknik/mangal ateşi kuru otlara sıçradı."),
    CAM_SISE("Cam Şişe (Mercek Etkisi)", false,
            "Güneş ışığının cam yüzeyden kırılmasıyla kuru çam iğneleri tutuştu."),
    ANIZ_SIGARA("Sigara İzmariti / Anız", false,
            "Yol kenarındaki kuru örtüden orman hattına sıçrayan alevler."),
    YILDIRIM("Yıldırım / Enerji Hattı", false,
            "Sarp orman tepesinde başlayan yangın — havadan uçak müdahalesi kritik.");

    private static final Locale TR = Locale.forLanguageTag("tr");

    private final String etiket;
    private final boolean polisGerekli;
    private final String kisaAciklama;

    YanginSebebi(String etiket, boolean polisGerekli, String kisaAciklama) {
        this.etiket = etiket;
        this.polisGerekli = polisGerekli;
        this.kisaAciklama = kisaAciklama;
    }

    public String getEtiket() {
        return etiket;
    }

    public boolean isPolisGerekli() {
        return polisGerekli;
    }

    public String getKisaAciklama() {
        return kisaAciklama;
    }

    /** Aciklama metninden yangin cikis sebebini tespit eder. */
    public static YanginSebebi tespitEt(String aciklama) {
        if (aciklama == null || aciklama.isBlank()) return MANGAL_PIKNIK;
        String low = aciklama.toLowerCase(TR);
        if (low.contains("kundak") || low.contains("sabotaj")) return KUNDAKLAMA;
        if (low.contains("şişe") || low.contains("sise") || low.contains("mercek")) return CAM_SISE;
        if (low.contains("yıldırım") || low.contains("yildirim") || low.contains("enerji")) return YILDIRIM;
        if (low.contains("izmarit") || low.contains("sigara") || low.contains("anız") || low.contains("aniz")) {
            return ANIZ_SIGARA;
        }
        if (low.contains("mangal") || low.contains("piknik")) return MANGAL_PIKNIK;
        return MANGAL_PIKNIK;
    }

    @Override
    public String toString() {
        return etiket;
    }
}
