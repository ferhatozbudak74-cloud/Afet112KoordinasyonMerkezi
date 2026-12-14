package afet112.model;

import java.util.Objects;

/** Acil servis yatak kapasitesine sahip hastane modeli. */
public class Hastane {

    private int id;
    private String ad;
    private Bolge bolge;
    private int toplamYatak;
    private int doluYatak;
    private String telefon;

    public Hastane() {
    }

    public Hastane(int id, String ad, Bolge bolge, int toplamYatak, int doluYatak, String telefon) {
        this.id = id;
        this.ad = ad;
        this.bolge = Objects.requireNonNull(bolge, "Hastane bölgesi boş olamaz");
        this.toplamYatak = toplamYatak;
        this.doluYatak = doluYatak;
        this.telefon = telefon;
    }

    public int bosYatak() {
        return Math.max(0, toplamYatak - doluYatak);
    }

    public boolean musaitMi() {
        return bosYatak() > 0;
    }

    public int dolulukYuzdesi() {
        if (toplamYatak <= 0) return 100;
        return (int) Math.round((doluYatak * 100.0) / toplamYatak);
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

    public int getToplamYatak() {
        return toplamYatak;
    }

    public void setToplamYatak(int toplamYatak) {
        this.toplamYatak = toplamYatak;
    }

    public int getDoluYatak() {
        return doluYatak;
    }

    public void setDoluYatak(int doluYatak) {
        this.doluYatak = doluYatak;
    }

    public String getTelefon() {
        return telefon;
    }

    public void setTelefon(String telefon) {
        this.telefon = telefon;
    }

    @Override
    public String toString() {
        return ad + " (" + bolge + " — Boş: " + bosYatak() + "/" + toplamYatak + ")";
    }
}
