package afet112.model;

/** Ekip turleri. Kisaltma, ekip kodu uretirken ve haritada kullanilir. */
public enum EkipTuru {

    AMBULANS("Ambulans", "AMB", 'A'),
    ITFAIYE("İtfaiye", "ITF", 'İ'),
    ARAMA_KURTARMA("Arama Kurtarma", "AFAD", 'K'),
    POLIS("Polis", "POL", 'P'),
    LOJISTIK_TIR("AFAD Lojistik TIR", "TIR", 'T'),
    UMKE("UMKE", "UMKE", 'U'),
    HELIKOPTER("Helikopter Ambulans", "HEL", 'H'),
    IS_MAKINESI("İş Makinesi / Yol Açma", "VINC", 'V'),
    SAHIL_GUVENLIK("Sahil Güvenlik Botu", "SG", 'S'),
    SU_ALTI_KURTARMA("Su Altı / Dalgıç", "DAL", 'D'),
    YANGIN_UCAGI("Yangın Uçağı", "UCAK", 'Y'),
    ORMAN_ARAZOZU("Orman Arazözü", "ARZ", 'O'),
    KESIF_IHA("Keşif İHA / Termal", "IHA", 'Q'),
    KBRN("KBRN Müdahale", "KBRN", 'X'),
    ENERJI_ALTYAPI("Enerji & Altyapı", "ALT", 'E');

    private final String etiket;
    private final String kodOnEki;
    private final char harf;

    EkipTuru(String etiket, String kodOnEki, char harf) {
        this.etiket = etiket;
        this.kodOnEki = kodOnEki;
        this.harf = harf;
    }

    public String getEtiket() {
        return etiket;
    }

    public String getKodOnEki() {
        return kodOnEki;
    }

    public char getHarf() {
        return harf;
    }

    @Override
    public String toString() {
        return etiket;
    }
}
