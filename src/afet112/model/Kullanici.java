package afet112.model;

import java.time.LocalDateTime;

/** Sisteme giris yapan operator veya yonetici. */
public class Kullanici {

    private int id;
    private String kullaniciAdi;
    private String sifreHash;
    private String adSoyad;
    private KullaniciRol rol;
    private LocalDateTime olusturmaZamani;

    public Kullanici() {
    }

    public Kullanici(int id, String kullaniciAdi, String sifreHash, String adSoyad, KullaniciRol rol) {
        this.id = id;
        this.kullaniciAdi = kullaniciAdi;
        this.sifreHash = sifreHash;
        this.adSoyad = adSoyad;
        this.rol = rol;
    }

    public boolean yoneticiMi() {
        return rol == KullaniciRol.YONETICI;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getKullaniciAdi() {
        return kullaniciAdi;
    }

    public void setKullaniciAdi(String kullaniciAdi) {
        this.kullaniciAdi = kullaniciAdi;
    }

    public String getSifreHash() {
        return sifreHash;
    }

    public void setSifreHash(String sifreHash) {
        this.sifreHash = sifreHash;
    }

    public String getAdSoyad() {
        return adSoyad;
    }

    public void setAdSoyad(String adSoyad) {
        this.adSoyad = adSoyad;
    }

    public KullaniciRol getRol() {
        return rol;
    }

    public void setRol(KullaniciRol rol) {
        this.rol = rol;
    }

    public LocalDateTime getOlusturmaZamani() {
        return olusturmaZamani;
    }

    public void setOlusturmaZamani(LocalDateTime olusturmaZamani) {
        this.olusturmaZamani = olusturmaZamani;
    }

    @Override
    public String toString() {
        return adSoyad + " (" + kullaniciAdi + ")";
    }
}
