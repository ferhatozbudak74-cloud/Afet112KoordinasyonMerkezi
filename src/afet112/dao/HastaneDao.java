package afet112.dao;

import afet112.model.Hastane;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Hastane tablosu CRUD ve acil yatak doluluk islemleri. */
public class HastaneDao extends TemelDao implements Dao<Hastane, Integer> {

    private final BolgeDao bolgeDao;

    public HastaneDao(BolgeDao bolgeDao) {
        this.bolgeDao = bolgeDao;
    }

    private Hastane esle(ResultSet rs) throws SQLException {
        return new Hastane(
                rs.getInt("id"),
                rs.getString("ad"),
                bolgeDao.bolgeGetir(rs.getInt("bolge_id")),
                rs.getInt("toplam_yatak"),
                rs.getInt("dolu_yatak"),
                rs.getString("telefon"));
    }

    @Override
    public List<Hastane> tumunuGetir() {
        return sorgula("SELECT * FROM hastaneler ORDER BY ad", this::esle);
    }

    @Override
    public Optional<Hastane> idIleGetir(Integer id) {
        return tekSorgula("SELECT * FROM hastaneler WHERE id = ?", this::esle, id);
    }

    public List<Hastane> musaitHastaneler() {
        return sorgula("SELECT * FROM hastaneler WHERE dolu_yatak < toplam_yatak ORDER BY ad", this::esle);
    }

    @Override
    public Hastane ekle(Hastane h) {
        int id = ekleVeIdAl(
                "INSERT INTO hastaneler (ad, bolge_id, toplam_yatak, dolu_yatak, telefon) VALUES (?, ?, ?, ?, ?)",
                h.getAd(), h.getBolge().getId(), h.getToplamYatak(), h.getDoluYatak(), h.getTelefon());
        h.setId(id);
        return h;
    }

    @Override
    public void guncelle(Hastane h) {
        calistir("UPDATE hastaneler SET ad = ?, bolge_id = ?, toplam_yatak = ?, dolu_yatak = ?, telefon = ? WHERE id = ?",
                h.getAd(), h.getBolge().getId(), h.getToplamYatak(), h.getDoluYatak(), h.getTelefon(), h.getId());
    }

    @Override
    public void sil(Integer id) {
        calistir("DELETE FROM hastaneler WHERE id = ?", id);
    }

    /** Hastaneye gelen yaralilari kapasiteyi asmadan ekler. */
    public void hastaKabul(int hastaneId, int sayi) {
        calistir("UPDATE hastaneler SET dolu_yatak = LEAST(toplam_yatak, dolu_yatak + ?) WHERE id = ?",
                sayi, hastaneId);
    }

    /** Hastaneden hasta taburcu eder (0'in altina inmez). */
    public void hastaTaburcu(int hastaneId, int sayi) {
        calistir("UPDATE hastaneler SET dolu_yatak = GREATEST(0, dolu_yatak - ?) WHERE id = ?",
                sayi, hastaneId);
    }

    public void tumYataklariSifirla() {
        calistir("UPDATE hastaneler SET dolu_yatak = 0");
    }
}
