package afet112.model;

/**
 * Deprem veya afet sonrasi ilcelerdeki binalarin hasar ve tahliye durumu.
 */
public enum BinaHasarDurumu {

    YIKIK("Yıkık / Enkaz", 3),
    AGIR_HASARLI("Ağır Hasarlı", 2),
    ORTA_HASARLI("Orta Hasarlı", 1),
    TAHLIYE_EDILDI("Tahliye / Kurtarıldı", 0);

    private final String etiket;
    private final int siddetSirasi;

    BinaHasarDurumu(String etiket, int siddetSirasi) {
        this.etiket = etiket;
        this.siddetSirasi = siddetSirasi;
    }

    public String getEtiket() {
        return etiket;
    }

    public int getSiddetSirasi() {
        return siddetSirasi;
    }

    public boolean aktifHasarMi() {
        return this != TAHLIYE_EDILDI;
    }

    @Override
    public String toString() {
        return etiket;
    }
}
