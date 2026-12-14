package afet112.service;

import afet112.model.EkipTuru;

import afet112.dao.BolgeDao;
import afet112.dao.HasarliBinaDao;
import afet112.exception.GecersizVeriException;
import afet112.model.BinaHasarDurumu;
import afet112.model.Bolge;
import afet112.model.BolgeBaglantisi;
import afet112.model.Gorevlendirme;
import afet112.model.HasarliBina;
import afet112.model.IstanbulOrmani;
import afet112.model.Kullanici;
import afet112.model.OlayTuru;
import afet112.model.OncelikSeviyesi;
import afet112.model.OrtamKosulu;
import afet112.model.YanginSebebi;
import afet112.model.YerlesimDuzeni;
import afet112.model.olay.Olay;
import afet112.util.SesUtil;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Gercekci sismik zayiflama (attenuation) modeline dayali Deprem Tatbikati servisi.
 * <p>
 * Merkez ussu ve buyukluk (Mw) degerine gore:
 * 1) Her ilceye uzakliga bagli tahmini siddet ve hasar seviyesi hesaplar.
 * 2) Agir sarsilan kopru/yollari grafin baglantililigini (BFS) bozmadan kapatir.
 * 3) Etkilenen ilcelerde deprem (ve istenirse ikincil dogalgaz yangini) olaylari uretir.
 * 4) PriorityQueue + Dinamik Dijkstra ile tum musait ekipleri harekete gecirir.
 */
public class DepremTatbikatiServisi {

    /** Harita piksel-kilometre donusum olcegi (Esenyurt-Pendik ~55 km). */
    public static final double PIKSEL_PER_KM = 16.5;

    /** Marmara kiyi seridindeki ilce ID'leri (Tsunami riski olan ilceler). */
    public static final Set<Integer> KIYI_BOLGE_IDLERI = Set.of(4, 6, 7, 9, 11, 13, 14, 15);

    /** Marmara Denizi olasi tsunami kaynak noktasi. */
    public enum TsunamiKaynak {
        BATI_MARMARA("Batı Marmara (Bakırköy Açıkları)", "Batı Marmara", 270, 485),
        ORTA_MARMARA("Orta Marmara (Adalar Açıkları)", "Orta Marmara", 510, 480),
        DOGU_MARMARA("Doğu Marmara (Kartal-Pendik Açıkları)", "Doğu Marmara", 755, 540);

        private final String ad;
        private final String kisaAd;
        private final double haritaX;
        private final double haritaY;

        TsunamiKaynak(String ad, String kisaAd, double haritaX, double haritaY) {
            this.ad = ad;
            this.kisaAd = kisaAd;
            this.haritaX = haritaX;
            this.haritaY = haritaY;
        }

        public String getAd() {
            return ad;
        }

        public String getKisaAd() {
            return kisaAd;
        }

        public double getHaritaX() {
            return haritaX;
        }

        public double getHaritaY() {
            return haritaY;
        }

        @Override
        public String toString() {
            return ad;
        }
    }

    /** Haritada dalga animasyonu ile gosterilen aktif tsunami uyarisi. */
    public record AktifTsunami(TsunamiKaynak kaynak, double dalgaMetre,
                               List<Bolge> etkilenenKiyilar, long baslangicMs) {

        /** Kaynaktan kiyiya olan mesafeye gore tahmini yerel dalga yuksekligi (metre). */
        public double kiyiDalgaYuksekligi(Bolge kiyi) {
            double mesafePx = Math.hypot(kiyi.getX() - kaynak.getHaritaX(), kiyi.getY() - kaynak.getHaritaY());
            double oran = Math.max(0.62, Math.min(1.0, 1.0 - Math.max(0.0, mesafePx - 85.0) / 520.0));
            return Math.max(0.8, Math.round(dalgaMetre * oran * 10.0) / 10.0);
        }

        /** Haritada kiyi su baskini alani icin mantiksal etki yaricapi (px). */
        public double kiyiEtkiYaricapiPx(Bolge kiyi) {
            return 44.0 + kiyiDalgaYuksekligi(kiyi) * 8.2;
        }

        /** Verilen ilce ID'sinin aktif tsunami etki alaninda olup olmadigini dondurur. */
        public boolean kiyiEtkileniyorMu(int bolgeId) {
            for (Bolge b : etkilenenKiyilar) {
                if (b.getId() == bolgeId) return true;
            }
            return false;
        }
    }

    /** Deprem sonrasinda kiyiya ulasmak uzere olan yaklaşan tsunami uyari durumu. */
    public record YaklasanTsunami(TsunamiKaynak kaynak, double dalgaMetre,
                                  double kalanSn, double toplamSn, List<Bolge> riskliKiyilar) {
    }

    /** Otomatik tamamlanan tatbikatin kisa ozet bilgisi. */
    public record TamamlananTatbikat(String ozet, int toplamOlay, long sureSn, long bitisMs) {
    }

    /** Tatbikat sonunda otomatik olusturulan performans puanli operasyon karnesi. */
    public record OperasyonKarnesi(
            String senaryoAdi, int toplamOlay, int cozulenOlay, int kurtarilanKisi,
            int tahliyeBina, int gorevAlanEkipSayisi, double ortVarisSn,
            double toplamMesafeKm, String enHizliEkip, long toplamSureSn,
            int basariPuani, String harfNotu, String yorum, long bitisMs
    ) {
    }

    /** Haritada alev, duman ve havadan sondurme animasyonuyla gosterilen aktif orman yangini cephesi. */
    public record AktifOrmanYangini(IstanbulOrmani orman, YanginSebebi sebep, int ruzgarKmSa,
                                    int olayId, Bolge bolge, long baslangicMs) {
    }

    /** Istanbul Bogazi gemi carpismasi ve KBRN deniz kazasi noktalari. */
    public enum BogazKazaNoktasi {
        ORTAKOY_KURUCESME("Ortaköy - Kuruçeşme Boğaz Hattı", 4, 528, 232),
        RUMELI_HISARI("Rumeli Hisarı Dar Boğaz", 1, 528, 152),
        SARAYBURNU_KIZKULESI("Sarayburnu - Kız Kulesi Çıkışı", 6, 504, 352);

        private final String ad;
        private final int yakinBolgeId;
        private final int x;
        private final int y;

        BogazKazaNoktasi(String ad, int yakinBolgeId, int x, int y) {
            this.ad = ad;
            this.yakinBolgeId = yakinBolgeId;
            this.x = x;
            this.y = y;
        }

        public String getAd() { return ad; }
        public int getYakinBolgeId() { return yakinBolgeId; }
        public int getX() { return x; }
        public int getY() { return y; }

        @Override
        public String toString() { return ad; }
    }

    /** Bogaz kazasindaki KBRN madde turleri. */
    public enum KbrnMaddesi {
        HAM_PETROL("Ham Petrol Tanker Sızıntısı", "Deniz yüzeyinde petrol tabakası ve parlama riski"),
        AMONYAK_GAZI("Amonyak / Toksik Gaz Bulutu", "Rüzgar altı solunum riski — acil kıyı tahliyesi"),
        KIMYASAL_SOLVENT("Endüstriyel Kimyasal Solvent", "Deniz ekosistemi ve buharlaşma tehlikesi");

        private final String etiket;
        private final String riskNotu;

        KbrnMaddesi(String etiket, String riskNotu) {
            this.etiket = etiket;
            this.riskNotu = riskNotu;
        }

        public String getEtiket() { return etiket; }
        public String getRiskNotu() { return riskNotu; }

        @Override
        public String toString() { return etiket; }
    }

    /** Haritada tanker/petrol sizintisi/KBRN bariyeri ile gosterilen aktif Bogaz kazasi. */
    public record AktifBogazKazasi(BogazKazaNoktasi nokta, KbrnMaddesi madde, int olayId,
                                   Bolge bolge, long baslangicMs) {
    }

    /** Haritada termal tarama konisiyle gosterilen otonom Kesif IHA gorevi. */
    public record AktifIhaTaramasi(Bolge bolge, String ekipKodu, double x, double y,
                                   int isiImzaSayisi, long baslangicMs) {
    }

    /** Ilce bazli deprem hasar seviyesi. */
    public enum HasarSeviyesi {
        AGIR("Ağır Hasar / Enkaz", OncelikSeviyesi.KRITIK),
        YUKSEK("Orta-Ağır Hasar", OncelikSeviyesi.YUKSEK),
        HAFIF("Hafif Yapısal Hasar", OncelikSeviyesi.ORTA),
        YOK("Hasar Yok", OncelikSeviyesi.DUSUK);

        private final String etiket;
        private final OncelikSeviyesi oncelik;

        HasarSeviyesi(String etiket, OncelikSeviyesi oncelik) {
            this.etiket = etiket;
            this.oncelik = oncelik;
        }

        public String getEtiket() {
            return etiket;
        }

        public OncelikSeviyesi getOncelik() {
            return oncelik;
        }

        @Override
        public String toString() {
            return etiket;
        }
    }

    /** Tek bir ilcenin hesaplanan deprem etki raporu. */
    public record IlceEtkisi(Bolge bolge, double mesafeKm, double yerelSiddet,
                             HasarSeviyesi hasar, int tahminiEtkilenen, boolean ikincilYangin) {
    }

    /** Baslatmadan once onizleme ve harita cizimi icin tam deprem plani. */
    public record DepremPlani(Bolge merkezUssu, double buyukluk, boolean yolHasari, boolean ikincilYangin,
                              List<IlceEtkisi> etkilenenler, List<BolgeBaglantisi> kapanacakYollar,
                              double agirYaricapPx, double yuksekYaricapPx, double hafifYaricapPx) {

        public int toplamOlaySayisi() {
            int yangin = (int) etkilenenler.stream().filter(IlceEtkisi::ikincilYangin).count();
            return etkilenenler.size() + yangin;
        }

        public Map<Integer, HasarSeviyesi> hasarHaritasi() {
            Map<Integer, HasarSeviyesi> map = new LinkedHashMap<>();
            for (IlceEtkisi e : etkilenenler) {
                map.put(e.bolge().getId(), e.hasar());
            }
            return map;
        }
    }

    /** Haritada gorsel olarak gosterilen aktif tatbikat durumu. */
    public record AktifTatbikat(DepremPlani plan, long baslangicMs,
                                long sonArtciMs, Bolge artciMerkez, double artciBuyukluk) {
        public AktifTatbikat(DepremPlani plan, long baslangicMs) {
            this(plan, baslangicMs, 0L, null, 0.0);
        }
    }

    private static final double ZAYIFLAMA_KATSAYISI = 1.65;
    private static final double ESIK_AGIR = 5.85;
    private static final double ESIK_YUKSEK = 5.50;
    private static final double ESIK_HAFIF = 5.28;
    private static final double ZINCIR_TSUNAMI_GECIKME_SN = 3.5;
    private static final double ARTCI_GECIKME_SN = 7.0;
    private static final double OTOMATIK_BITIS_GECIKME_SN = 2.0;

    private final BolgeDao bolgeDao;
    private final RotaHesaplayici rotaHesaplayici;
    private final OlayServisi olayServisi;
    private final YonlendirmeServisi yonlendirmeServisi;
    private final SimulasyonServisi simulasyon;
    private final HasarliBinaDao hasarliBinaDao;

    private volatile AktifTatbikat aktifTatbikat;
    private volatile AktifTsunami aktifTsunami;
    private record PlanliKarar(String kararId, double gecikmeSn) {
    }

    private final List<AktifOrmanYangini> aktifOrmanYanginlari = new CopyOnWriteArrayList<>();
    private final List<AktifBogazKazasi> aktifBogazKazalari = new CopyOnWriteArrayList<>();
    private final List<AktifIhaTaramasi> aktifIhaTaramalari = new CopyOnWriteArrayList<>();
    private final java.util.Deque<PlanliKarar> bekleyenKararlar = new java.util.ArrayDeque<>();
    private double kararSayaciSn = 0.0;
    private volatile boolean artciBekliyor;
    private double artciKalanSn;
    private Bolge planlananArtciMerkez;
    private double planlananArtciMw;
    private volatile boolean tsunamiBekliyor;
    private double tsunamiKalanSn;
    private TsunamiKaynak planlananTsunamiKaynak;
    private double planlananDalgaM;
    private Kullanici tsunamiKaydeden;
    private volatile List<Bolge> planlananRiskliKiyilar = List.of();
    private final Set<Integer> tatbikatOlayIdleri = new HashSet<>();
    private volatile long tatbikatBaslangicMs;
    private volatile double bitisGeriSayimSn = -1.0;
    private double otomatikBitisKontrolSayaci = 0.0;
    private double bosBeklemeSn = 0.0;
    private volatile TamamlananTatbikat sonTamamlananTatbikat;
    private volatile OperasyonKarnesi sonKarne;
    private Consumer<OperasyonKarnesi> karneDinleyici;
    private int tatbikatEtkilenenToplam = 0;
    private double poyrazSicramaSayaci = 0.0;
    private boolean poyrazSicramasiOldu = false;
    private ToplanmaAlaniServisi toplanmaAlaniServisi;
    private AltyapiServisi altyapiServisi;
    private KrizKararServisi krizKararServisi;

    public DepremTatbikatiServisi(BolgeDao bolgeDao, RotaHesaplayici rotaHesaplayici,
                                  OlayServisi olayServisi, YonlendirmeServisi yonlendirmeServisi,
                                  SimulasyonServisi simulasyon) {
        this(bolgeDao, rotaHesaplayici, olayServisi, yonlendirmeServisi, simulasyon, null);
    }

    public DepremTatbikatiServisi(BolgeDao bolgeDao, RotaHesaplayici rotaHesaplayici,
                                  OlayServisi olayServisi, YonlendirmeServisi yonlendirmeServisi,
                                  SimulasyonServisi simulasyon, HasarliBinaDao hasarliBinaDao) {
        this.bolgeDao = bolgeDao;
        this.rotaHesaplayici = rotaHesaplayici;
        this.olayServisi = olayServisi;
        this.yonlendirmeServisi = yonlendirmeServisi;
        this.simulasyon = simulasyon;
        this.hasarliBinaDao = hasarliBinaDao;
    }

    public void setToplanmaAlaniServisi(ToplanmaAlaniServisi toplanmaAlaniServisi) {
        this.toplanmaAlaniServisi = toplanmaAlaniServisi;
    }

    public void setAltyapiServisi(AltyapiServisi altyapiServisi) {
        this.altyapiServisi = altyapiServisi;
    }

    public void setKrizKararServisi(KrizKararServisi krizKararServisi) {
        this.krizKararServisi = krizKararServisi;
    }

    public void setKarneDinleyici(Consumer<OperasyonKarnesi> karneDinleyici) {
        this.karneDinleyici = karneDinleyici;
    }

    public OperasyonKarnesi getSonKarne() {
        return sonKarne;
    }

    /**
     * Verilen merkez ussu ve buyukluk icin etki planini hesaplar (veritabanina yazmaz, onizleme icindir).
     */
    public DepremPlani planHesapla(Bolge merkezUssu, double buyukluk, boolean yolHasari, boolean ikincilYangin) {
        List<Bolge> tumBolgeler = bolgeDao.tumunuGetir();
        List<IlceEtkisi> etkilenenler = new ArrayList<>();

        int yanginHakki = (ikincilYangin && buyukluk >= 6.4) ? (buyukluk >= 7.1 ? 2 : 1) : 0;

        // Ilceleri merkez ussune uzakliga gore sirala
        List<Bolge> sirali = new ArrayList<>(tumBolgeler);
        sirali.sort(Comparator.comparingDouble(b -> mesafeKm(merkezUssu, b)));

        int maxIlce = buyukluk >= 7.2 ? 6 : (buyukluk >= 6.4 ? 5 : 3);
        int yanginSayaci = 0;
        for (Bolge b : sirali) {
            if (etkilenenler.size() >= maxIlce) break;
            double km = mesafeKm(merkezUssu, b);
            double siddet = yerelSiddet(buyukluk, km);
            HasarSeviyesi hasar = hasarSiniflandir(siddet, b.equals(merkezUssu), buyukluk);
            if (hasar == HasarSeviyesi.YOK) continue;

            // Nufus ve siddete bagli gercekci etkilenen kisi tahmini
            double nufusCarpani = Math.min(1.5, Math.max(0.7, b.getNufus() / 450_000.0));
            int taban = switch (hasar) {
                case AGIR -> 11 + (int) Math.round((siddet - ESIK_AGIR) * 6);
                case YUKSEK -> 5 + (int) Math.round((siddet - ESIK_YUKSEK) * 8);
                case HAFIF -> 2 + (int) Math.round((siddet - ESIK_HAFIF) * 5);
                case YOK -> 0;
            };
            int kisi = Math.max(1, (int) Math.round(taban * nufusCarpani));

            // Ikincil dogalgaz yangini: merkez ussune en yakin 2. veya 3. agir hasarli ilcede cikar
            boolean yanginVar = false;
            if (yanginSayaci < yanginHakki && hasar == HasarSeviyesi.AGIR && !b.equals(merkezUssu)) {
                yanginVar = true;
                yanginSayaci++;
            }
            etkilenenler.add(new IlceEtkisi(b, km, siddet, hasar, kisi, yanginVar));
        }

        // Ikincil yangin baska agir ilcede cikmadiysa ve buyukluk yuksekse merkez ussunde cikar
        if (yanginSayaci == 0 && yanginHakki > 0 && !etkilenenler.isEmpty()) {
            IlceEtkisi ilk = etkilenenler.get(0);
            etkilenenler.set(0, new IlceEtkisi(ilk.bolge(), ilk.mesafeKm(), ilk.yerelSiddet(),
                    ilk.hasar(), ilk.tahminiEtkilenen(), true));
        }

        List<BolgeBaglantisi> kapanacakYollar = yolHasari
                ? hasarliYollariSec(merkezUssu, buyukluk, tumBolgeler)
                : List.of();

        double agirPx = esikYaricapiPx(buyukluk, ESIK_AGIR);
        double yuksekPx = esikYaricapiPx(buyukluk, ESIK_YUKSEK);
        double hafifPx = esikYaricapiPx(buyukluk, ESIK_HAFIF);

        return new DepremPlani(merkezUssu, buyukluk, yolHasari, ikincilYangin,
                List.copyOf(etkilenenler), List.copyOf(kapanacakYollar),
                agirPx, yuksekPx, hafifPx);
    }

    /** Hesaplanan deprem planini baslatir; Mw >= 6.5 ise varsayilan olarak zincirleme tsunami de tetikler. */
    public DepremPlani tatbikatiBaslat(DepremPlani plan, Kullanici kaydeden) {
        return tatbikatiBaslat(plan, kaydeden, plan.buyukluk() >= 6.5);
    }

    /** Hesaplanan deprem planini gercekten baslatir: yol hasari, olaylar, sismik ses ve opsiyonel tsunami. */
    public DepremPlani tatbikatiBaslat(DepremPlani plan, Kullanici kaydeden, boolean tsunamiAktif) {
        synchronized (simulasyon.getKilit()) {
            // Onceki tatbikattan kalan kapali yollar ve hasarli binalar varsa temiz baslangic yap
            if (rotaHesaplayici.kapaliYolSayisi() > 0) {
                yonlendirmeServisi.tumYollariAc();
            }
            if (hasarliBinaDao != null) {
                hasarliBinaDao.tumunuTemizle();
            }

            this.tatbikatOlayIdleri.clear();
            this.tatbikatBaslangicMs = System.currentTimeMillis();
            this.bitisGeriSayimSn = -1.0;
            this.otomatikBitisKontrolSayaci = 0.0;
            this.bosBeklemeSn = 0.0;
            this.sonTamamlananTatbikat = null;
            if (altyapiServisi != null) {
                altyapiServisi.sifirla();
            }
            if (krizKararServisi != null) {
                krizKararServisi.sifirla();
            }
            this.tatbikatEtkilenenToplam = 0;
            this.poyrazSicramaSayaci = 0.0;
            this.poyrazSicramasiOldu = false;
            this.aktifBogazKazalari.clear();
            this.aktifIhaTaramalari.clear();
            this.aktifTatbikat = new AktifTatbikat(plan, System.currentTimeMillis());
            SesUtil.depremSesiCal();

            simulasyon.gunluk(String.format(
                    "[TATBİKAT] === DEPREM TATBİKATI BAŞLADI: Merkez Üssü %s | Mw %.1f | Etkilenen %d İlçe ===",
                    plan.merkezUssu().getAd(), plan.buyukluk(), plan.etkilenenler().size()));

            // 1) Hasar goren yol ve kopruleri kapat (Dijkstra hemen alternatif rotaya gecer)
            for (BolgeBaglantisi yol : plan.kapanacakYollar()) {
                yonlendirmeServisi.yolDurumuDegistir(yol, true);
            }

            // 2) Etkilenen her ilce icin deprem olayi ve hasarli/yikik bina envanteri olustur
            int yikikToplam = 0;
            int agirToplam = 0;
            int ortaToplam = 0;
            for (IlceEtkisi e : plan.etkilenenler()) {
                try {
                    String aciklama = aciklamaUret(plan, e);
                    Olay depremOlayi = olayServisi.ihbarKaydet(
                            OlayTuru.DEPREM,
                            e.hasar().getOncelik(),
                            e.bolge(),
                            aciklama,
                            "AFAD Sismik İzleme",
                            "112",
                            e.tahminiEtkilenen(),
                            kaydeden,
                            false);
                    if (depremOlayi != null && depremOlayi.getId() > 0) {
                        tatbikatOlayIdleri.add(depremOlayi.getId());
                    }
                    tatbikatEtkilenenToplam += e.tahminiEtkilenen();

                    if (hasarliBinaDao != null && depremOlayi != null) {
                        int[] sayilar = ilceHasarliBinalariUret(depremOlayi, e);
                        yikikToplam += sayilar[0];
                        agirToplam += sayilar[1];
                        ortaToplam += sayilar[2];
                    }

                    if (e.ikincilYangin()) {
                        int yanginEtkilenen = Math.max(2, e.tahminiEtkilenen() / 3);
                        Olay yanginOlayi = olayServisi.ihbarKaydet(
                                OlayTuru.YANGIN,
                                OncelikSeviyesi.YUKSEK,
                                e.bolge(),
                                String.format("Mw %.1f depremi sonrası doğalgaz hattı hasarı kaynaklı bina yangını", plan.buyukluk()),
                                "AFAD Sismik İzleme",
                                "112",
                                yanginEtkilenen,
                                kaydeden,
                                false);
                        if (yanginOlayi != null && yanginOlayi.getId() > 0) {
                            tatbikatOlayIdleri.add(yanginOlayi.getId());
                        }
                        tatbikatEtkilenenToplam += yanginEtkilenen;
                    }
                } catch (GecersizVeriException ignored) {
                    // Planlanan veriler gecerlidir
                }
            }
            if (yikikToplam + agirToplam + ortaToplam > 0) {
                simulasyon.gunluk(String.format(
                        "[ENKAZ] Deprem sonrası %d yıkık, %d ağır hasarlı, %d orta hasarlı bina uydu haritasında işaretlendi.",
                        yikikToplam, agirToplam, ortaToplam));
            }

            // 3) PriorityQueue sirasina gore (en kritik enkazlardan baslayarak) ekipleri yonlendir
            yonlendirmeServisi.bekleyenleriYonlendir();
            if (bekleyenKararlar.isEmpty()) {
                kararPlanla(KrizKararServisi.KARAR_TSUNAMI);
            }

            // 3b) Depremden kapanan kopru/yollara en yakin is makinelerini otomatik sevk et
            for (BolgeBaglantisi yol : plan.kapanacakYollar()) {
                try {
                    yonlendirmeServisi.yolAcmaEkibiGonder(yol);
                } catch (GecersizVeriException ignored) {
                }
            }

            // 3c) Mw >= 6.4 depremlerde enerji, dogalgaz ve GSM altyapi etkisini uygula + IHA kesif baslat
            if (altyapiServisi != null && plan.buyukluk() >= 6.4) {
                List<String> arizaRapor = altyapiServisi.depremAltyapiEtkisiUygula(
                        plan.merkezUssu(), plan.buyukluk(), bolgeDao.tumunuGetir());
                if (!arizaRapor.isEmpty()) {
                    simulasyon.gunluk("[ALTYAPI ALARM] Kesinti/Arıza: " + String.join(" | ", arizaRapor));
                    SesUtil.telsizAnonsuOku("Dikkat! " + plan.merkezUssu().getAd()
                            + " bölgesinde doğalgaz kaçağı ve enerji kesintisi tespit edildi.");
                }
            }
            if (plan.buyukluk() >= 6.4) {
                ihaTaramasiBaslat(plan.merkezUssu(), "IHA-01");
                kararPlanla(KrizKararServisi.KARAR_DEPREM, KrizKararServisi.KARAR_DEPREM_JENERATOR);
            }

            // 4) Mw >= 6.0 senaryolarda ~10 simulasyon saniyesi sonra otomatik artci sarsinti planla
            if (plan.buyukluk() >= 6.0) {
                this.artciKalanSn = ARTCI_GECIKME_SN;
                this.planlananArtciMw = Math.min(5.3, Math.round((4.5 + (plan.buyukluk() - 6.0) * 0.45) * 10.0) / 10.0);
                this.planlananArtciMerkez = plan.etkilenenler().size() > 1
                        ? plan.etkilenenler().get(1).bolge()
                        : plan.merkezUssu();
                this.artciBekliyor = true;
            } else {
                this.artciBekliyor = false;
            }

            // 5) Mw >= 6.5 ve tsunami aktifse ~8 sn sonra zincirleme Marmara tsunamisi tetikle
            if (tsunamiAktif && plan.buyukluk() >= 6.5) {
                this.tsunamiKalanSn = ZINCIR_TSUNAMI_GECIKME_SN;
                this.planlananTsunamiKaynak = enYakinTsunamiKaynagi(plan.merkezUssu());
                this.planlananDalgaM = Math.min(5.2, Math.round((2.0 + (plan.buyukluk() - 6.5) * 2.2) * 10.0) / 10.0);
                this.tsunamiKaydeden = kaydeden;
                this.planlananRiskliKiyilar = List.copyOf(
                        tsunamiEtkilenenKiyilar(this.planlananTsunamiKaynak, this.planlananDalgaM));
                this.tsunamiBekliyor = true;
            } else {
                this.tsunamiBekliyor = false;
                this.planlananRiskliKiyilar = List.of();
                this.aktifTsunami = null;
            }

            simulasyon.durumDegistiBildir();
            return plan;
        }
    }

    /** Tek basina veya deprem sonrasi Marmara kiyi tsunami alarmi baslatir. */
    public AktifTsunami tsunamiBaslat(TsunamiKaynak kaynak, double dalgaMetre, Kullanici kaydeden) {
        synchronized (simulasyon.getKilit()) {
            if (this.aktifTatbikat == null) {
                this.tatbikatOlayIdleri.clear();
                this.tatbikatBaslangicMs = System.currentTimeMillis();
                this.sonTamamlananTatbikat = null;
            if (altyapiServisi != null) {
                altyapiServisi.sifirla();
            }
            if (krizKararServisi != null) {
                krizKararServisi.sifirla();
            }
                this.tatbikatEtkilenenToplam = 0;
            }
            this.bitisGeriSayimSn = -1.0;
            this.otomatikBitisKontrolSayaci = 0.0;
            this.bosBeklemeSn = 0.0;
            this.tsunamiBekliyor = false;
            this.planlananRiskliKiyilar = List.of();
            List<Bolge> kiyilar = tsunamiEtkilenenKiyilar(kaynak, dalgaMetre);
            this.aktifTsunami = new AktifTsunami(kaynak, dalgaMetre, kiyilar, System.currentTimeMillis());
            SesUtil.tsunamiSirenCal();

            String ilceAdlari = kiyilar.stream().map(Bolge::getAd).collect(java.util.stream.Collectors.joining(", "));
            simulasyon.gunluk(String.format(
                    "[TSUNAMI] === MARMARA TSUNAMİ ALARMI: %s | Dalga: %.1f m | Risk Altındaki Kıyılar: %s ===",
                    kaynak.getAd(), dalgaMetre, ilceAdlari));

            for (int i = 0; i < kiyilar.size(); i++) {
                Bolge b = kiyilar.get(i);
                OncelikSeviyesi oncelik = i < 2 ? OncelikSeviyesi.KRITIK : OncelikSeviyesi.YUKSEK;
                int etkilenen = Math.max(6, (int) Math.round(dalgaMetre * 4.2) - i * 2);
                String aciklama = String.format(
                        "Marmara kıyısında %.1f m tsunami dalgası ve kıyı su baskını (Kaynak: %s)",
                        dalgaMetre, kaynak.getKisaAd());
                try {
                    Olay tsOlay = olayServisi.ihbarKaydet(
                            OlayTuru.TSUNAMI, oncelik, b, aciklama,
                            "AFAD Tsunami Erken Uyarı", "112", etkilenen, kaydeden, false);
                    if (tsOlay != null && tsOlay.getId() > 0) {
                        tatbikatOlayIdleri.add(tsOlay.getId());
                    }
                    tatbikatEtkilenenToplam += etkilenen;
                } catch (GecersizVeriException ignored) {
                }
            }

            yonlendirmeServisi.bekleyenleriYonlendir();
            if (bekleyenKararlar.isEmpty()) {
                kararPlanla(KrizKararServisi.KARAR_TSUNAMI);
            }
            simulasyon.durumDegistiBildir();
            return this.aktifTsunami;
        }
    }

    public List<Bolge> tsunamiEtkilenenKiyilar(TsunamiKaynak kaynak, double dalgaMetre) {
        int hedefSay = dalgaMetre >= 3.2 ? 4 : 3;
        return bolgeDao.tumunuGetir().stream()
                .filter(b -> KIYI_BOLGE_IDLERI.contains(b.getId()))
                .sorted(Comparator.comparingDouble(b -> Math.hypot(b.getX() - kaynak.getHaritaX(), b.getY() - kaynak.getHaritaY())))
                .limit(hedefSay)
                .toList();
    }

    private TsunamiKaynak enYakinTsunamiKaynagi(Bolge b) {
        TsunamiKaynak sec = TsunamiKaynak.ORTA_MARMARA;
        double minD = Double.POSITIVE_INFINITY;
        for (TsunamiKaynak k : TsunamiKaynak.values()) {
            double d = Math.hypot(b.getX() - k.getHaritaX(), b.getY() - k.getHaritaY());
            if (d < minD) {
                minD = d;
                sec = k;
            }
        }
        return sec;
    }

    /** Secili Istanbul ormani ve cikis sebebine gore orman yangini tatbikati baslatir. */
    public AktifOrmanYangini ormanYanginiBaslat(IstanbulOrmani orman, YanginSebebi sebep,
                                                int ruzgarKmSa, boolean ikinciOcak, Kullanici kaydeden) {
        synchronized (simulasyon.getKilit()) {
            if (this.aktifTatbikat == null && this.aktifTsunami == null && this.aktifOrmanYanginlari.isEmpty()) {
                this.tatbikatOlayIdleri.clear();
                this.tatbikatBaslangicMs = System.currentTimeMillis();
                this.sonTamamlananTatbikat = null;
            if (altyapiServisi != null) {
                altyapiServisi.sifirla();
            }
            if (krizKararServisi != null) {
                krizKararServisi.sifirla();
            }
                this.tatbikatEtkilenenToplam = 0;
            }
            this.bitisGeriSayimSn = -1.0;
            this.otomatikBitisKontrolSayaci = 0.0;
            this.bosBeklemeSn = 0.0;
            this.poyrazSicramaSayaci = 0.0;
            this.poyrazSicramasiOldu = false;

            SesUtil.yanginSirenCal();
            AktifOrmanYangini ilk = tekOrmanYanginiOlustur(orman, sebep, ruzgarKmSa, kaydeden);
            if (ilk.bolge() != null) {
                ihaTaramasiBaslat(ilk.bolge(), "IHA-01");
            }
            if (ruzgarKmSa >= 25) {
                kararPlanla(KrizKararServisi.KARAR_ORMAN, KrizKararServisi.KARAR_ORMAN_UCAK);
            }
            if (ikinciOcak) {
                IstanbulOrmani ikinci = komsuOrmanSec(orman);
                if (ikinci != null) {
                    tekOrmanYanginiOlustur(ikinci, sebep, Math.max(15, ruzgarKmSa - 6), kaydeden);
                }
            }
            yonlendirmeServisi.bekleyenleriYonlendir();
            if (bekleyenKararlar.isEmpty()) {
                kararPlanla(KrizKararServisi.KARAR_TSUNAMI);
            }
            simulasyon.durumDegistiBildir();
            return ilk;
        }
    }

    private AktifOrmanYangini tekOrmanYanginiOlustur(IstanbulOrmani orman, YanginSebebi sebep,
                                                      int ruzgarKmSa, Kullanici kaydeden) {
        Bolge bolge = bolgeDao.bolgeGetir(orman.getBolgeId());
        if (bolge == null) {
            List<Bolge> tum = bolgeDao.tumunuGetir();
            if (!tum.isEmpty()) bolge = tum.get(0);
        }
        OncelikSeviyesi oncelik = (sebep == YanginSebebi.KUNDAKLAMA || ruzgarKmSa >= 45)
                ? OncelikSeviyesi.KRITIK : OncelikSeviyesi.YUKSEK;
        String aciklama = String.format("[Sebep: %s] %s bölgesinde %d km/sa rüzgarla yayılan orman yangını. %s",
                sebep.getEtiket(), orman.getAd(), ruzgarKmSa, sebep.getKisaAciklama());
        int etkilenen = Math.max(2, ruzgarKmSa >= 45 ? 8 : 4);
        Olay olay = null;
        try {
            olay = olayServisi.ihbarKaydet(
                    OlayTuru.ORMAN_YANGINI, oncelik, bolge, aciklama,
                    "OGM Orman Gözetleme Kulesi", "112", etkilenen, kaydeden, false);
        } catch (GecersizVeriException ignored) {
        }
        int olayId = (olay != null) ? olay.getId() : 0;
        if (olayId > 0) {
            tatbikatOlayIdleri.add(olayId);
        }
        tatbikatEtkilenenToplam += etkilenen;
        AktifOrmanYangini kayit = new AktifOrmanYangini(
                orman, sebep, ruzgarKmSa, olayId, bolge, System.currentTimeMillis());
        aktifOrmanYanginlari.removeIf(y -> y.orman() == orman);
        aktifOrmanYanginlari.add(kayit);

        simulasyon.gunluk(String.format(
                "[ORMAN YANGINI] === %s (%s) | Sebep: %s | Rüzgar: %d km/sa | Uçak & Arazöz sevk ediliyor ===",
                orman.getAd(), bolge != null ? bolge.getAd() : "-", sebep.getEtiket(), ruzgarKmSa));
        if (sebep.isPolisGerekli()) {
            simulasyon.gunluk("[ASAYİŞ] Kundaklama şüphesi tespit edildi — Polis ve Olay Yeri İnceleme sevk ediliyor!");
        }
        return kayit;
    }

    /** Tekil + Yeni Ihbar uzerinden acilan orman yangini olayini haritadaki en yakin ormanla eslestirir. */
    public void manuelOrmanYanginiKaydet(Olay olay) {
        if (olay == null || olay.getTur() != OlayTuru.ORMAN_YANGINI || olay.getBolge() == null) return;
        synchronized (simulasyon.getKilit()) {
            for (AktifOrmanYangini mevcut : aktifOrmanYanginlari) {
                if (mevcut.olayId() == olay.getId() && olay.getId() > 0) return;
            }
            IstanbulOrmani orman = IstanbulOrmani.enYakinOrman(olay.getBolge());
            YanginSebebi sebep = YanginSebebi.tespitEt(olay.getAciklama());
            if (olay.getId() > 0) {
                tatbikatOlayIdleri.add(olay.getId());
            }
            if (tatbikatBaslangicMs == 0) {
                tatbikatBaslangicMs = System.currentTimeMillis();
            }
            aktifOrmanYanginlari.add(new AktifOrmanYangini(
                    orman, sebep, 28, olay.getId(), olay.getBolge(), System.currentTimeMillis()));
            if (sebep.isPolisGerekli()) {
                simulasyon.gunluk("[ASAYİŞ] İhbar #" + olay.getId() + " kundaklama şüphesi — Polis ekibi dahil edildi.");
            }
        }
    }

    private IstanbulOrmani komsuOrmanSec(IstanbulOrmani ana) {
        for (IstanbulOrmani o : IstanbulOrmani.values()) {
            if (o != ana && o.getYaka().equals(ana.getYaka())) return o;
        }
        for (IstanbulOrmani o : IstanbulOrmani.values()) {
            if (o != ana) return o;
        }
        return null;
    }

    public List<AktifOrmanYangini> getAktifOrmanYanginlari() {
        return List.copyOf(aktifOrmanYanginlari);
    }

    public boolean aktifOrmanYanginiVarMi() {
        return !aktifOrmanYanginlari.isEmpty();
    }

    public Optional<AktifOrmanYangini> olayIcinOrmanYangini(int olayId) {
        if (olayId <= 0) return Optional.empty();
        for (AktifOrmanYangini y : aktifOrmanYanginlari) {
            if (y.olayId() == olayId) return Optional.of(y);
        }
        return Optional.empty();
    }

    /** Istanbul Bogazi gemi carpismasi & KBRN kimyasal sizinti senaryosunu baslatir. */
    public AktifBogazKazasi bogazKazasiBaslat(BogazKazaNoktasi nokta, KbrnMaddesi madde,
                                              int etkilenen, Kullanici kaydeden) {
        synchronized (simulasyon.getKilit()) {
            if (this.aktifTatbikat == null && this.aktifTsunami == null
                    && this.aktifOrmanYanginlari.isEmpty() && this.aktifBogazKazalari.isEmpty()) {
                this.tatbikatOlayIdleri.clear();
                this.tatbikatBaslangicMs = System.currentTimeMillis();
                this.sonTamamlananTatbikat = null;
            if (altyapiServisi != null) {
                altyapiServisi.sifirla();
            }
            if (krizKararServisi != null) {
                krizKararServisi.sifirla();
            }
                this.tatbikatEtkilenenToplam = 0;
            }
            this.bitisGeriSayimSn = -1.0;
            this.otomatikBitisKontrolSayaci = 0.0;
            this.bosBeklemeSn = 0.0;

            BogazKazaNoktasi secNokta = nokta != null ? nokta : BogazKazaNoktasi.ORTAKOY_KURUCESME;
            KbrnMaddesi secMadde = madde != null ? madde : KbrnMaddesi.HAM_PETROL;
            Bolge bolge = bolgeDao.bolgeGetir(secNokta.getYakinBolgeId());
            if (bolge == null) {
                List<Bolge> tum = bolgeDao.tumunuGetir();
                if (!tum.isEmpty()) bolge = tum.get(0);
            }
            int kisi = Math.max(4, etkilenen);
            String aciklama = String.format("[Boğaz KBRN: %s] %s noktasında tanker çarpışması ve sızıntı (%s)",
                    secMadde.getEtiket(), secNokta.getAd(), secMadde.getRiskNotu());
            Olay olay = null;
            try {
                olay = olayServisi.ihbarKaydet(
                        OlayTuru.KBRN_DENIZ_KAZASI, OncelikSeviyesi.KRITIK, bolge,
                        aciklama, "Kıyı Emniyeti VTS Radar", "112", kisi, kaydeden, false);
            } catch (GecersizVeriException ignored) {
            }
            int olayId = olay != null ? olay.getId() : 0;
            if (olayId > 0) {
                tatbikatOlayIdleri.add(olayId);
            }
            tatbikatEtkilenenToplam += kisi;
            AktifBogazKazasi kayit = new AktifBogazKazasi(
                    secNokta, secMadde, olayId, bolge, System.currentTimeMillis());
            aktifBogazKazalari.removeIf(k -> k.nokta() == secNokta);
            aktifBogazKazalari.add(kayit);

            if (bolge != null) {
                ihaTaramasiBaslat(bolge, "IHA-02");
            }
            kararPlanla(KrizKararServisi.KARAR_BOGAZ, KrizKararServisi.KARAR_BOGAZ_AKINTI);

            SesUtil.kbrnSirenCal();
            simulasyon.gunluk(String.format(
                    "[BOĞAZ KBRN] === %s | %s | Boğaz trafiği durduruldu, KBRN & Sahil Güvenlik sevk ediliyor ===",
                    secNokta.getAd(), secMadde.getEtiket()));
            SesUtil.telsizAnonsuOku("Acil KBRN alarmı! " + secNokta.getAd() + " noktasında gemi kazası ve "
                    + secMadde.getEtiket() + " tespit edildi.");
            yonlendirmeServisi.bekleyenleriYonlendir();
            if (bekleyenKararlar.isEmpty()) {
                kararPlanla(KrizKararServisi.KARAR_TSUNAMI);
            }
            simulasyon.durumDegistiBildir();
            return kayit;
        }
    }

    /** Belirli ilce uzerinde otonom termal IHA kesif taramasi katmani acar. */
    public AktifIhaTaramasi ihaTaramasiBaslat(Bolge hedef, String ekipKodu) {
        if (hedef == null) return null;
        int isiSay = 3 + Math.abs(hedef.getId() % 4);
        String kod = (ekipKodu == null || ekipKodu.isBlank()) ? "IHA-01" : ekipKodu;
        AktifIhaTaramasi tarama = new AktifIhaTaramasi(
                hedef, kod, hedef.getX(), hedef.getY(), isiSay, System.currentTimeMillis());
        aktifIhaTaramalari.removeIf(t -> t.bolge().getId() == hedef.getId());
        aktifIhaTaramalari.add(tarama);
        simulasyon.gunluk(String.format(
                "[KEŞİF İHA] %s → %s bölgesinde FLIR termal tarama başlattı (%d canlı ısı sinyali tespit edildi).",
                kod, hedef.getAd(), isiSay));
        simulasyon.durumDegistiBildir();
        return tarama;
    }

    public List<AktifBogazKazasi> getAktifBogazKazalari() {
        return List.copyOf(aktifBogazKazalari);
    }

    public List<AktifIhaTaramasi> getAktifIhaTaramalari() {
        return List.copyOf(aktifIhaTaramalari);
    }

    private void kararPlanla(String... kararIdleri) {
        bekleyenKararlar.clear();
        kararSayaciSn = 0.0;
        if (kararIdleri == null) return;
        for (int i = 0; i < kararIdleri.length; i++) {
            String id = kararIdleri[i];
            if (id != null && !id.isBlank()) {
                bekleyenKararlar.addLast(new PlanliKarar(id, i == 0 ? 3.5 : 6.0));
            }
        }
    }

    /** Simulasyon her tikte cagirir; duraklatma ve hiz carpanina uyumlu artci, tsunami ve otomatik bitis zamanlayici. */
    public void simulasyonAdimi(double dtSn) {
        if (!artciBekliyor && !tsunamiBekliyor && bekleyenKararlar.isEmpty()
                && aktifTatbikat == null && aktifTsunami == null
                && aktifOrmanYanginlari.isEmpty() && aktifBogazKazalari.isEmpty()
                && aktifIhaTaramalari.isEmpty() && tatbikatOlayIdleri.isEmpty()) return;
        synchronized (simulasyon.getKilit()) {
            boolean tatbikatSuruyor = aktifTatbikat != null || aktifTsunami != null
                    || !aktifOrmanYanginlari.isEmpty() || !aktifBogazKazalari.isEmpty();
            if (tatbikatSuruyor && !bekleyenKararlar.isEmpty()
                    && krizKararServisi != null && !krizKararServisi.isKararEkranda()) {
                kararSayaciSn += dtSn;
                if (kararSayaciSn >= bekleyenKararlar.peekFirst().gecikmeSn()) {
                    PlanliKarar siradaki = bekleyenKararlar.pollFirst();
                    kararSayaciSn = 0.0;
                    krizKararServisi.tetikle(siradaki.kararId());
                }
            }
            if (tsunamiBekliyor) {
                tsunamiKalanSn -= dtSn;
                if (tsunamiKalanSn <= 0) {
                    tsunamiBekliyor = false;
                    tsunamiBaslat(planlananTsunamiKaynak, planlananDalgaM, tsunamiKaydeden);
                }
            }
            if (artciBekliyor && aktifTatbikat != null) {
                artciKalanSn -= dtSn;
                if (artciKalanSn <= 0) {
                    artciBekliyor = false;
                    aktifTatbikat = new AktifTatbikat(
                            aktifTatbikat.plan(),
                            aktifTatbikat.baslangicMs(),
                            System.currentTimeMillis(),
                            planlananArtciMerkez,
                            planlananArtciMw);
                    SesUtil.artciSesiCal();
                    simulasyon.gunluk(String.format(
                            "[ARTÇI] Artçı sarsıntı kaydedildi: %s (Mw %.1f)! Saha ekipleri enkaz bölgelerinde tedbirli olmalı.",
                            planlananArtciMerkez.getAd(), planlananArtciMw));
                    simulasyon.durumDegistiBildir();
                }
            }

            // Firtina & Poyraz modunda tek odakta baslayan orman yangini ~5.5 sn sonra komsu ormana sicrar
            if (!aktifOrmanYanginlari.isEmpty() && aktifOrmanYanginlari.size() < 2
                    && rotaHesaplayici.getOrtamKosulu() == OrtamKosulu.FIRTINA_POYRAZ
                    && !poyrazSicramasiOldu) {
                poyrazSicramaSayaci += dtSn;
                if (poyrazSicramaSayaci >= 5.5) {
                    poyrazSicramasiOldu = true;
                    AktifOrmanYangini kaynakYangin = aktifOrmanYanginlari.get(0);
                    IstanbulOrmani komsu = komsuOrmanSec(kaynakYangin.orman());
                    if (komsu != null) {
                        AktifOrmanYangini sicrayan = tekOrmanYanginiOlustur(
                                komsu, kaynakYangin.sebep(), OrtamKosulu.FIRTINA_POYRAZ.getRuzgarKmSa(), null);
                        simulasyon.gunluk(String.format(
                                "[RÜZGAR SIÇRAMASI] %d km/sa poyraz alevleri %s bölgesine sıçrattı!",
                                OrtamKosulu.FIRTINA_POYRAZ.getRuzgarKmSa(), sicrayan.orman().getAd()));
                        yonlendirmeServisi.bekleyenleriYonlendir();
            if (bekleyenKararlar.isEmpty()) {
                kararPlanla(KrizKararServisi.KARAR_TSUNAMI);
            }
                        simulasyon.durumDegistiBildir();
                    }
                }
            }

            // Kapanan orman yanginlarini sahadaki son ucak/arazoz müdahalesi bitince haritadan kaldir
            if (!aktifOrmanYanginlari.isEmpty()) {
                List<Olay> aciklar = olayServisi.aktifOlaylarSirali();
                List<SimulasyonServisi.AktifGorev> gorevler = simulasyon.getAktifGorevler();
                boolean degisti = aktifOrmanYanginlari.removeIf(y -> {
                    if (y.olayId() <= 0) return false;
                    for (Olay o : aciklar) {
                        if (o.getId() == y.olayId()) return false;
                    }
                    for (SimulasyonServisi.AktifGorev g : gorevler) {
                        if (g.getOlay() != null && g.getOlay().getId() == y.olayId()
                                && g.getFaz() == SimulasyonServisi.Faz.MUDAHALE) {
                            return false;
                        }
                    }
                    return true;
                });
                if (degisti) {
                    simulasyon.durumDegistiBildir();
                }
            }

            // Kapanan Bogaz KBRN kazalarini ve suresi dolan IHA taramalarini kaldir
            if (!aktifBogazKazalari.isEmpty()) {
                List<Olay> aciklar = olayServisi.aktifOlaylarSirali();
                boolean kazaDegisti = aktifBogazKazalari.removeIf(k -> {
                    if (k.olayId() <= 0) return false;
                    for (Olay o : aciklar) {
                        if (o.getId() == k.olayId()) return false;
                    }
                    return true;
                });
                if (kazaDegisti) {
                    simulasyon.durumDegistiBildir();
                }
            }
            if (!aktifIhaTaramalari.isEmpty()) {
                long simdiMs = System.currentTimeMillis();
                if (aktifIhaTaramalari.removeIf(t -> simdiMs - t.baslangicMs() > 18_000L
                        && simulasyon.getAktifGorevler().stream()
                                .noneMatch(g -> g.getEkip().getTur() == EkipTuru.KESIF_IHA))) {
                    simulasyon.durumDegistiBildir();
                }
            }

            // Otomatik tatbikat bitis kontrolu
            if ((aktifTatbikat != null || aktifTsunami != null || !aktifOrmanYanginlari.isEmpty()
                    || !aktifBogazKazalari.isEmpty() || !tatbikatOlayIdleri.isEmpty()) && !tsunamiBekliyor) {
                if (!simulasyon.getAktifGorevler().isEmpty()) {
                    bitisGeriSayimSn = -1.0;
                    bosBeklemeSn = 0.0;
                    otomatikBitisKontrolSayaci = 0.0;
                } else if (bitisGeriSayimSn >= 0.0) {
                    bitisGeriSayimSn -= dtSn;
                    if (bitisGeriSayimSn <= 0.0) {
                        tatbikatiOtomatikBitir();
                    }
                } else {
                    otomatikBitisKontrolSayaci += dtSn;
                    if (otomatikBitisKontrolSayaci >= 0.5) {
                        otomatikBitisKontrolSayaci = 0.0;
                        if (!acikTatbikatOlayiVarMi()) {
                            artciBekliyor = false;
                            bitisGeriSayimSn = OTOMATIK_BITIS_GECIKME_SN;
                            simulasyon.gunluk("[TATBİKAT] Tüm afet olayları, enkaz tahliyeleri ve saha görevleri tamamlandı! Tatbikat 2 sn içinde otomatik sonlanacak.");
                            simulasyon.durumDegistiBildir();
                        } else {
                            yonlendirmeServisi.bekleyenleriYonlendir();
            if (bekleyenKararlar.isEmpty()) {
                kararPlanla(KrizKararServisi.KARAR_TSUNAMI);
            }
                            if (simulasyon.getAktifGorevler().isEmpty() && rotaHesaplayici.kapaliYolSayisi() > 0) {
                                yonlendirmeServisi.tumYollariAc();
                                yonlendirmeServisi.bekleyenleriYonlendir();
            if (bekleyenKararlar.isEmpty()) {
                kararPlanla(KrizKararServisi.KARAR_TSUNAMI);
            }
                            }
                            if (simulasyon.getAktifGorevler().isEmpty()) {
                                bosBeklemeSn += 0.5;
                                if (bosBeklemeSn >= 6.0) {
                                    artciBekliyor = false;
                                    bitisGeriSayimSn = OTOMATIK_BITIS_GECIKME_SN;
                                    simulasyon.gunluk("[TATBİKAT] Kuyrukta ekip bekleniyor olsa da saha aktivitesi tamamlandı; tatbikat 2 sn içinde sonlanacak.");
                                    simulasyon.durumDegistiBildir();
                                }
                            } else {
                                bosBeklemeSn = 0.0;
                            }
                        }
                    }
                }
            }
        }
    }

    private boolean acikTatbikatOlayiVarMi() {
        if (tatbikatOlayIdleri.isEmpty()) return false;
        for (Olay o : olayServisi.aktifOlaylarSirali()) {
            if (tatbikatOlayIdleri.contains(o.getId())) {
                return true;
            }
        }
        return false;
    }

    private void tatbikatiOtomatikBitir() {
        long bitisMs = System.currentTimeMillis();
        long sureSn = tatbikatBaslangicMs > 0
                ? Math.max(1L, (bitisMs - tatbikatBaslangicMs) / 1000L)
                : 1L;
        String baslik;
        if (aktifTatbikat != null && aktifTsunami != null) baslik = "Deprem + Tsunami";
        else if (aktifTatbikat != null) baslik = "Deprem Tatbikatı";
        else if (aktifTsunami != null) baslik = "Tsunami Alarmı";
        else if (!aktifBogazKazalari.isEmpty()) baslik = "Boğaz KBRN Kazası";
        else baslik = "Orman Yangını";
        int toplamOlay = tatbikatOlayIdleri.size();

        OperasyonKarnesi uretilenKarne = karneOlustur(baslik, toplamOlay, sureSn, bitisMs);
        this.sonKarne = uretilenKarne;
        this.sonTamamlananTatbikat = new TamamlananTatbikat(baslik, toplamOlay, sureSn, bitisMs);
        this.artciBekliyor = false;
        this.tsunamiBekliyor = false;
        this.bekleyenKararlar.clear();
        this.kararSayaciSn = 0.0;
        this.planlananRiskliKiyilar = List.of();
        this.aktifTatbikat = null;
        this.aktifTsunami = null;
        this.aktifOrmanYanginlari.clear();
        this.aktifBogazKazalari.clear();
        this.aktifIhaTaramalari.clear();
        this.tatbikatOlayIdleri.clear();
        this.bitisGeriSayimSn = -1.0;
        this.bosBeklemeSn = 0.0;
        this.poyrazSicramaSayaci = 0.0;
        this.poyrazSicramasiOldu = false;
        if (rotaHesaplayici.kapaliYolSayisi() > 0) {
            yonlendirmeServisi.tumYollariAc();
        }
        SesUtil.tatbikatBitisSesiCal();
        simulasyon.gunluk(String.format(
                "[TATBİKAT] === TATBİKAT OTOMATİK TAMAMLANDI (%s): %d olay çözüldü (%d sn) | Puan: %d (%s). ===",
                baslik, toplamOlay, sureSn, uretilenKarne.basariPuani(), uretilenKarne.harfNotu()));
        simulasyon.durumDegistiBildir();
        if (karneDinleyici != null) {
            karneDinleyici.accept(uretilenKarne);
        }
    }

    /** Tatbikat verilerinden puanli ve harf notlu operasyon karnesi uretir. */
    public OperasyonKarnesi karneOlustur(String senaryoAdi, int toplamOlay, long toplamSureSn, long bitisMs) {
        Set<Integer> gorevEkipIdler = new HashSet<>();
        double toplamMesafe = 0.0;
        double toplamVarisSn = 0.0;
        int varisSay = 0;
        String enHizliEkip = "-";
        double minVarisSn = Double.POSITIVE_INFINITY;

        if (olayServisi != null) {
            for (Integer oid : tatbikatOlayIdleri) {
                for (Gorevlendirme g : olayServisi.gorevlendirmeler(oid)) {
                    gorevEkipIdler.add(g.getEkipId());
                    toplamMesafe += g.getMesafeKm();
                    if (g.getAtamaZamani() != null && g.getVarisZamani() != null) {
                        double sn = Math.max(0.5, Duration.between(g.getAtamaZamani(), g.getVarisZamani()).toMillis() / 1000.0);
                        toplamVarisSn += sn;
                        varisSay++;
                        if (sn < minVarisSn) {
                            minVarisSn = sn;
                            enHizliEkip = String.format("%s (%.1f sn)", g.getEkipKodu(), sn);
                        }
                    }
                }
            }
        }

        int tahliyeBina = 0;
        if (hasarliBinaDao != null) {
            for (HasarliBina hb : hasarliBinaDao.tumunuGetir()) {
                if (hb.getDurum() == BinaHasarDurumu.TAHLIYE_EDILDI) {
                    tahliyeBina++;
                }
            }
        }

        double ortVarisSn = varisSay > 0 ? Math.round((toplamVarisSn / varisSay) * 10.0) / 10.0
                : Math.min(4.8, Math.max(1.2, toplamSureSn * 0.25));
        int ekipSay = Math.max(gorevEkipIdler.size(), Math.min(toplamOlay * 2, 12));
        int kurtarilan = Math.max(tatbikatEtkilenenToplam, tahliyeBina * 3);

        int puan = 100;
        if (ortVarisSn > 6.0) puan -= (int) Math.min(18, Math.round((ortVarisSn - 6.0) * 2.5));
        if (toplamSureSn > 45) puan -= (int) Math.min(12, (toplamSureSn - 45) / 5);
        if (rotaHesaplayici.kapaliYolSayisi() > 0) puan -= 4;
        int kararBonus = krizKararServisi != null ? krizKararServisi.toplamBonusPuan() : 0;
        puan = Math.max(68, Math.min(100, puan + kararBonus));

        String harfNotu = puan >= 95 ? "A+" : (puan >= 88 ? "A" : (puan >= 82 ? "B+" : (puan >= 75 ? "B" : "C")));
        String yorum = switch (harfNotu) {
            case "A+" -> "Olağanüstü koordinasyon: Tüm afet cephelerine rekor sürede ve tam kapasiteyle müdahale edildi.";
            case "A" -> "Yüksek operasyonel başarı: Dinamik Dijkstra rotaları ve saha ekipleri uyum içinde çalıştı.";
            case "B+" -> "Başarılı müdahale: Yoğun afet yüküne rağmen tüm kritik çağrılar zamanında kapatıldı.";
            case "B" -> "İyi koordinasyon: Darboğaz ve kapalı yollara rağmen tahliye süreçleri tamamlandı.";
            default -> "Tamamlandı: Ekip yoğunluğu nedeniyle bazı birimlerde bekleme oluştu.";
        };

        return new OperasyonKarnesi(
                senaryoAdi,
                toplamOlay,
                toplamOlay,
                kurtarilan,
                tahliyeBina,
                ekipSay,
                ortVarisSn,
                Math.round(toplamMesafe * 10.0) / 10.0,
                enHizliEkip,
                Math.max(1L, toplamSureSn),
                puan,
                harfNotu,
                yorum,
                bitisMs);
    }

    /** Aktif deprem halkalari ve tsunami dalgasini durdurup yollari acar; bina enkaz kayitlarini korur. */
    public void tatbikatiDurdur() {
        synchronized (simulasyon.getKilit()) {
            this.artciBekliyor = false;
            this.tsunamiBekliyor = false;
            this.bekleyenKararlar.clear();
            this.kararSayaciSn = 0.0;
            this.planlananRiskliKiyilar = List.of();
            this.aktifTatbikat = null;
            this.aktifTsunami = null;
            this.aktifOrmanYanginlari.clear();
            this.aktifBogazKazalari.clear();
            this.aktifIhaTaramalari.clear();
            this.tatbikatOlayIdleri.clear();
            this.bitisGeriSayimSn = -1.0;
            this.bosBeklemeSn = 0.0;
            yonlendirmeServisi.tumYollariAc();
            simulasyon.gunluk("[TATBİKAT] Tatbikat katmanı kapatıldı, yollar açıldı (bina kayıtları korundu).");
            simulasyon.durumDegistiBildir();
        }
    }

    /** Harita ve tablodaki hasarli/tahliye edilmis bina kayitlarini temizler. */
    public void hasarliBinalariTemizle() {
        synchronized (simulasyon.getKilit()) {
            if (hasarliBinaDao != null) {
                hasarliBinaDao.tumunuTemizle();
            }
            simulasyon.gunluk("[ENKAZ] Haritadaki hasarlı/tahliye edilmiş bina kayıtları temizlendi.");
            simulasyon.durumDegistiBildir();
        }
    }

    /** Haritadaki deprem halkalarini ve tsunami dalgalarini kaldirir, tatbikat kaynakli kapali yollari acar. */
    public void tatbikatiTemizle() {
        synchronized (simulasyon.getKilit()) {
            this.artciBekliyor = false;
            this.tsunamiBekliyor = false;
            this.bekleyenKararlar.clear();
            this.kararSayaciSn = 0.0;
            this.planlananRiskliKiyilar = List.of();
            this.aktifTatbikat = null;
            this.aktifTsunami = null;
            this.aktifOrmanYanginlari.clear();
            this.aktifBogazKazalari.clear();
            this.aktifIhaTaramalari.clear();
            this.tatbikatOlayIdleri.clear();
            this.bitisGeriSayimSn = -1.0;
            this.bosBeklemeSn = 0.0;
            this.sonTamamlananTatbikat = null;
            if (altyapiServisi != null) {
                altyapiServisi.sifirla();
            }
            if (krizKararServisi != null) {
                krizKararServisi.sifirla();
            }
            if (hasarliBinaDao != null) {
                hasarliBinaDao.tumunuTemizle();
            }
            yonlendirmeServisi.tumYollariAc();
            simulasyon.gunluk("[TATBİKAT] Deprem/tsunami tatbikatı katmanı ve bina enkaz kayıtları temizlendi, tüm yollar açıldı.");
            simulasyon.durumDegistiBildir();
        }
    }

    public AktifTsunami getAktifTsunami() {
        return aktifTsunami;
    }

    public double getBitisGeriSayimSn() {
        return bitisGeriSayimSn;
    }

    public TamamlananTatbikat getSonTamamlananTatbikat() {
        return sonTamamlananTatbikat;
    }

    public void setSonKarne(OperasyonKarnesi sonKarne) {
        this.sonKarne = sonKarne;
    }

    /** Deprem sonrasi geri sayimdaki yaklasan tsunami bilgisini DB sorgusu yapmadan dondurur. */
    public YaklasanTsunami getYaklasanTsunami() {
        if (!tsunamiBekliyor || planlananTsunamiKaynak == null) return null;
        return new YaklasanTsunami(planlananTsunamiKaynak, planlananDalgaM,
                Math.max(0.0, tsunamiKalanSn), ZINCIR_TSUNAMI_GECIKME_SN, planlananRiskliKiyilar);
    }

    public List<HasarliBina> tumHasarliBinalar() {
        return hasarliBinaDao == null ? List.of() : hasarliBinaDao.tumunuGetir();
    }

    public void binaTahliyeEt(int binaId) {
        if (hasarliBinaDao == null) return;
        hasarliBinaDao.idIleGetir(binaId).ifPresent(b -> {
            int mahsur = b.getMahsurKisi();
            hasarliBinaDao.durumGuncelle(binaId, BinaHasarDurumu.TAHLIYE_EDILDI, 0);
            simulasyon.gunluk(String.format("[KURTARMA] %s (%s) tahliye / enkaz kurtarma çalışması tamamlandı.",
                    b.getBinaAdi(), b.getBolge() != null ? b.getBolge().getAd() : "-"));
            if (toplanmaAlaniServisi != null && b.getBolge() != null && mahsur > 0) {
                toplanmaAlaniServisi.vatandasTahliyeEt(b.getBolge(), Math.max(2, mahsur));
            }
            simulasyon.durumDegistiBildir();
        });
    }

    public HasarliBina manuelBinaHasariEkle(Bolge bolge, String binaAdi, int katSayisi,
                                            BinaHasarDurumu durum, int mahsurKisi) throws GecersizVeriException {
        if (bolge == null) throw new GecersizVeriException("İlçe seçilmelidir.");
        if (binaAdi == null || binaAdi.trim().length() < 2) {
            throw new GecersizVeriException("Bina adı en az 2 karakter olmalıdır.");
        }
        if (katSayisi < 1 || katSayisi > 40) {
            throw new GecersizVeriException("Kat sayısı 1 ile 40 arasında olmalıdır.");
        }
        if (mahsurKisi < 0) throw new GecersizVeriException("Mahsur kişi sayısı negatif olamaz.");
        if (hasarliBinaDao == null) {
            throw new IllegalStateException("Hasarlı bina veritabanı bağlantısı hazır değil.");
        }

        List<HasarliBina> mevcutlar = hasarliBinaDao.bolgeyeGoreGetir(bolge.getId());
        List<YerlesimDuzeni.BinaSlot> slotlar = YerlesimDuzeni.binaSlotlari(bolge);
        YerlesimDuzeni.BinaSlot seciliSlot = slotlar.get(mevcutlar.size() % slotlar.size());
        for (YerlesimDuzeni.BinaSlot s : slotlar) {
            boolean dolu = mevcutlar.stream()
                    .anyMatch(hb -> Math.hypot(hb.getHaritaX() - s.x(), hb.getHaritaY() - s.y()) < 2.0);
            if (!dolu) {
                seciliSlot = s;
                break;
            }
        }

        HasarliBina yeni = hasarliBinaDao.ekle(new HasarliBina(
                0, null, bolge, binaAdi.trim(), katSayisi,
                seciliSlot.x(), seciliSlot.y(), durum, mahsurKisi, null));
        simulasyon.gunluk(String.format("[ENKAZ] %s (%s) — %s olarak kaydedildi (%d mahsur).",
                yeni.getBinaAdi(), bolge.getAd(), durum, mahsurKisi));
        simulasyon.durumDegistiBildir();
        return yeni;
    }

    public void binaSil(int binaId) {
        if (hasarliBinaDao == null) return;
        hasarliBinaDao.sil(binaId);
        simulasyon.durumDegistiBildir();
    }

    private int[] ilceHasarliBinalariUret(Olay depremOlayi, IlceEtkisi e) {
        int yikikSay = switch (e.hasar()) {
            case AGIR -> e.yerelSiddet() >= 6.15 ? 3 : 2;
            case YUKSEK -> e.yerelSiddet() >= 5.65 ? 1 : 0;
            default -> 0;
        };
        int agirSay = switch (e.hasar()) {
            case AGIR, YUKSEK -> 2;
            default -> 0;
        };
        int ortaSay = 2;

        List<YerlesimDuzeni.BinaSlot> slotlar = YerlesimDuzeni.binaSlotlari(e.bolge());
        int kalanMahsur = Math.max(0, e.tahminiEtkilenen());
        int slotIdx = 0;

        for (int i = 0; i < yikikSay && slotIdx < slotlar.size(); i++) {
            YerlesimDuzeni.BinaSlot s = slotlar.get(slotIdx++);
            int mahsur = (kalanMahsur > 0) ? Math.max(1, kalanMahsur / Math.max(1, yikikSay - i + agirSay)) : 0;
            kalanMahsur = Math.max(0, kalanMahsur - mahsur);
            hasarliBinaDao.ekle(new HasarliBina(0, depremOlayi.getId(), e.bolge(), s.ornekAd(),
                    Math.max(4, s.katSayisi()), s.x(), s.y(), BinaHasarDurumu.YIKIK, mahsur, null));
        }
        for (int i = 0; i < agirSay && slotIdx < slotlar.size(); i++) {
            YerlesimDuzeni.BinaSlot s = slotlar.get(slotIdx++);
            int mahsur = (kalanMahsur > 0) ? Math.max(1, kalanMahsur / Math.max(1, agirSay - i)) : 0;
            kalanMahsur = Math.max(0, kalanMahsur - mahsur);
            hasarliBinaDao.ekle(new HasarliBina(0, depremOlayi.getId(), e.bolge(), s.ornekAd(),
                    s.katSayisi(), s.x(), s.y(), BinaHasarDurumu.AGIR_HASARLI, mahsur, null));
        }
        for (int i = 0; i < ortaSay && slotIdx < slotlar.size(); i++) {
            YerlesimDuzeni.BinaSlot s = slotlar.get(slotIdx++);
            int mahsur = (kalanMahsur > 0 && i == 0) ? Math.min(2, kalanMahsur) : 0;
            kalanMahsur = Math.max(0, kalanMahsur - mahsur);
            hasarliBinaDao.ekle(new HasarliBina(0, depremOlayi.getId(), e.bolge(), s.ornekAd(),
                    s.katSayisi(), s.x(), s.y(), BinaHasarDurumu.ORTA_HASARLI, mahsur, null));
        }
        return new int[]{yikikSay, agirSay, ortaSay};
    }

    public AktifTatbikat getAktifTatbikat() {
        return aktifTatbikat;
    }

    // ------------------------------------------------------------------
    //  Sismik zayiflama & BFS baglantililik kontrolu
    // ------------------------------------------------------------------

    private double mesafeKm(Bolge a, Bolge b) {
        return Math.hypot(b.getX() - a.getX(), b.getY() - a.getY()) / PIKSEL_PER_KM;
    }

    private double yerelSiddet(double buyukluk, double mesafeKm) {
        return buyukluk - ZAYIFLAMA_KATSAYISI * Math.log10(1.0 + mesafeKm / 3.2);
    }

    private double esikYaricapiPx(double buyukluk, double esik) {
        if (buyukluk < esik) return 0;
        double km = 3.2 * (Math.pow(10.0, (buyukluk - esik) / ZAYIFLAMA_KATSAYISI) - 1.0);
        return Math.min(480.0, km * PIKSEL_PER_KM);
    }

    private HasarSeviyesi hasarSiniflandir(double siddet, boolean merkezMi, double buyukluk) {
        if (siddet >= ESIK_AGIR) return HasarSeviyesi.AGIR;
        if (siddet >= ESIK_YUKSEK) return HasarSeviyesi.YUKSEK;
        if (siddet >= ESIK_HAFIF) return HasarSeviyesi.HAFIF;
        // Kucuk depremlerde (5.0-5.3) en azindan merkez ussunde hafif hasar olussun
        if (merkezMi && buyukluk >= 5.0) return HasarSeviyesi.HAFIF;
        return HasarSeviyesi.YOK;
    }

    private String aciklamaUret(DepremPlani plan, IlceEtkisi e) {
        String temel = switch (e.hasar()) {
            case AGIR -> "Ağır yapısal hasar ve bina çökmesi ihbarı, enkaz altında kurtarma bekleniyor";
            case YUKSEK -> "Çok sayıda binada derin çatlak, kısmi göçük ve mahsur kalma ihbarları";
            case HAFIF -> "Sarsıntı sonrası yapısal hasar kontrolü ve panik kaynaklı acil çağrılar";
            case YOK -> "";
        };
        return String.format("%s (Merkez: %s Mw %.1f, %.1f km)",
                temel, plan.merkezUssu().getAd(), plan.buyukluk(), e.mesafeKm());
    }

    /**
     * Merkez ussune yakin ve hasar riski yuksek kopru/yollari secer.
     * BFS ile her kapatma oncesi grafin tamamen bagli kaldigini garanti eder
     * (hicbir ilce ulasilamaz hale gelmez).
     */
    private List<BolgeBaglantisi> hasarliYollariSec(Bolge merkezUssu, double buyukluk, List<Bolge> bolgeler) {
        if (buyukluk < 6.0) return List.of();
        int hedefSayi = buyukluk >= 7.2 ? 3 : (buyukluk >= 6.6 ? 2 : 1);

        List<BolgeBaglantisi> tumYollar = new ArrayList<>(rotaHesaplayici.getBaglantilar());
        Map<BolgeBaglantisi, Double> riskPuan = new HashMap<>();
        for (BolgeBaglantisi y : tumYollar) {
            double mx = (y.bolge1().getX() + y.bolge2().getX()) / 2.0;
            double my = (y.bolge1().getY() + y.bolge2().getY()) / 2.0;
            double km = Math.hypot(mx - merkezUssu.getX(), my - merkezUssu.getY()) / PIKSEL_PER_KM;
            double s = yerelSiddet(buyukluk, km) + (y.denizGecisiMi() ? 0.18 : 0.0);
            riskPuan.put(y, s);
        }

        tumYollar.sort((a, b) -> Double.compare(riskPuan.get(b), riskPuan.get(a)));

        List<BolgeBaglantisi> secilenler = new ArrayList<>();
        Set<BolgeBaglantisi> kapaliSet = new HashSet<>();
        for (BolgeBaglantisi aday : tumYollar) {
            if (secilenler.size() >= hedefSayi) break;
            if (riskPuan.get(aday) < 5.65) break;

            kapaliSet.add(aday);
            if (grafBagliMi(bolgeler, tumYollar, kapaliSet)) {
                secilenler.add(aday);
            } else {
                kapaliSet.remove(aday); // bu yol kapanirsa bir ilce kopuyor, atla!
            }
        }
        return secilenler;
    }

    /** BFS (Breadth-First Search) ile kapali kenarlar disinda tum ilcelerin ulasilabilir oldugunu dogrular. */
    private boolean grafBagliMi(List<Bolge> bolgeler, List<BolgeBaglantisi> yollar, Set<BolgeBaglantisi> kapali) {
        if (bolgeler.isEmpty()) return true;
        Map<Integer, List<Integer>> komsu = new HashMap<>();
        for (Bolge b : bolgeler) komsu.put(b.getId(), new ArrayList<>());
        for (BolgeBaglantisi y : yollar) {
            if (kapali.contains(y)) continue;
            komsu.get(y.bolge1().getId()).add(y.bolge2().getId());
            komsu.get(y.bolge2().getId()).add(y.bolge1().getId());
        }
        Set<Integer> ziyaret = new HashSet<>();
        Queue<Integer> q = new ArrayDeque<>();
        int baslangic = bolgeler.get(0).getId();
        ziyaret.add(baslangic);
        q.add(baslangic);
        while (!q.isEmpty()) {
            int u = q.poll();
            for (int v : komsu.get(u)) {
                if (ziyaret.add(v)) q.add(v);
            }
        }
        return ziyaret.size() == bolgeler.size();
    }
}
