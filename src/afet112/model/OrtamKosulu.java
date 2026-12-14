package afet112.model;

import afet112.model.ekip.Ekip;

/**
 * Harita ve Dijkstra maliyetlerini dinamik olarak etkileyen canli trafik & hava durumu modu.
 */
public enum OrtamKosulu {

    NORMAL("Normal", 1.0, 1.0, 0, "Standart yol ve hava koşulları"),
    YOGUN_TRAFIK("Yoğun Trafik", 1.20, 2.20, 0,
            "E-5, TEM ve 15 Temmuz Köprüsü yoğun (x2.2) — Dijkstra alternatif rotaya sapar"),
    FIRTINA_POYRAZ("Fırtına & Poyraz", 1.25, 1.60, 58,
            "58 km/sa poyraz: orman yangını büyür ve komşu ormana sıçrayabilir");

    private final String etiket;
    private final double normalYolCarpani;
    private final double darbogazCarpani;
    private final int ruzgarKmSa;
    private final String aciklama;

    OrtamKosulu(String etiket, double normalYolCarpani, double darbogazCarpani,
                int ruzgarKmSa, String aciklama) {
        this.etiket = etiket;
        this.normalYolCarpani = normalYolCarpani;
        this.darbogazCarpani = darbogazCarpani;
        this.ruzgarKmSa = ruzgarKmSa;
        this.aciklama = aciklama;
    }

    public String getEtiket() {
        return etiket;
    }

    public double getNormalYolCarpani() {
        return normalYolCarpani;
    }

    public double getDarbogazCarpani() {
        return darbogazCarpani;
    }

    public int getRuzgarKmSa() {
        return ruzgarKmSa;
    }

    public String getAciklama() {
        return aciklama;
    }

    /** Ortam kosulunun verilen ekibin seyahat suresine etkisini dondurur. */
    public double seyahatCarpani(Ekip ekip) {
        if (this == NORMAL) {
            return 1.0;
        }
        if (this == YOGUN_TRAFIK) {
            return (ekip != null && ekip.karayolundanBagimsizMi()) ? 1.0 : 1.35;
        }
        if (ekip != null && ekip.havaAraciMi()) {
            return 1.30;
        }
        if (ekip != null && ekip.denizAraciMi()) {
            return 1.25;
        }
        return 1.20;
    }

    @Override
    public String toString() {
        return etiket;
    }
}
