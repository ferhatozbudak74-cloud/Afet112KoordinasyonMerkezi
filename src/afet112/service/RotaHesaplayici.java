package afet112.service;

import afet112.model.Bolge;
import afet112.model.BolgeBaglantisi;
import afet112.model.OrtamKosulu;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bolgeler arasi en kisa yolu DIJKSTRA algoritmasi ile hesaplar.
 * <p>
 * Dinamik yol kapatma ve canli trafik/hava durumu desteklidir:
 * bir kopru/yol kapatildiginda veya yogun trafik acildiginda Dijkstra agirliklari
 * guncellenip aninda en kisa alternatif rotayi bulur. Karmasiklik: O((V + E) log V)
 */
public class RotaHesaplayici {

    /** Ayni rotanin icindeki ortalama ulasim mesafesi. */
    public static final double BOLGE_ICI_MESAFE_KM = 2.0;

    /** Harita koordinatlari piksel-kilometre donusum olcegi. */
    public static final double PIKSEL_PER_KM = 16.5;

    private record Kenar(Bolge hedef, double mesafe, String aciklama, boolean denizGecisi) {
    }

    /** Dijkstra'nin tek kaynaktan tum dugumlere sonucu. */
    public static final class DijkstraSonucu {
        private final Bolge kaynak;
        private final Map<Integer, Double> mesafeler;
        private final Map<Integer, Double> maliyetler;
        private final Map<Integer, Bolge> onceki;

        private DijkstraSonucu(Bolge kaynak, Map<Integer, Double> mesafeler,
                               Map<Integer, Double> maliyetler, Map<Integer, Bolge> onceki) {
            this.kaynak = kaynak;
            this.mesafeler = mesafeler;
            this.maliyetler = maliyetler;
            this.onceki = onceki;
        }

        /** Kaynaktan hedefe gercek fiziksel mesafe (km, ulasilamiyorsa sonsuz). */
        public double mesafe(Bolge hedef) {
            if (hedef.equals(kaynak)) return BOLGE_ICI_MESAFE_KM;
            return mesafeler.getOrDefault(hedef.getId(), Double.POSITIVE_INFINITY);
        }

        /** Trafik ve hava durumu carpani uygulanmis agirlikli Dijkstra maliyeti. */
        public double maliyet(Bolge hedef) {
            if (hedef.equals(kaynak)) return BOLGE_ICI_MESAFE_KM;
            return maliyetler.getOrDefault(hedef.getId(), Double.POSITIVE_INFINITY);
        }

        public boolean ulasilabilirMi(Bolge hedef) {
            return Double.isFinite(mesafe(hedef));
        }

        /** Kaynaktan hedefe giden yol. */
        public Rota rota(Bolge hedef) {
            if (hedef.equals(kaynak)) {
                return new Rota(List.of(kaynak), BOLGE_ICI_MESAFE_KM);
            }
            if (!mesafeler.containsKey(hedef.getId())) {
                throw new IllegalArgumentException(kaynak + " → " + hedef + " arasında açık yol yok!");
            }
            List<Bolge> yol = new ArrayList<>();
            for (Bolge b = hedef; b != null; b = onceki.get(b.getId())) {
                yol.add(b);
            }
            Collections.reverse(yol);
            return new Rota(List.copyOf(yol), mesafeler.get(hedef.getId()));
        }
    }

    private final Map<Integer, List<Kenar>> komsuluk = new HashMap<>();
    private final Map<Integer, Bolge> bolgeler = new HashMap<>();
    private final List<BolgeBaglantisi> baglantilar;
    private final Set<String> kapaliYollar = ConcurrentHashMap.newKeySet();
    private volatile OrtamKosulu ortamKosulu = OrtamKosulu.NORMAL;

    public RotaHesaplayici(List<Bolge> bolgeListesi, List<BolgeBaglantisi> baglantilar) {
        this.baglantilar = List.copyOf(baglantilar);
        for (Bolge b : bolgeListesi) {
            bolgeler.put(b.getId(), b);
            komsuluk.put(b.getId(), new ArrayList<>());
        }
        for (BolgeBaglantisi bb : baglantilar) {
            // cift yonlu yol
            komsuluk.get(bb.bolge1().getId()).add(
                    new Kenar(bb.bolge2(), bb.mesafeKm(), bb.aciklama(), bb.denizGecisiMi()));
            komsuluk.get(bb.bolge2().getId()).add(
                    new Kenar(bb.bolge1(), bb.mesafeKm(), bb.aciklama(), bb.denizGecisiMi()));
            if (bb.kapali()) {
                kapaliYollar.add(yolAnahtari(bb.bolge1().getId(), bb.bolge2().getId()));
            }
        }
    }

    public OrtamKosulu getOrtamKosulu() {
        return ortamKosulu;
    }

    public void setOrtamKosulu(OrtamKosulu ortamKosulu) {
        this.ortamKosulu = ortamKosulu == null ? OrtamKosulu.NORMAL : ortamKosulu;
    }

    public boolean yolYogunMu(BolgeBaglantisi bb) {
        if (bb == null || yolKapaliMi(bb)) return false;
        if (ortamKosulu == OrtamKosulu.YOGUN_TRAFIK) {
            return darbogazMi(bb.aciklama());
        }
        if (ortamKosulu == OrtamKosulu.FIRTINA_POYRAZ) {
            return bb.denizGecisiMi();
        }
        return false;
    }

    public double kenarCarpani(String aciklama, boolean denizGecisi) {
        return switch (ortamKosulu) {
            case NORMAL -> 1.0;
            case YOGUN_TRAFIK -> darbogazMi(aciklama)
                    ? OrtamKosulu.YOGUN_TRAFIK.getDarbogazCarpani()
                    : OrtamKosulu.YOGUN_TRAFIK.getNormalYolCarpani();
            case FIRTINA_POYRAZ -> denizGecisi
                    ? OrtamKosulu.FIRTINA_POYRAZ.getDarbogazCarpani()
                    : OrtamKosulu.FIRTINA_POYRAZ.getNormalYolCarpani();
        };
    }

    private static boolean darbogazMi(String aciklama) {
        if (aciklama == null || aciklama.isBlank()) return false;
        String kucuk = aciklama.toLowerCase(Locale.ROOT);
        return kucuk.contains("15 temmuz") || kucuk.contains("tem") || kucuk.contains("e-5");
    }

    private static String yolAnahtari(int id1, int id2) {
        return Math.min(id1, id2) + "-" + Math.max(id1, id2);
    }

    public boolean yolKapaliMi(Bolge b1, Bolge b2) {
        return kapaliYollar.contains(yolAnahtari(b1.getId(), b2.getId()));
    }

    public boolean yolKapaliMi(BolgeBaglantisi bb) {
        return yolKapaliMi(bb.bolge1(), bb.bolge2());
    }

    public void yolDurumuAyarla(Bolge b1, Bolge b2, boolean kapali) {
        String anahtar = yolAnahtari(b1.getId(), b2.getId());
        if (kapali) {
            kapaliYollar.add(anahtar);
        } else {
            kapaliYollar.remove(anahtar);
        }
    }

    public void tumYollariAc() {
        kapaliYollar.clear();
    }

    public int kapaliYolSayisi() {
        return kapaliYollar.size();
    }

    /** Klasik / agirlikli Dijkstra: kapali yollari atlayarak ve ortam kosulunu hesaba katarak en uygun rotayi bulur. */
    public DijkstraSonucu dijkstra(Bolge kaynak) {
        Map<Integer, Double> maliyet = new HashMap<>();
        Map<Integer, Double> mesafe = new HashMap<>();
        Map<Integer, Bolge> onceki = new HashMap<>();
        PriorityQueue<Map.Entry<Bolge, Double>> kuyruk =
                new PriorityQueue<>(Map.Entry.comparingByValue());

        maliyet.put(kaynak.getId(), 0.0);
        mesafe.put(kaynak.getId(), 0.0);
        kuyruk.add(Map.entry(kaynak, 0.0));

        while (!kuyruk.isEmpty()) {
            Map.Entry<Bolge, Double> en = kuyruk.poll();
            Bolge u = en.getKey();
            double d = en.getValue();
            if (d > maliyet.getOrDefault(u.getId(), Double.POSITIVE_INFINITY)) {
                continue;
            }
            for (Kenar k : komsuluk.getOrDefault(u.getId(), List.of())) {
                if (yolKapaliMi(u, k.hedef())) {
                    continue; // kapali yol/kopru atlanir!
                }
                double yeniMaliyet = d + k.mesafe() * kenarCarpani(k.aciklama(), k.denizGecisi());
                if (yeniMaliyet < maliyet.getOrDefault(k.hedef().getId(), Double.POSITIVE_INFINITY)) {
                    maliyet.put(k.hedef().getId(), yeniMaliyet);
                    mesafe.put(k.hedef().getId(), mesafe.getOrDefault(u.getId(), 0.0) + k.mesafe());
                    onceki.put(k.hedef().getId(), u);
                    kuyruk.add(Map.entry(k.hedef(), yeniMaliyet));
                }
            }
        }
        return new DijkstraSonucu(kaynak, mesafe, maliyet, onceki);
    }

    /** Verilen rotanin mevcut ortam kosulu altindaki toplam agirlikli maliyetini hesaplar. */
    public double rotaMaliyeti(Rota rota) {
        if (rota == null || rota.yol() == null || rota.yol().size() < 2) {
            return BOLGE_ICI_MESAFE_KM;
        }
        double toplam = 0.0;
        List<Bolge> yol = rota.yol();
        for (int i = 0; i < yol.size() - 1; i++) {
            Bolge a = yol.get(i);
            Bolge b = yol.get(i + 1);
            boolean bulundu = false;
            for (Kenar k : komsuluk.getOrDefault(a.getId(), List.of())) {
                if (k.hedef().equals(b)) {
                    toplam += k.mesafe() * kenarCarpani(k.aciklama(), k.denizGecisi());
                    bulundu = true;
                    break;
                }
            }
            if (!bulundu) {
                toplam += havaMesafesiKm(a, b);
            }
        }
        return toplam;
    }

    public Rota enKisaRota(Bolge baslangic, Bolge hedef) {
        return dijkstra(baslangic).rota(hedef);
    }

    /** Kus ucusu hava mesafesi (km). Kapali yol ve koprulerden etkilenmez. */
    public double havaMesafesiKm(Bolge a, Bolge b) {
        if (a.equals(b)) return BOLGE_ICI_MESAFE_KM;
        double ham = Math.hypot(b.getX() - a.getX(), b.getY() - a.getY()) / PIKSEL_PER_KM;
        return Math.max(BOLGE_ICI_MESAFE_KM, Math.round(ham * 10.0) / 10.0);
    }

    /** Helikopter vb. hava araclari icin kapali yollardan bagimsiz direkt hava rotasi. */
    public Rota havaRotasi(Bolge baslangic, Bolge hedef) {
        if (baslangic.equals(hedef)) {
            return new Rota(List.of(baslangic), BOLGE_ICI_MESAFE_KM);
        }
        return new Rota(List.of(baslangic, hedef), havaMesafesiKm(baslangic, hedef));
    }

    /** Iki komsu bolge arasindaki karayolu mesafesini (km) dondurur. */
    public double kenarMesafesiKm(Bolge a, Bolge b) {
        for (Kenar k : komsuluk.getOrDefault(a.getId(), List.of())) {
            if (k.hedef().equals(b)) {
                return k.mesafe();
            }
        }
        return havaMesafesiKm(a, b);
    }

    public List<BolgeBaglantisi> getBaglantilar() {
        return baglantilar;
    }

    public Bolge bolge(int id) {
        return bolgeler.get(id);
    }
}
