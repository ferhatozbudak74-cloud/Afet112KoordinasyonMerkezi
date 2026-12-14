package afet112.dao;

import afet112.model.OlayDurumu;
import afet112.model.OlayTuru;
import afet112.model.OncelikSeviyesi;
import afet112.model.olay.Olay;
import afet112.model.olay.OlayFabrikasi;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/** Olay (ihbar) tablosu CRUD islemleri. */
public class OlayDao extends TemelDao implements Dao<Olay, Integer> {

    private final BolgeDao bolgeDao;

    public OlayDao(BolgeDao bolgeDao) {
        this.bolgeDao = bolgeDao;
    }

    private Olay esle(ResultSet rs) throws SQLException {
        Olay olay = OlayFabrikasi.olustur(OlayTuru.valueOf(rs.getString("tur")));
        olay.setId(rs.getInt("id"));
        olay.setOncelik(OncelikSeviyesi.valueOf(rs.getString("oncelik")));
        olay.setBolge(bolgeDao.bolgeGetir(rs.getInt("bolge_id")));
        olay.setAciklama(rs.getString("aciklama"));
        olay.setIhbarEden(rs.getString("ihbar_eden"));
        olay.setTelefon(rs.getString("telefon"));
        olay.setEtkilenenKisi(rs.getInt("etkilenen_kisi"));
        olay.setDurum(OlayDurumu.valueOf(rs.getString("durum")));
        olay.setOlusturmaZamani(zaman(rs, "olusturma_zamani"));
        olay.setKapanisZamani(zaman(rs, "kapanis_zamani"));
        olay.setKaydedenId(nullableInt(rs, "kaydeden_id"));
        return olay;
    }

    @Override
    public List<Olay> tumunuGetir() {
        return sorgula("SELECT * FROM olaylar ORDER BY olusturma_zamani DESC", this::esle);
    }

    @Override
    public Optional<Olay> idIleGetir(Integer id) {
        return tekSorgula("SELECT * FROM olaylar WHERE id = ?", this::esle, id);
    }

    /** Verilen durumlardaki olaylari getirir. Ornek: durumaGoreGetir(BEKLEMEDE, YONLENDIRILDI) */
    public List<Olay> durumaGoreGetir(OlayDurumu... durumlar) {
        String yerTutucular = Arrays.stream(durumlar).map(d -> "?").collect(Collectors.joining(","));
        return sorgula("SELECT * FROM olaylar WHERE durum IN (" + yerTutucular + ") ORDER BY olusturma_zamani",
                this::esle, (Object[]) durumlar);
    }

    public List<Olay> aktifOlaylar() {
        return durumaGoreGetir(OlayDurumu.BEKLEMEDE, OlayDurumu.YONLENDIRILDI, OlayDurumu.MUDAHALE_EDILIYOR);
    }

    @Override
    public Olay ekle(Olay olay) {
        int id = ekleVeIdAl(
                "INSERT INTO olaylar (tur, oncelik, bolge_id, aciklama, ihbar_eden, telefon, etkilenen_kisi, "
              + "durum, olusturma_zamani, kaydeden_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                olay.getTur(), olay.getOncelik(), olay.getBolge().getId(), olay.getAciklama(),
                olay.getIhbarEden(), olay.getTelefon(), olay.getEtkilenenKisi(), olay.getDurum(),
                olay.getOlusturmaZamani(), olay.getKaydedenId());
        olay.setId(id);
        return olay;
    }

    @Override
    public void guncelle(Olay olay) {
        calistir("UPDATE olaylar SET tur = ?, oncelik = ?, bolge_id = ?, aciklama = ?, ihbar_eden = ?, "
               + "telefon = ?, etkilenen_kisi = ?, durum = ?, kapanis_zamani = ? WHERE id = ?",
                olay.getTur(), olay.getOncelik(), olay.getBolge().getId(), olay.getAciklama(),
                olay.getIhbarEden(), olay.getTelefon(), olay.getEtkilenenKisi(), olay.getDurum(),
                olay.getKapanisZamani(), olay.getId());
    }

    /**
     * Kosullu durum gecisi: sadece olay hala 'eskiDurum'daysa gunceller.
     * Iki thread ayni anda guncellemeye calissa bile tutarlilik korunur.
     *
     * @return gecis yapildiysa true
     */
    public boolean durumGecisi(int olayId, OlayDurumu eskiDurum, OlayDurumu yeniDurum) {
        String kapanis = (yeniDurum == OlayDurumu.TAMAMLANDI || yeniDurum == OlayDurumu.IPTAL)
                ? ", kapanis_zamani = NOW()" : "";
        return calistir("UPDATE olaylar SET durum = ?" + kapanis + " WHERE id = ? AND durum = ?",
                yeniDurum, olayId, eskiDurum) > 0;
    }

    /** Durumu (eski durumdan bagimsiz) zorla degistirir. */
    public void durumDegistir(int olayId, OlayDurumu yeniDurum) {
        String kapanis = (yeniDurum == OlayDurumu.TAMAMLANDI || yeniDurum == OlayDurumu.IPTAL)
                ? ", kapanis_zamani = NOW()" : "";
        calistir("UPDATE olaylar SET durum = ?" + kapanis + " WHERE id = ?", yeniDurum, olayId);
    }

    @Override
    public void sil(Integer id) {
        calistir("DELETE FROM olaylar WHERE id = ?", id); // gorevlendirmeler CASCADE ile silinir
    }

    /** Uygulama kapanirken yarim kalan olaylari tekrar kuyruga alir. */
    public int yarimKalanlariBeklemeyeAl() {
        return calistir("UPDATE olaylar SET durum = 'BEKLEMEDE' WHERE durum IN ('YONLENDIRILDI','MUDAHALE_EDILIYOR')");
    }
}
