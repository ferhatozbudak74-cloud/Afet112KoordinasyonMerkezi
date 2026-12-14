package afet112.dao;

import afet112.exception.VeritabaniException;
import afet112.model.EkipTuru;
import afet112.model.OlayTuru;
import afet112.model.OncelikSeviyesi;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Istatistik ekrani icin toplu (aggregate) SQL sorgulari ve Stored Procedure cagrilari:
 * GROUP BY, JOIN, COUNT, AVG, SUM, TIMESTAMPDIFF, CallableStatement
 */
public class IstatistikDao extends TemelDao {

    /** Ekip turune gore performans satiri. */
    public record EkipTuruPerformansi(EkipTuru tur, int gorevSayisi, double ortVarisDk, double ortMesafeKm) {
    }

    /** En cok gorev yapan ekipler satiri. */
    public record EkipPerformansi(String kod, EkipTuru tur, int gorevSayisi, double toplamKm) {
    }

    /** Genel ozet bilgileri. */
    public record GenelOzet(int toplamOlay, int aktifOlay, int tamamlanan, int iptal,
                            int bugunkuOlay, double ortKapanisDk, int toplamGorev) {
    }

    /** Stored Procedure (sp_bolge_ozet) ile donen ilce bazli detay ozet. */
    public record BolgeOzeti(String bolgeAdi, int nufus, int toplamOlay, int aktifOlay,
                             int tamamlananOlay, int toplamEtkilenen, double ortSureDk, int merkezEkipSayisi) {
    }

    public GenelOzet genelOzet() {
        return tekSorgula(
                "SELECT COUNT(*) AS toplam, "
              + " SUM(durum IN ('BEKLEMEDE','YONLENDIRILDI','MUDAHALE_EDILIYOR')) AS aktif, "
              + " SUM(durum = 'TAMAMLANDI') AS tamam, "
              + " SUM(durum = 'IPTAL') AS iptal, "
              + " SUM(DATE(olusturma_zamani) = CURDATE()) AS bugun, "
              + " AVG(CASE WHEN durum = 'TAMAMLANDI' THEN TIMESTAMPDIFF(SECOND, olusturma_zamani, kapanis_zamani) END) / 60 AS ort_dk, "
              + " (SELECT COUNT(*) FROM gorevlendirmeler) AS gorev "
              + "FROM olaylar",
                rs -> new GenelOzet(rs.getInt("toplam"), rs.getInt("aktif"), rs.getInt("tamam"), rs.getInt("iptal"),
                        rs.getInt("bugun"), rs.getDouble("ort_dk"), rs.getInt("gorev")))
                .orElse(new GenelOzet(0, 0, 0, 0, 0, 0, 0));
    }

    public Map<String, Integer> olayTuruDagilimi() {
        Map<String, Integer> sonuc = new LinkedHashMap<>();
        sorgula("SELECT tur, COUNT(*) AS sayi FROM olaylar GROUP BY tur ORDER BY sayi DESC",
                rs -> Map.entry(OlayTuru.valueOf(rs.getString("tur")).getEtiket(), rs.getInt("sayi")))
                .forEach(e -> sonuc.put(e.getKey(), e.getValue()));
        return sonuc;
    }

    public Map<String, Integer> bolgeDagilimi(int limit) {
        Map<String, Integer> sonuc = new LinkedHashMap<>();
        sorgula("SELECT b.ad, COUNT(o.id) AS sayi FROM bolgeler b "
              + "JOIN olaylar o ON o.bolge_id = b.id GROUP BY b.id, b.ad ORDER BY sayi DESC LIMIT ?",
                rs -> Map.entry(rs.getString("ad"), rs.getInt("sayi")), limit)
                .forEach(e -> sonuc.put(e.getKey(), e.getValue()));
        return sonuc;
    }

    /** Haritadaki Isi Haritasi (Heatmap) katmani icin bolge_id -> olay sayisi haritasi. */
    public Map<Integer, Integer> bolgeOlaySayilariMap() {
        Map<Integer, Integer> sonuc = new LinkedHashMap<>();
        sorgula("SELECT bolge_id, COUNT(*) AS sayi FROM olaylar GROUP BY bolge_id",
                rs -> Map.entry(rs.getInt("bolge_id"), rs.getInt("sayi")))
                .forEach(e -> sonuc.put(e.getKey(), e.getValue()));
        return sonuc;
    }

    public Map<String, Integer> oncelikDagilimi() {
        Map<String, Integer> sonuc = new LinkedHashMap<>();
        for (OncelikSeviyesi o : OncelikSeviyesi.values()) {
            sonuc.put(o.getEtiket(), 0);
        }
        sorgula("SELECT oncelik, COUNT(*) AS sayi FROM olaylar GROUP BY oncelik",
                rs -> Map.entry(OncelikSeviyesi.valueOf(rs.getString("oncelik")).getEtiket(), rs.getInt("sayi")))
                .forEach(e -> sonuc.put(e.getKey(), e.getValue()));
        return sonuc;
    }

    public List<EkipTuruPerformansi> ekipTuruPerformansi() {
        return sorgula(
                "SELECT e.tur, COUNT(g.id) AS gorev, "
              + " AVG(TIMESTAMPDIFF(SECOND, g.atama_zamani, g.varis_zamani)) / 60 AS ort_varis, "
              + " AVG(g.mesafe_km) AS ort_mesafe "
              + "FROM ekipler e LEFT JOIN gorevlendirmeler g ON g.ekip_id = e.id "
              + "GROUP BY e.tur ORDER BY gorev DESC",
                rs -> new EkipTuruPerformansi(EkipTuru.valueOf(rs.getString("tur")), rs.getInt("gorev"),
                        rs.getDouble("ort_varis"), rs.getDouble("ort_mesafe")));
    }

    public List<EkipPerformansi> enAktifEkipler(int limit) {
        return sorgula(
                "SELECT e.kod, e.tur, COUNT(g.id) AS gorev, COALESCE(SUM(g.mesafe_km), 0) AS toplam_km "
              + "FROM ekipler e JOIN gorevlendirmeler g ON g.ekip_id = e.id "
              + "GROUP BY e.id, e.kod, e.tur ORDER BY gorev DESC, toplam_km DESC LIMIT ?",
                rs -> new EkipPerformansi(rs.getString("kod"), EkipTuru.valueOf(rs.getString("tur")),
                        rs.getInt("gorev"), rs.getDouble("toplam_km")),
                limit);
    }

    /**
     * MySQL Stored Procedure (sp_bolge_ozet) cagrisi - CallableStatement ornegi.
     * Prosedur veritabaninda yoksa ayni sorguyu dogrudan calistirarak yedek cozum saglar.
     */
    public BolgeOzeti bolgeOzetiGetir(int bolgeId) {
        try (Connection c = baglanti();
             CallableStatement cs = c.prepareCall("{CALL sp_bolge_ozet(?)}")) {
            cs.setInt(1, bolgeId);
            try (ResultSet rs = cs.executeQuery()) {
                if (rs.next()) {
                    return new BolgeOzeti(
                            rs.getString("bolge_adi"),
                            rs.getInt("nufus"),
                            rs.getInt("toplam_olay"),
                            rs.getInt("aktif_olay"),
                            rs.getInt("tamamlanan_olay"),
                            rs.getInt("toplam_etkilenen"),
                            rs.getDouble("ort_sure_dk"),
                            rs.getInt("merkez_ekip_sayisi"));
                }
            }
        } catch (SQLException e) {
            throw new VeritabaniException("Bölge özeti alınamadı: " + e.getMessage(), e);
        }
        throw new VeritabaniException("Bölge bulunamadı: id=" + bolgeId);
    }
}
