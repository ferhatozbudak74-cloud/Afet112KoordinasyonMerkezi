package afet112.model;

/**
 * Iki bolge arasindaki yol (grafin kenari). Cift yonlu kabul edilir.
 * Java 16+ "record" yapisi: degismez (immutable) veri tasiyici sinif.
 */
public record BolgeBaglantisi(Bolge bolge1, Bolge bolge2, double mesafeKm, String aciklama, boolean kapali) {

    public BolgeBaglantisi(Bolge bolge1, Bolge bolge2, double mesafeKm, String aciklama) {
        this(bolge1, bolge2, mesafeKm, aciklama, false);
    }

    /** Kopru veya tunel gibi su ustunden/altindan gecen baglanti mi? */
    public boolean denizGecisiMi() {
        if (aciklama == null) return false;
        String a = aciklama.toLowerCase();
        return a.contains("kopru") || a.contains("köprü") || a.contains("tunel") || a.contains("tünel");
    }

    public String gorunenAd() {
        String yol = bolge1.getAd() + " ↔ " + bolge2.getAd();
        return (aciklama != null && !aciklama.isBlank()) ? aciklama + " (" + yol + ")" : yol;
    }
}
