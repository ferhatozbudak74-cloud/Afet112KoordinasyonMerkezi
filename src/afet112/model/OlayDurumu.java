package afet112.model;

/** Bir olayin yasam dongusu: BEKLEMEDE -> YONLENDIRILDI -> MUDAHALE_EDILIYOR -> TAMAMLANDI */
public enum OlayDurumu {

    BEKLEMEDE("Beklemede"),
    YONLENDIRILDI("Yönlendirildi"),
    MUDAHALE_EDILIYOR("Müdahale Ediliyor"),
    TAMAMLANDI("Tamamlandı"),
    IPTAL("İptal");

    private final String etiket;

    OlayDurumu(String etiket) {
        this.etiket = etiket;
    }

    /** Olay hala acik mi (kapanmamis mi)? */
    public boolean aktifMi() {
        return this == BEKLEMEDE || this == YONLENDIRILDI || this == MUDAHALE_EDILIYOR;
    }

    public String getEtiket() {
        return etiket;
    }

    @Override
    public String toString() {
        return etiket;
    }
}
