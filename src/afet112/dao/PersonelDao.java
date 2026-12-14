package afet112.dao;

import afet112.model.Personel;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Personel tablosu CRUD islemleri (LEFT JOIN ile ekip kodu da getirilir). */
public class PersonelDao extends TemelDao implements Dao<Personel, Integer> {

    private static final String TEMEL_SORGU =
            "SELECT p.*, e.kod AS ekip_kodu FROM personel p LEFT JOIN ekipler e ON e.id = p.ekip_id ";

    private Personel esle(ResultSet rs) throws SQLException {
        Personel p = new Personel(rs.getInt("id"), rs.getString("ad_soyad"), rs.getString("unvan"),
                rs.getString("telefon"), nullableInt(rs, "ekip_id"));
        p.setEkipKodu(rs.getString("ekip_kodu"));
        return p;
    }

    @Override
    public List<Personel> tumunuGetir() {
        return sorgula(TEMEL_SORGU + "ORDER BY p.ad_soyad", this::esle);
    }

    @Override
    public Optional<Personel> idIleGetir(Integer id) {
        return tekSorgula(TEMEL_SORGU + "WHERE p.id = ?", this::esle, id);
    }

    public List<Personel> ekibeGoreGetir(int ekipId) {
        return sorgula(TEMEL_SORGU + "WHERE p.ekip_id = ? ORDER BY p.ad_soyad", this::esle, ekipId);
    }

    @Override
    public Personel ekle(Personel p) {
        int id = ekleVeIdAl("INSERT INTO personel (ad_soyad, unvan, telefon, ekip_id) VALUES (?, ?, ?, ?)",
                p.getAdSoyad(), p.getUnvan(), p.getTelefon(), p.getEkipId());
        p.setId(id);
        return p;
    }

    @Override
    public void guncelle(Personel p) {
        calistir("UPDATE personel SET ad_soyad = ?, unvan = ?, telefon = ?, ekip_id = ? WHERE id = ?",
                p.getAdSoyad(), p.getUnvan(), p.getTelefon(), p.getEkipId(), p.getId());
    }

    @Override
    public void sil(Integer id) {
        calistir("DELETE FROM personel WHERE id = ?", id);
    }

    public List<String> unvanlar() {
        return sorgula("SELECT DISTINCT unvan FROM personel ORDER BY unvan", rs -> rs.getString(1));
    }
}
