package afet112.dao;

import afet112.exception.VeritabaniException;
import afet112.model.Bolge;
import afet112.model.BolgeBaglantisi;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Bolge ve baglanti verilerine erisim.
 * Bolgeler uygulama boyunca degismedigi icin bellekte onbellege (cache) alinir.
 */
public class BolgeDao extends TemelDao {

    private Map<Integer, Bolge> onbellek;

    public synchronized List<Bolge> tumunuGetir() {
        onbellegiYukle();
        return new ArrayList<>(onbellek.values());
    }

    public synchronized Bolge bolgeGetir(int id) {
        onbellegiYukle();
        Bolge b = onbellek.get(id);
        if (b == null) {
            throw new VeritabaniException("Bölge bulunamadı: id=" + id);
        }
        return b;
    }

    public List<BolgeBaglantisi> baglantilariGetir() {
        return sorgula("SELECT bolge1_id, bolge2_id, mesafe_km, aciklama, kapali FROM bolge_baglantilari",
                rs -> new BolgeBaglantisi(
                        bolgeGetir(rs.getInt("bolge1_id")),
                        bolgeGetir(rs.getInt("bolge2_id")),
                        rs.getDouble("mesafe_km"),
                        rs.getString("aciklama"),
                        rs.getBoolean("kapali")));
    }

    public void yolDurumuGuncelle(int bolge1Id, int bolge2Id, boolean kapali) {
        calistir("UPDATE bolge_baglantilari SET kapali = ? "
               + "WHERE (bolge1_id = ? AND bolge2_id = ?) OR (bolge1_id = ? AND bolge2_id = ?)",
                kapali ? 1 : 0, bolge1Id, bolge2Id, bolge2Id, bolge1Id);
    }

    public void tumYollariAc() {
        calistir("UPDATE bolge_baglantilari SET kapali = 0 WHERE kapali = 1");
    }

    private void onbellegiYukle() {
        if (onbellek != null) return;
        Map<Integer, Bolge> harita = new LinkedHashMap<>();
        sorgula("SELECT id, ad, x, y, nufus FROM bolgeler ORDER BY ad",
                rs -> new Bolge(rs.getInt("id"), rs.getString("ad"), rs.getInt("x"), rs.getInt("y"), rs.getInt("nufus")))
                .forEach(b -> harita.put(b.getId(), b));
        onbellek = Collections.unmodifiableMap(harita);
    }
}
