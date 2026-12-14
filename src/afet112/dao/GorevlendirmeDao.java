package afet112.dao;

import afet112.model.EkipTuru;
import afet112.model.Gorevlendirme;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/** Ekip - olay atama kayitlari. */
public class GorevlendirmeDao extends TemelDao {

    private static final String TEMEL_SORGU =
            "SELECT g.*, e.kod AS ekip_kodu, e.tur AS ekip_turu, h.ad AS hastane_adi "
          + "FROM gorevlendirmeler g "
          + "JOIN ekipler e ON e.id = g.ekip_id "
          + "LEFT JOIN hastaneler h ON h.id = g.hastane_id ";

    private Gorevlendirme esle(ResultSet rs) throws SQLException {
        Gorevlendirme g = new Gorevlendirme();
        g.setId(rs.getInt("id"));
        g.setOlayId(rs.getInt("olay_id"));
        g.setEkipId(rs.getInt("ekip_id"));
        g.setEkipKodu(rs.getString("ekip_kodu"));
        g.setEkipTuru(EkipTuru.valueOf(rs.getString("ekip_turu")));
        g.setAtamaZamani(zaman(rs, "atama_zamani"));
        g.setVarisZamani(zaman(rs, "varis_zamani"));
        g.setTamamlanmaZamani(zaman(rs, "tamamlanma_zamani"));
        g.setMesafeKm(rs.getDouble("mesafe_km"));
        g.setHastaneId(nullableInt(rs, "hastane_id"));
        g.setHastaneAdi(rs.getString("hastane_adi"));
        return g;
    }

    public Gorevlendirme ekle(int olayId, int ekipId, double mesafeKm) {
        Gorevlendirme g = new Gorevlendirme(0, olayId, ekipId, mesafeKm);
        int id = ekleVeIdAl(
                "INSERT INTO gorevlendirmeler (olay_id, ekip_id, atama_zamani, mesafe_km) VALUES (?, ?, ?, ?)",
                olayId, ekipId, g.getAtamaZamani(), mesafeKm);
        g.setId(id);
        return g;
    }

    public List<Gorevlendirme> olayaGoreGetir(int olayId) {
        return sorgula(TEMEL_SORGU + "WHERE g.olay_id = ? ORDER BY g.atama_zamani", this::esle, olayId);
    }

    public void varisKaydet(int gorevId) {
        calistir("UPDATE gorevlendirmeler SET varis_zamani = NOW() WHERE id = ?", gorevId);
    }

    public void tamamlanmaKaydet(int gorevId) {
        calistir("UPDATE gorevlendirmeler SET tamamlanma_zamani = NOW() WHERE id = ?", gorevId);
    }

    public void hastaneKaydet(int gorevId, int hastaneId) {
        calistir("UPDATE gorevlendirmeler SET hastane_id = ? WHERE id = ?", hastaneId, gorevId);
    }

    public int aktifGorevSayisi(int olayId) {
        return sayiSorgula("SELECT COUNT(*) FROM gorevlendirmeler WHERE olay_id = ? AND tamamlanma_zamani IS NULL",
                olayId);
    }

    /** Uygulama kapanirken yarim kalmis (tamamlanmamis) gorevleri temizler. */
    public int acikGorevleriSil() {
        return calistir("DELETE FROM gorevlendirmeler WHERE tamamlanma_zamani IS NULL");
    }
}
