package afet112.dao;

import afet112.model.ToplanmaAlani;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Acil toplanma alanlari ve cadir kentleri icin MySQL CRUD islemleri. */
public class ToplanmaAlaniDao extends TemelDao implements Dao<ToplanmaAlani, Integer> {

    private final BolgeDao bolgeDao;

    public ToplanmaAlaniDao(BolgeDao bolgeDao) {
        this.bolgeDao = bolgeDao;
    }

    private ToplanmaAlani esle(ResultSet rs) throws SQLException {
        return new ToplanmaAlani(
                rs.getInt("id"),
                rs.getString("ad"),
                bolgeDao.bolgeGetir(rs.getInt("bolge_id")),
                rs.getDouble("harita_x"),
                rs.getDouble("harita_y"),
                rs.getInt("kapasite"),
                rs.getInt("dolu_kisi"),
                rs.getInt("cadir_sayisi"));
    }

    @Override
    public List<ToplanmaAlani> tumunuGetir() {
        return sorgula("SELECT * FROM toplanma_alanlari ORDER BY ad", this::esle);
    }

    @Override
    public Optional<ToplanmaAlani> idIleGetir(Integer id) {
        return tekSorgula("SELECT * FROM toplanma_alanlari WHERE id = ?", this::esle, id);
    }

    @Override
    public ToplanmaAlani ekle(ToplanmaAlani a) {
        int id = ekleVeIdAl(
                "INSERT INTO toplanma_alanlari (ad, bolge_id, harita_x, harita_y, kapasite, dolu_kisi, cadir_sayisi) "
              + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                a.getAd(), a.getBolge().getId(), a.getHaritaX(), a.getHaritaY(),
                a.getKapasite(), a.getDoluKisi(), a.getCadirSayisi());
        a.setId(id);
        return a;
    }

    @Override
    public void guncelle(ToplanmaAlani a) {
        calistir("UPDATE toplanma_alanlari SET ad = ?, bolge_id = ?, harita_x = ?, harita_y = ?, "
               + "kapasite = ?, dolu_kisi = ?, cadir_sayisi = ? WHERE id = ?",
                a.getAd(), a.getBolge().getId(), a.getHaritaX(), a.getHaritaY(),
                a.getKapasite(), a.getDoluKisi(), a.getCadirSayisi(), a.getId());
    }

    @Override
    public void sil(Integer id) {
        calistir("DELETE FROM toplanma_alanlari WHERE id = ?", id);
    }

    public void vatandasYerlestir(int id, int kisi) {
        if (kisi <= 0) return;
        calistir("UPDATE toplanma_alanlari SET dolu_kisi = LEAST(kapasite, dolu_kisi + ?) WHERE id = ?",
                kisi, id);
    }

    public void cadirKur(int id, int ekCadir, int ekKapasite) {
        calistir("UPDATE toplanma_alanlari SET cadir_sayisi = cadir_sayisi + ?, kapasite = kapasite + ? WHERE id = ?",
                Math.max(0, ekCadir), Math.max(0, ekKapasite), id);
    }

    public void tumunuSifirla() {
        calistir("UPDATE toplanma_alanlari SET dolu_kisi = 0");
    }
}
