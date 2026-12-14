package afet112.service;

import afet112.dao.BolgeDao;
import afet112.dao.EkipDao;
import afet112.dao.GorevlendirmeDao;
import afet112.dao.OlayDao;
import afet112.exception.GecersizVeriException;
import afet112.exception.MusaitEkipYokException;
import afet112.model.Bolge;
import afet112.model.BolgeBaglantisi;
import afet112.model.EkipTuru;
import afet112.model.Gorevlendirme;
import afet112.model.OlayDurumu;
import afet112.model.OlayTuru;
import afet112.model.OncelikSeviyesi;
import afet112.model.OrtamKosulu;
import afet112.model.ekip.Ekip;
import afet112.model.olay.Olay;
import afet112.model.olay.OlayFabrikasi;
import afet112.util.SesUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.PriorityQueue;

/**
 * Projenin beyni: olaylara en uygun ekipleri otomatik yonlendirir.
 * <p>
 * Algoritma:
 * <ol>
 *   <li>Olayin ihtiyac duydugu ekip turleri polimorfik olarak alinir (olay.gerekliEkipler()).</li>
 *   <li>Daha once atanmis ekipler cikarilir (eksik turler kalir).</li>
 *   <li>Olay bolgesinden Dijkstra calistirilir, her eksik tur icin EN YAKIN musait ekip secilir.</li>
 *   <li>Hic ekip bulunamazsa olay oncelik kuyrugunda (PriorityQueue) bekletilir.</li>
 * </ol>
 */
public class YonlendirmeServisi {

    /** Tek bir ekip atamasi. */
    public record Atama(Ekip ekip, Rota rota, Gorevlendirme gorevlendirme) {
    }

    /** Bir yonlendirme isleminin sonucu. */
    public record YonlendirmeSonucu(Olay olay, List<Atama> atamalar, List<EkipTuru> eksikler) {
        public boolean tamMi() {
            return eksikler.isEmpty();
        }
    }

    /** Manuel atama ekraninda gosterilecek secenek. */
    public record EkipSecenegi(Ekip ekip, double mesafeKm) {
        @Override
        public String toString() {
            String etiket = ekip.havaAraciMi()
                    ? " [HAVA YOLU]"
                    : (ekip.denizAraciMi() ? " [DENİZ YOLU]" : "");
            return String.format("%-8s  %-22s  Merkez: %-11s  %.1f km%s", ekip.getKod(), ekip.getTur(),
                    ekip.getMerkezBolge(), mesafeKm, etiket);
        }
    }

    private final BolgeDao bolgeDao;
    private final EkipDao ekipDao;
    private final OlayDao olayDao;
    private final GorevlendirmeDao gorevDao;
    private final RotaHesaplayici rotaHesaplayici;
    private final SimulasyonServisi simulasyon;

    public YonlendirmeServisi(BolgeDao bolgeDao, EkipDao ekipDao, OlayDao olayDao, GorevlendirmeDao gorevDao,
                              RotaHesaplayici rotaHesaplayici, SimulasyonServisi simulasyon) {
        this.bolgeDao = bolgeDao;
        this.ekipDao = ekipDao;
        this.olayDao = olayDao;
        this.gorevDao = gorevDao;
        this.rotaHesaplayici = rotaHesaplayici;
        this.simulasyon = simulasyon;
    }

    /** Canli trafik / hava kosulunu degistirir ve Dijkstra maliyetlerini yeniden hesaplar. */
    public void ortamKosuluDegistir(OrtamKosulu yeni) {
        OrtamKosulu hedef = yeni == null ? OrtamKosulu.NORMAL : yeni;
        synchronized (simulasyon.getKilit()) {
            if (rotaHesaplayici.getOrtamKosulu() == hedef) return;
            rotaHesaplayici.setOrtamKosulu(hedef);
            SesUtil.bildirimSesiCal();
            simulasyon.gunluk("[ORTAM] Saha koşulu güncellendi: " + hedef.getEtiket() + " — " + hedef.getAciklama());
            simulasyon.aktifRotalariGuncelle(true);
            simulasyon.durumDegistiBildir();
        }
    }

    /** Haritadan bir yolu/kopruyu canli olarak kapatir veya acar. */
    public void yolDurumuDegistir(BolgeBaglantisi baglanti, boolean kapali) {
        synchronized (simulasyon.getKilit()) {
            bolgeDao.yolDurumuGuncelle(baglanti.bolge1().getId(), baglanti.bolge2().getId(), kapali);
            rotaHesaplayici.yolDurumuAyarla(baglanti.bolge1(), baglanti.bolge2(), kapali);
            SesUtil.bildirimSesiCal();
            if (kapali) {
                simulasyon.gunluk("[YOL KAPANDI] " + baglanti.gorunenAd()
                        + " trafiğe kapatıldı! Sahadaki kara araçları canlı Dijkstra ile alternatif rotaya yönlendirildi.");
                simulasyon.aktifRotalariGuncelle();
            } else {
                simulasyon.gunluk("[YOL AÇILDI] " + baglanti.gorunenAd() + " tekrar ulaşıma açıldı.");
                simulasyon.aktifRotalariGuncelle();
                bekleyenleriYonlendir();
            }
            simulasyon.durumDegistiBildir();
        }
    }

    /** Kapali tum yol ve kopruleri tek tikla tekrar acar. */
    public void tumYollariAc() {
        synchronized (simulasyon.getKilit()) {
            if (rotaHesaplayici.kapaliYolSayisi() == 0) return;
            bolgeDao.tumYollariAc();
            rotaHesaplayici.tumYollariAc();
            SesUtil.bildirimSesiCal();
            simulasyon.gunluk("[YOL AÇILDI] Kapalı tüm yol ve köprüler ulaşıma açıldı.");
            simulasyon.aktifRotalariGuncelle();
            bekleyenleriYonlendir();
            simulasyon.durumDegistiBildir();
        }
    }

    /** Olaya eksik olan tum ekip turleri icin en yakin musait ekipleri atar. */
    public YonlendirmeSonucu yonlendir(Olay olay) throws MusaitEkipYokException {
        synchronized (simulasyon.getKilit()) {
            if (!olay.getDurum().aktifMi()) {
                throw new IllegalStateException("Kapanmış bir olaya ekip yönlendirilemez.");
            }
            List<EkipTuru> eksik = eksikEkipTurleri(olay);
            if (eksik.isEmpty()) {
                return new YonlendirmeSonucu(olay, List.of(), List.of());
            }

            RotaHesaplayici.DijkstraSonucu ds = rotaHesaplayici.dijkstra(olay.getBolge());
            List<Ekip> musaitler = new ArrayList<>(ekipDao.musaitEkipler());
            List<Atama> atamalar = new ArrayList<>();
            List<EkipTuru> bulunamayan = new ArrayList<>();

            for (EkipTuru tur : eksik) {
                Optional<Ekip> enYakin = musaitler.stream()
                        .filter(e -> e.getTur() == tur && (e.karayolundanBagimsizMi() || ds.ulasilabilirMi(e.getKonumBolge())))
                        .min(Comparator.comparingDouble(e -> e.karayolundanBagimsizMi()
                                ? rotaHesaplayici.havaMesafesiKm(e.getKonumBolge(), olay.getBolge())
                                : ds.maliyet(e.getKonumBolge())));
                if (enYakin.isPresent()) {
                    Ekip ekip = enYakin.get();
                    musaitler.remove(ekip);
                    // Hava/deniz araclari kapali kopru ve kara yollarindan etkilenmez; kara araci Dijkstra kullanir.
                    Rota gidis = ekip.karayolundanBagimsizMi()
                            ? rotaHesaplayici.havaRotasi(ekip.getKonumBolge(), olay.getBolge())
                            : ds.rota(ekip.getKonumBolge()).ters();
                    atamalar.add(ata(olay, ekip, gidis));
                } else {
                    bulunamayan.add(tur);
                }
            }

            if (atamalar.isEmpty()) {
                throw new MusaitEkipYokException(olay, bulunamayan);
            }
            if (!bulunamayan.isEmpty()) {
                simulasyon.gunluk(String.format("[UYARI] Olay #%d için eksik ekip: %s (müsait olunca atanacak)",
                        olay.getId(), bulunamayan));
            }
            simulasyon.durumDegistiBildir();
            return new YonlendirmeSonucu(olay, atamalar, bulunamayan);
        }
    }

    /** Operatorun sectigi belirli bir ekibi olaya atar. */
    public Atama manuelAta(Olay olay, Ekip ekip) throws GecersizVeriException {
        synchronized (simulasyon.getKilit()) {
            Ekip guncelEkip = ekipDao.idIleGetir(ekip.getId())
                    .orElseThrow(() -> new GecersizVeriException("Ekip bulunamadı."));
            if (!guncelEkip.musaitMi()) {
                throw new GecersizVeriException(guncelEkip.getKod() + " şu anda müsait değil (" + guncelEkip.getDurum() + ").");
            }
            Olay guncelOlay = olayDao.idIleGetir(olay.getId())
                    .orElseThrow(() -> new GecersizVeriException("Olay bulunamadı."));
            if (!guncelOlay.getDurum().aktifMi()) {
                throw new GecersizVeriException("Bu olay kapanmış (" + guncelOlay.getDurum() + ").");
            }
            Rota gidis;
            if (guncelEkip.karayolundanBagimsizMi()) {
                gidis = rotaHesaplayici.havaRotasi(guncelEkip.getKonumBolge(), guncelOlay.getBolge());
            } else {
                RotaHesaplayici.DijkstraSonucu ds = rotaHesaplayici.dijkstra(guncelEkip.getKonumBolge());
                if (!ds.ulasilabilirMi(guncelOlay.getBolge())) {
                    throw new GecersizVeriException(guncelEkip.getKod() + " kapalı yollar nedeniyle "
                            + guncelOlay.getBolge() + " bölgesine ulaşamıyor!");
                }
                gidis = ds.rota(guncelOlay.getBolge());
            }
            Atama atama = ata(guncelOlay, guncelEkip, gidis);
            simulasyon.durumDegistiBildir();
            return atama;
        }
    }

    /**
     * Deprem veya kaza nedeniyle kapanmis bir yola en yakin musait is makinesini gonderir.
     * Ekip olay yerindeki enkaz temizligini tamamladiginda yol otomatik olarak trafige acilir.
     */
    public Ekip yolAcmaEkibiGonder(BolgeBaglantisi baglanti) throws GecersizVeriException {
        synchronized (simulasyon.getKilit()) {
            if (!rotaHesaplayici.yolKapaliMi(baglanti)) {
                throw new GecersizVeriException(baglanti.gorunenAd() + " zaten ulaşıma açık.");
            }
            if (simulasyon.yolaEkipAtandiMi(baglanti)) {
                throw new GecersizVeriException(baglanti.gorunenAd() + " için zaten bir iş makinesi yolda veya çalışıyor.");
            }
            List<Ekip> makineler = ekipDao.musaitEkipler().stream()
                    .filter(Ekip::yolAcabilirMi)
                    .toList();
            if (makineler.isEmpty()) {
                throw new GecersizVeriException("Şu anda müsait İş Makinesi (Vinç/Dozer) ekibi yok.");
            }

            RotaHesaplayici.DijkstraSonucu ds1 = rotaHesaplayici.dijkstra(baglanti.bolge1());
            RotaHesaplayici.DijkstraSonucu ds2 = rotaHesaplayici.dijkstra(baglanti.bolge2());

            Ekip secilen = null;
            Rota enIyiRota = null;
            double enKisa = Double.POSITIVE_INFINITY;

            for (Ekip e : makineler) {
                if (ds1.ulasilabilirMi(e.getKonumBolge()) && ds1.mesafe(e.getKonumBolge()) < enKisa) {
                    enKisa = ds1.mesafe(e.getKonumBolge());
                    secilen = e;
                    enIyiRota = ds1.rota(e.getKonumBolge()).ters();
                }
                if (ds2.ulasilabilirMi(e.getKonumBolge()) && ds2.mesafe(e.getKonumBolge()) < enKisa) {
                    enKisa = ds2.mesafe(e.getKonumBolge());
                    secilen = e;
                    enIyiRota = ds2.rota(e.getKonumBolge()).ters();
                }
            }

            if (secilen == null || enIyiRota == null) {
                throw new GecersizVeriException("Müsait iş makineleri kapalı yollar nedeniyle bu noktaya ulaşamıyor.");
            }

            secilen.yolGorevineCik();
            ekipDao.durumGuncelle(secilen);
            simulasyon.yolAcmaGoreviBaslat(secilen, baglanti, enIyiRota);
            simulasyon.gunluk(String.format("[YOL AÇMA] %s → %s kapalı yolunu açmaya gidiyor | Rota: %s | Tahmini varış: %d sn",
                    secilen.getKod(), baglanti.gorunenAd(), enIyiRota,
                    (int) Math.ceil(SimulasyonServisi.seyahatSuresiSn(enIyiRota.mesafeKm(), secilen))));
            simulasyon.durumDegistiBildir();
            return secilen;
        }
    }

    /**
     * Elektrik/gaz/GSM arizali ilceye en yakin musait Enerji & Altyapi ekibini sevk eder.
     */
    public Atama altyapiEkibiGonder(Bolge hedefBolge, Olay mevcutOlay) throws GecersizVeriException {
        if (hedefBolge == null) {
            throw new GecersizVeriException("Altyapı onarımı için hedef ilçe geçersiz.");
        }
        synchronized (simulasyon.getKilit()) {
            RotaHesaplayici.DijkstraSonucu ds = rotaHesaplayici.dijkstra(hedefBolge);
            List<Ekip> adaylar = ekipDao.musaitEkipler().stream()
                    .filter(e -> e.getTur() == EkipTuru.ENERJI_ALTYAPI)
                    .toList();
            Ekip secilen = null;
            Rota enIyiRota = null;
            double enKisa = Double.POSITIVE_INFINITY;
            for (Ekip e : adaylar) {
                if (ds.ulasilabilirMi(e.getKonumBolge()) && ds.mesafe(e.getKonumBolge()) < enKisa) {
                    enKisa = ds.mesafe(e.getKonumBolge());
                    secilen = e;
                    enIyiRota = ds.rota(e.getKonumBolge()).ters();
                }
            }
            if (secilen == null || enIyiRota == null) {
                throw new GecersizVeriException("Müsait veya ulaşılabilir Enerji & Altyapı ekibi bulunamadı.");
            }
            Olay olay = mevcutOlay;
            if (olay == null) {
                olay = OlayFabrikasi.olustur(OlayTuru.DEPREM);
                olay.setOncelik(OncelikSeviyesi.YUKSEK);
                olay.setBolge(hedefBolge);
                olay.setAciklama("Altyapı Acil Onarım Sevki (Elektrik / Gaz Vanası / GSM)");
                olay.setIhbarEden("SCADA Altyapı İzleme");
                olay.setEtkilenenKisi(0);
                if (olayDao != null) {
                    olayDao.ekle(olay);
                }
            }
            Atama atama = ata(olay, secilen, enIyiRota);
            simulasyon.gunluk("[ALTYAPI SEVK] " + secilen.getKod() + " → " + hedefBolge.getAd() + " enerji/gaz/GSM onarımına yönlendirildi.");
            SesUtil.telsizAnonsuOku(secilen.getKod() + " ekibi " + hedefBolge.getAd() + " altyapı onarımına sevk edildi.");
            simulasyon.durumDegistiBildir();
            return atama;
        }
    }

    /**
     * Belirtilen ilceye termal tarama amaciyla en yakin Kesif IHA ekibini hava koridorundan gonderir.
     */
    public Atama ihaKesifGonder(Bolge hedefBolge, Olay mevcutOlay) throws GecersizVeriException {
        if (hedefBolge == null) {
            throw new GecersizVeriException("İHA keşif görevi için hedef ilçe geçersiz.");
        }
        synchronized (simulasyon.getKilit()) {
            List<Ekip> adaylar = ekipDao.musaitEkipler().stream()
                    .filter(e -> e.getTur() == EkipTuru.KESIF_IHA)
                    .toList();
            Ekip secilen = null;
            double enKisa = Double.POSITIVE_INFINITY;
            for (Ekip e : adaylar) {
                double d = rotaHesaplayici.havaMesafesiKm(e.getKonumBolge(), hedefBolge);
                if (d < enKisa) {
                    enKisa = d;
                    secilen = e;
                }
            }
            if (secilen == null) {
                throw new GecersizVeriException("Şu an müsait Keşif İHA ekibi yok.");
            }
            Olay olay = mevcutOlay;
            if (olay == null) {
                olay = OlayFabrikasi.olustur(OlayTuru.DEPREM);
                olay.setOncelik(OncelikSeviyesi.YUKSEK);
                olay.setBolge(hedefBolge);
                olay.setAciklama("Otonom FLIR Termal Keşif & Hasar Tarama Sortisi");
                olay.setIhbarEden("112 Komuta Merkezi");
                olay.setEtkilenenKisi(0);
                if (olayDao != null) {
                    olayDao.ekle(olay);
                }
            }
            Rota hava = rotaHesaplayici.havaRotasi(secilen.getKonumBolge(), hedefBolge);
            Atama atama = ata(olay, secilen, hava);
            simulasyon.gunluk("[KEŞİF İHA] " + secilen.getKod() + " → " + hedefBolge.getAd() + " üzerinde termal tarama sortisine kalktı.");
            simulasyon.durumDegistiBildir();
            return atama;
        }
    }

    private Atama ata(Olay olay, Ekip ekip, Rota gidis) {
        ekip.goreveAta(olay);
        ekipDao.durumGuncelle(ekip);
        Gorevlendirme g = gorevDao.ekle(olay.getId(), ekip.getId(), gidis.mesafeKm());
        g.setEkipKodu(ekip.getKod());
        g.setEkipTuru(ekip.getTur());
        if (olayDao.durumGecisi(olay.getId(), OlayDurumu.BEKLEMEDE, OlayDurumu.YONLENDIRILDI)) {
            olay.setDurum(OlayDurumu.YONLENDIRILDI);
        }
        simulasyon.gorevBaslat(ekip, olay, g, gidis);
        String koridorEtiket = ekip.havaAraciMi()
                ? " [HAVA KORİDORU]"
                : (ekip.denizAraciMi() ? " [DENİZ KORİDORU]" : "");
        simulasyon.gunluk(String.format("[ATAMA] %s → Olay #%d %s (%s)%s | Rota: %s | Tahmini varış: %d sn",
                ekip.getKod(), olay.getId(), olay.getTur(), olay.getBolge(), koridorEtiket, gidis,
                (int) Math.ceil(SimulasyonServisi.seyahatSuresiSn(gidis.mesafeKm(), ekip))));
        return new Atama(ekip, gidis, g);
    }

    /** Olayin gerektirdigi turlerden henuz atanmamis olanlar. */
    public List<EkipTuru> eksikEkipTurleri(Olay olay) {
        List<EkipTuru> eksik = new ArrayList<>(olay.gerekliEkipler());
        for (Gorevlendirme g : gorevDao.olayaGoreGetir(olay.getId())) {
            eksik.remove(g.getEkipTuru()); // her atama, listeden o turden bir tanesini duser
        }
        return eksik;
    }

    /**
     * Acik olaylari oncelik sirasina gore (PriorityQueue) dolasip eksik ekipleri atamaya calisir.
     * Bir ekip merkeze dondugunde simulasyon tarafindan otomatik cagrilir.
     *
     * @return yapilan toplam atama sayisi
     */
    public int bekleyenleriYonlendir() {
        synchronized (simulasyon.getKilit()) {
            PriorityQueue<Olay> kuyruk = new PriorityQueue<>(olayDao.aktifOlaylar());
            int toplam = 0;
            while (!kuyruk.isEmpty()) {
                Olay olay = kuyruk.poll();
                List<EkipTuru> eksik = eksikEkipTurleri(olay);
                if (eksik.isEmpty()) {
                    // Tum ekipler gelmis ve isini bitirmisse olayi kapat
                    if (gorevDao.aktifGorevSayisi(olay.getId()) == 0) {
                        olayDao.durumDegistir(olay.getId(), OlayDurumu.TAMAMLANDI);
                        simulasyon.gunluk("[KAPANDI] Olay #" + olay.getId() + " tamamlandı olarak işaretlendi.");
                    }
                    continue;
                }
                try {
                    toplam += yonlendir(olay).atamalar().size();
                } catch (MusaitEkipYokException e) {
                    // olay kuyrukta beklemeye devam eder
                }
            }
            return toplam;
        }
    }

    /** Manuel atama icin: musait ve ulasilabilir ekipleri olaya uzakliklarina gore siralar. */
    public List<EkipSecenegi> musaitEkiplerMesafeyeGore(Olay olay) {
        RotaHesaplayici.DijkstraSonucu ds = rotaHesaplayici.dijkstra(olay.getBolge());
        return ekipDao.musaitEkipler().stream()
                .filter(e -> e.karayolundanBagimsizMi() || ds.ulasilabilirMi(e.getKonumBolge()))
                .map(e -> new EkipSecenegi(e, e.karayolundanBagimsizMi()
                        ? rotaHesaplayici.havaMesafesiKm(e.getKonumBolge(), olay.getBolge())
                        : ds.mesafe(e.getKonumBolge())))
                .sorted(Comparator.comparingDouble(EkipSecenegi::mesafeKm))
                .toList();
    }
}
