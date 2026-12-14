package afet112.dao;

import afet112.model.EkipDurumu;
import afet112.model.EkipTuru;
import afet112.model.ekip.Ekip;
import afet112.model.ekip.EkipFabrikasi;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Ekip tablosu CRUD islemleri. Silme islemi "soft delete" (aktif=0) olarak yapilir. */
public class EkipDao extends TemelDao implements Dao<Ekip, Integer> {

    private static final String TEMEL_SORGU =
            "SELECT e.*, (SELECT COUNT(*) FROM personel p WHERE p.ekip_id = e.id) AS personel_sayisi "
          + "FROM ekipler e WHERE e.aktif = 1 ";

    private final BolgeDao bolgeDao;

    public EkipDao(BolgeDao bolgeDao) {
        this.bolgeDao = bolgeDao;
    }

    private Ekip esle(ResultSet rs) throws SQLException {
        EkipTuru tur = EkipTuru.valueOf(rs.getString("tur"));
        Ekip ekip = EkipFabrikasi.olustur(tur, rs.getInt("id"), rs.getString("kod"),
                bolgeDao.bolgeGetir(rs.getInt("merkez_bolge_id")));
        ekip.setKonumBolge(bolgeDao.bolgeGetir(rs.getInt("konum_bolge_id")));
        ekip.setDurum(EkipDurumu.valueOf(rs.getString("durum")));
        ekip.setPersonelSayisi(rs.getInt("personel_sayisi"));
        return ekip;
    }

    @Override
    public List<Ekip> tumunuGetir() {
        return sorgula(TEMEL_SORGU + "ORDER BY e.tur, e.kod", this::esle);
    }

    @Override
    public Optional<Ekip> idIleGetir(Integer id) {
        return tekSorgula(TEMEL_SORGU + "AND e.id = ?", this::esle, id);
    }

    public List<Ekip> musaitEkipler() {
        return sorgula(TEMEL_SORGU + "AND e.durum = 'MUSAIT' ORDER BY e.kod", this::esle);
    }

    public boolean kodKullaniliyorMu(String kod, int haricId) {
        return sayiSorgula("SELECT COUNT(*) FROM ekipler WHERE kod = ? AND id <> ?", kod, haricId) > 0;
    }

    @Override
    public Ekip ekle(Ekip ekip) {
        int id = ekleVeIdAl(
                "INSERT INTO ekipler (kod, tur, merkez_bolge_id, konum_bolge_id, durum) VALUES (?, ?, ?, ?, ?)",
                ekip.getKod(), ekip.getTur(), ekip.getMerkezBolge().getId(),
                ekip.getMerkezBolge().getId(), ekip.getDurum());
        ekip.setId(id);
        return ekip;
    }

    @Override
    public void guncelle(Ekip ekip) {
        calistir("UPDATE ekipler SET kod = ?, tur = ?, merkez_bolge_id = ? WHERE id = ?",
                ekip.getKod(), ekip.getTur(), ekip.getMerkezBolge().getId(), ekip.getId());
        // ekip merkezdeyse konumunu da yeni merkeze tasi
        calistir("UPDATE ekipler SET konum_bolge_id = merkez_bolge_id WHERE id = ? AND durum IN ('MUSAIT','BAKIMDA')",
                ekip.getId());
    }

    /** Simulasyon tarafindan cagrilir: durum ve anlik konumu gunceller. */
    public void durumGuncelle(Ekip ekip) {
        calistir("UPDATE ekipler SET durum = ?, konum_bolge_id = ? WHERE id = ?",
                ekip.getDurum(), ekip.getKonumBolge().getId(), ekip.getId());
    }

    /** Soft delete: kayit silinmez, gecmis gorevlendirmeler korunur. */
    @Override
    public void sil(Integer id) {
        calistir("UPDATE ekipler SET aktif = 0, kod = CONCAT(kod, '-SILINDI-', id) WHERE id = ?", id);
        calistir("UPDATE personel SET ekip_id = NULL WHERE ekip_id = ?", id);
    }

    /** Uygulama yeniden basladiginda yarim kalan gorevlerdeki ekipleri merkeze alir. */
    public int gorevdekileriSifirla() {
        return calistir("UPDATE ekipler SET durum = 'MUSAIT', konum_bolge_id = merkez_bolge_id "
                      + "WHERE durum IN ('GOREVE_GIDIYOR','OLAY_YERINDE','HASTANEYE_NAKL','DONUYOR')");
    }
}
