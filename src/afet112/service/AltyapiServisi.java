package afet112.service;

import afet112.model.AltyapiDurumu;
import afet112.model.Bolge;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ilcelerin enerji (elektrik), dogalgaz kacagi / vana durumu ve GSM baz istasyonu
 * saglik katmanini yonetir.
 */
public class AltyapiServisi {

    private final Map<Integer, AltyapiDurumu> durumlar = new ConcurrentHashMap<>();

    public AltyapiDurumu durumGetir(int bolgeId) {
        return durumlar.computeIfAbsent(bolgeId, AltyapiDurumu::new);
    }

    public Collection<AltyapiDurumu> tumDurumlar() {
        return durumlar.values();
    }

    public void sifirla() {
        for (AltyapiDurumu d : durumlar.values()) {
            d.sifirla();
        }
        durumlar.clear();
    }

    /**
     * Mw >= 6.4 depremlerde merkez ilceye yakin 2 ilcede elektrik/GSM kesintisi,
     * merkez ilcede ise dogalgaz kacagi alarmi olusturur.
     */
    public List<String> depremAltyapiEtkisiUygula(Bolge merkez, double siddetMw, List<Bolge> tumBolgeler) {
        List<String> rapor = new ArrayList<>();
        if (merkez == null || siddetMw < 6.4 || tumBolgeler == null || tumBolgeler.isEmpty()) {
            return rapor;
        }
        List<Bolge> yakinlar = new ArrayList<>(tumBolgeler);
        yakinlar.sort(Comparator.comparingDouble(b -> Math.hypot(b.getX() - merkez.getX(), b.getY() - merkez.getY())));

        int kesintiSayisi = Math.min(2, yakinlar.size());
        for (int i = 0; i < kesintiSayisi; i++) {
            Bolge b = yakinlar.get(i);
            AltyapiDurumu d = durumGetir(b.getId());
            d.setElektrikKesik(true);
            d.setGsmAriza(true);
            if (i == 0) {
                d.setDogalgazKacagi(true);
                d.setDogalgazVanasiKapali(false);
                d.setSonOlayMesaji("Mw " + String.format("%.1f", siddetMw) + " — Trafo kesintisi, GSM arızası & DOĞALGAZ KAÇAĞI!");
                rapor.add(b.getAd() + " (Elektrik + GSM + Doğalgaz Kaçağı)");
            } else {
                d.setSonOlayMesaji("Mw " + String.format("%.1f", siddetMw) + " — Elektrik kesintisi & GSM kapasite düşümü");
                rapor.add(b.getAd() + " (Elektrik + GSM Kesintisi)");
            }
        }
        return rapor;
    }

    public boolean dogalgazVanasiUzaktanKapat(int bolgeId) {
        AltyapiDurumu d = durumGetir(bolgeId);
        if (!d.isDogalgazKacagi() || d.isDogalgazVanasiKapali()) {
            return false;
        }
        d.setDogalgazVanasiKapali(true);
        d.setSonOlayMesaji("İGDAŞ SCADA vanası uzaktan kapatıldı — yangın riski önlendi.");
        return true;
    }

    public void altyapiOnar(int bolgeId) {
        AltyapiDurumu d = durumGetir(bolgeId);
        d.setElektrikKesik(false);
        d.setDogalgazKacagi(false);
        d.setDogalgazVanasiKapali(false);
        d.setGsmAriza(false);
        d.setSonOlayMesaji("Mobil jeneratör ve 4.5G baz istasyonu devreye alındı (Normal).");
    }

    public int arizaBolgeSayisi() {
        int say = 0;
        for (AltyapiDurumu d : durumlar.values()) {
            if (d.herhangiArizaVarMi()) say++;
        }
        return say;
    }

    public int gazKacagiAcikSayisi() {
        int say = 0;
        for (AltyapiDurumu d : durumlar.values()) {
            if (d.isDogalgazKacagi() && !d.isDogalgazVanasiKapali()) say++;
        }
        return say;
    }
}
