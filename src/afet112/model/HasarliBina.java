package afet112.model;

import java.time.LocalDateTime;

/**
 * Haritada uydu katmani uzerinde konumlandirilan ve MySQL hasarli_binalar
 * tablosunda tutulan hasarli / yikik bina kaydi.
 */
public class HasarliBina {

    private int id;
    private Integer olayId;
    private Bolge bolge;
    private String binaAdi;
    private int katSayisi;
    private double haritaX;
    private double haritaY;
    private BinaHasarDurumu durum;
    private int mahsurKisi;
    private LocalDateTime kayitZamani;

    public HasarliBina() {
    }

    public HasarliBina(int id, Integer olayId, Bolge bolge, String binaAdi, int katSayisi,
                       double haritaX, double haritaY, BinaHasarDurumu durum,
                       int mahsurKisi, LocalDateTime kayitZamani) {
        this.id = id;
        this.olayId = olayId;
        this.bolge = bolge;
        this.binaAdi = binaAdi;
        this.katSayisi = katSayisi;
        this.haritaX = haritaX;
        this.haritaY = haritaY;
        this.durum = durum;
        this.mahsurKisi = mahsurKisi;
        this.kayitZamani = kayitZamani;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public Integer getOlayId() {
        return olayId;
    }

    public void setOlayId(Integer olayId) {
        this.olayId = olayId;
    }

    public Bolge getBolge() {
        return bolge;
    }

    public void setBolge(Bolge bolge) {
        this.bolge = bolge;
    }

    public String getBinaAdi() {
        return binaAdi;
    }

    public void setBinaAdi(String binaAdi) {
        this.binaAdi = binaAdi;
    }

    public int getKatSayisi() {
        return katSayisi;
    }

    public void setKatSayisi(int katSayisi) {
        this.katSayisi = katSayisi;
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

    public BinaHasarDurumu getDurum() {
        return durum;
    }

    public void setDurum(BinaHasarDurumu durum) {
        this.durum = durum;
    }

    public int getMahsurKisi() {
        return mahsurKisi;
    }

    public void setMahsurKisi(int mahsurKisi) {
        this.mahsurKisi = mahsurKisi;
    }

    public LocalDateTime getKayitZamani() {
        return kayitZamani;
    }

    public void setKayitZamani(LocalDateTime kayitZamani) {
        this.kayitZamani = kayitZamani;
    }

    @Override
    public String toString() {
        return binaAdi + " (" + (bolge != null ? bolge.getAd() : "-") + " — " + durum + ")";
    }
}
