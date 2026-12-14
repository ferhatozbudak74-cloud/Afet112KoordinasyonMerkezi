package afet112.dao;

import afet112.model.OlayLog;

import java.time.LocalDateTime;
import java.util.List;

/** MySQL trigger'inin olay_loglari tablosuna yazdigi durum gecmisini okur. */
public class OlayLogDao extends TemelDao {

    /** Trigger log izleyici dialogunda olay turu ve ilce bilgisiyle birlikte gosterilen kayit. */
    public record OlayLogOzet(int id, int olayId, String olayTuru, String bolgeAdi,
                               String eskiDurum, String yeniDurum,
                               LocalDateTime degisimZamani, String notMetni) {
    }

    public List<OlayLog> olayaGoreGetir(int olayId) {
        return sorgula(
                "SELECT id, olay_id, eski_durum, yeni_durum, degisim_zamani, not_metni "
              + "FROM olay_loglari WHERE olay_id = ? ORDER BY degisim_zamani ASC, id ASC",
                rs -> new OlayLog(
                        rs.getInt("id"),
                        rs.getInt("olay_id"),
                        rs.getString("eski_durum"),
                        rs.getString("yeni_durum"),
                        zaman(rs, "degisim_zamani"),
                        rs.getString("not_metni")),
                olayId);
    }

    /** Tum olaylara ait son MySQL Trigger log kayitlarini en yeniden eskiye dondurur. */
    public List<OlayLogOzet> sonLoglariGetir(int limit) {
        int guvenliLimit = Math.max(1, Math.min(200, limit));
        return sorgula(
                "SELECT l.id, l.olay_id, o.tur AS olay_turu, b.ad AS bolge_adi, "
              + "l.eski_durum, l.yeni_durum, l.degisim_zamani, l.not_metni "
              + "FROM olay_loglari l "
              + "JOIN olaylar o ON o.id = l.olay_id "
              + "JOIN bolgeler b ON b.id = o.bolge_id "
              + "ORDER BY l.degisim_zamani DESC, l.id DESC LIMIT ?",
                rs -> new OlayLogOzet(
                        rs.getInt("id"),
                        rs.getInt("olay_id"),
                        rs.getString("olay_turu"),
                        rs.getString("bolge_adi"),
                        rs.getString("eski_durum"),
                        rs.getString("yeni_durum"),
                        zaman(rs, "degisim_zamani"),
                        rs.getString("not_metni")),
                guvenliLimit);
    }
}
