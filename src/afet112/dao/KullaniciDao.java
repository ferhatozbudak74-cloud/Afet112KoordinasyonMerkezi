package afet112.dao;

import afet112.model.Kullanici;
import afet112.model.KullaniciRol;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Kullanici tablosu CRUD islemleri. */
public class KullaniciDao extends TemelDao implements Dao<Kullanici, Integer> {

    private Kullanici esle(ResultSet rs) throws SQLException {
        Kullanici k = new Kullanici(rs.getInt("id"), rs.getString("kullanici_adi"), rs.getString("sifre_hash"),
                rs.getString("ad_soyad"), KullaniciRol.valueOf(rs.getString("rol")));
        k.setOlusturmaZamani(zaman(rs, "olusturma_zamani"));
        return k;
    }

    @Override
    public List<Kullanici> tumunuGetir() {
        return sorgula("SELECT * FROM kullanicilar ORDER BY kullanici_adi", this::esle);
    }

    @Override
    public Optional<Kullanici> idIleGetir(Integer id) {
        return tekSorgula("SELECT * FROM kullanicilar WHERE id = ?", this::esle, id);
    }

    public Optional<Kullanici> kullaniciAdiIleGetir(String kullaniciAdi) {
        return tekSorgula("SELECT * FROM kullanicilar WHERE kullanici_adi = ?", this::esle, kullaniciAdi);
    }

    @Override
    public Kullanici ekle(Kullanici k) {
        int id = ekleVeIdAl("INSERT INTO kullanicilar (kullanici_adi, sifre_hash, ad_soyad, rol) VALUES (?, ?, ?, ?)",
                k.getKullaniciAdi(), k.getSifreHash(), k.getAdSoyad(), k.getRol());
        k.setId(id);
        return k;
    }

    @Override
    public void guncelle(Kullanici k) {
        calistir("UPDATE kullanicilar SET kullanici_adi = ?, ad_soyad = ?, rol = ? WHERE id = ?",
                k.getKullaniciAdi(), k.getAdSoyad(), k.getRol(), k.getId());
    }

    public void sifreGuncelle(int id, String sifreHash) {
        calistir("UPDATE kullanicilar SET sifre_hash = ? WHERE id = ?", sifreHash, id);
    }

    @Override
    public void sil(Integer id) {
        calistir("DELETE FROM kullanicilar WHERE id = ?", id);
    }

    public int yoneticiSayisi() {
        return sayiSorgula("SELECT COUNT(*) FROM kullanicilar WHERE rol = 'YONETICI'");
    }
}
