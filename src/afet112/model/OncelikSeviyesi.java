package afet112.model;

/**
 * Olay oncelik seviyeleri (triyaj).
 * Her seviyenin bir puani (siralama icin) ve mudahale suresi katsayisi vardir.
 */
public enum OncelikSeviyesi {

    KRITIK("Kritik", 4, 1.3),
    YUKSEK("Yüksek", 3, 1.15),
    ORTA("Orta", 2, 1.0),
    DUSUK("Düşük", 1, 0.85);

    private final String etiket;
    private final int puan;
    private final double sureKatsayisi;

    OncelikSeviyesi(String etiket, int puan, double sureKatsayisi) {
        this.etiket = etiket;
        this.puan = puan;
        this.sureKatsayisi = sureKatsayisi;
    }

    public String getEtiket() {
        return etiket;
    }

    public int getPuan() {
        return puan;
    }

    public double getSureKatsayisi() {
        return sureKatsayisi;
    }

    @Override
    public String toString() {
        return etiket;
    }
}
