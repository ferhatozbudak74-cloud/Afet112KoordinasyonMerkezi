package afet112.dao;

import afet112.model.BinaHasarDurumu;
import afet112.model.Bolge;
import afet112.model.HasarliBina;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** MySQL hasarli_binalar tablosu uzerinde CRUD ve kurtarma durumu sorgulari. */
public class HasarliBinaDao extends TemelDao {

    private static final String TEMEL_SECIM =
            "SELECT id, olay_id, bolge_id, bina_adi, kat_sayisi, harita_x, harita_y, durum, mahsur_kisi, kayit_zamani "
          + "FROM hasarli_binalar ";

    private static final String SIRA =
            " ORDER BY CASE durum "
          + "WHEN 'YIKIK' THEN 1 "
          + "WHEN 'AGIR_HASARLI' THEN 2 "
          + "WHEN 'ORTA_HASARLI' THEN 3 "
          + "ELSE 4 END, mahsur_kisi DESC, id ASC";

    private final BolgeDao bolgeDao;

    public HasarliBinaDao(BolgeDao bolgeDao) {
        this.bolgeDao = bolgeDao;
    }

    public List<HasarliBina> tumunuGetir() {
        return sorgula(TEMEL_SECIM + SIRA, this::esle);
    }

    public List<HasarliBina> bolgeyeGoreGetir(int bolgeId) {
        return sorgula(TEMEL_SECIM + "WHERE bolge_id = ? " + SIRA, this::esle, bolgeId);
    }

    public List<HasarliBina> aktifHasarliBinalar() {
        return sorgula(TEMEL_SECIM + "WHERE durum <> 'TAHLIYE_EDILDI' " + SIRA, this::esle);
    }

    public Optional<HasarliBina> idIleGetir(int id) {
        return tekSorgula(TEMEL_SECIM + "WHERE id = ?", this::esle, id);
    }

    public HasarliBina ekle(HasarliBina b) {
        String sql = "INSERT INTO hasarli_binalar "
                   + "(olay_id, bolge_id, bina_adi, kat_sayisi, harita_x, harita_y, durum, mahsur_kisi) "
                   + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        int id = ekleVeIdAl(sql,
                b.getOlayId(),
                b.getBolge().getId(),
                b.getBinaAdi(),
                b.getKatSayisi(),
                b.getHaritaX(),
                b.getHaritaY(),
                b.getDurum().name(),
                b.getMahsurKisi());
        b.setId(id);
        if (b.getKayitZamani() == null) {
            b.setKayitZamani(LocalDateTime.now());
        }
        return b;
    }

    public void durumGuncelle(int id, BinaHasarDurumu yeniDurum, int mahsurKisi) {
        calistir("UPDATE hasarli_binalar SET durum = ?, mahsur_kisi = ? WHERE id = ?",
                yeniDurum.name(), Math.max(0, mahsurKisi), id);
    }

    public int olayBinalariniTahliyeEt(int olayId) {
        return calistir("UPDATE hasarli_binalar SET durum = 'TAHLIYE_EDILDI', mahsur_kisi = 0 "
                      + "WHERE olay_id = ? AND durum <> 'TAHLIYE_EDILDI'", olayId);
    }

    public void sil(int id) {
        calistir("DELETE FROM hasarli_binalar WHERE id = ?", id);
    }

    public void tumunuTemizle() {
        calistir("DELETE FROM hasarli_binalar");
    }

    private HasarliBina esle(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        int olayIdRaw = rs.getInt("olay_id");
        Integer olayId = rs.wasNull() ? null : olayIdRaw;
        int bolgeId = rs.getInt("bolge_id");
        Bolge bolge = bolgeDao.bolgeGetir(bolgeId);
        String ad = rs.getString("bina_adi");
        int kat = rs.getInt("kat_sayisi");
        double hx = rs.getDouble("harita_x");
        double hy = rs.getDouble("harita_y");
        BinaHasarDurumu durum = BinaHasarDurumu.valueOf(rs.getString("durum"));
        int mahsur = rs.getInt("mahsur_kisi");
        Timestamp ts = rs.getTimestamp("kayit_zamani");
        LocalDateTime zaman = ts == null ? LocalDateTime.now() : ts.toLocalDateTime();
        return new HasarliBina(id, olayId, bolge, ad, kat, hx, hy, durum, mahsur, zaman);
    }
}
