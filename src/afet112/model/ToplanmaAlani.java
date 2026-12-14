package afet112.model;

import java.util.Objects;

/**
 * Deprem, tsunami veya yangin sonrasi tahliye edilen vatandaslarin barindirildigi
 * acil toplanma alani ve cadir kenti modeli.
 */
public class ToplanmaAlani {

    private int id;
    private String ad;
    private Bolge bolge;
    private double haritaX;
    private double haritaY;
    private int kapasite;
    private int doluKisi;
    private int cadirSayisi;

    public ToplanmaAlani() {
    }

    public ToplanmaAlani(int id, String ad, Bolge bolge, double haritaX, double haritaY,
                         int kapasite, int doluKisi, int cadirSayisi) {
        this.id = id;
        this.ad = ad;
        this.bolge = Objects.requireNonNull(bolge, "Toplanma alanı bölgesi boş olamaz");
        this.haritaX = haritaX;
        this.haritaY = haritaY;
        this.kapasite = Math.max(1, kapasite);
        this.doluKisi = Math.max(0, Math.min(this.kapasite, doluKisi));
        this.cadirSayisi = Math.max(0, cadirSayisi);
    }

    public int bosKapasite() {
        return Math.max(0, kapasite - doluKisi);
    }

    public boolean musaitMi() {
        return bosKapasite() > 0;
    }

    public int dolulukYuzdesi() {
        if (kapasite <= 0) return 100;
        return (int) Math.round((doluKisi * 100.0) / kapasite);
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getAd() {
        return ad;
    }

    public void setAd(String ad) {
        this.ad = ad;
    }

    public Bolge getBolge() {
        return bolge;
    }

    public void setBolge(Bolge bolge) {
        this.bolge = Objects.requireNonNull(bolge);
    }

    public double getHaritaX() {
        return haritaX;
    }

    public void setHaritaX(double haritaX) {
        this.haritaX = haritaX;
    }

    public double getHaritaY() {
        return haritaY;
    }

    public void setHaritaY(double haritaY) {
        this.haritaY = haritaY;
    }

    public int getKapasite() {
        return kapasite;
    }

    public void setKapasite(int kapasite) {
        this.kapasite = Math.max(1, kapasite);
    }

    public int getDoluKisi() {
        return doluKisi;
    }

    public void setDoluKisi(int doluKisi) {
        this.doluKisi = Math.max(0, doluKisi);
    }

    public int getCadirSayisi() {
        return cadirSayisi;
    }

    public void setCadirSayisi(int cadirSayisi) {
        this.cadirSayisi = Math.max(0, cadirSayisi);
    }

    @Override
    public String toString() {
        return ad + " (" + bolge + " — " + doluKisi + "/" + kapasite + ")";
    }
}
