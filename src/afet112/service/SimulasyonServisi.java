package afet112.service;

import afet112.dao.EkipDao;
import afet112.dao.GorevlendirmeDao;
import afet112.dao.HasarliBinaDao;
import afet112.dao.OlayDao;
import afet112.model.Bolge;
import afet112.model.BolgeBaglantisi;
import afet112.model.EkipDurumu;
import afet112.model.EkipTuru;
import afet112.model.Gorevlendirme;
import afet112.model.Hastane;
import afet112.model.IstanbulOrmani;
import afet112.model.OlayDurumu;
import afet112.model.OlayTuru;
import afet112.model.OrtamKosulu;
import afet112.model.ekip.Ekip;
import afet112.model.olay.Olay;
import afet112.util.SesUtil;
import afet112.util.ZamanUtil;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;

/**
 * Ekiplerin goreve gidip donmesini gercek zamanli simule eden servis (MULTITHREADING).
 * <p>
 * Fazlar: GIDIS -> MUDAHALE -> (Yangin Ucagi 1. sorti sonrasi: SU_IKMALI -> 2. MUDAHALE)
 * / (Ambulans ve yarali varsa: HASTANE_NAKLI) -> DONUS -> (agir gorev sonrasi BAKIMDA).
 * Duraklat / Devam Et (Pause/Resume) ve dinamik hiz/ortam carpani destekler.
 */
public class SimulasyonServisi {

    private static final long TICK_MS = 100;
    /** Sunum temposuna uygun genel saha seyahat hiz carpani. */
    public static final double SEYAHAT_HIZ_CARPANI = 3.2;

    public static double seyahatSuresiSn(double mesafeKm, Ekip ekip) {
        double sure = mesafeKm / (ekip.getHizKatsayisi() * SEYAHAT_HIZ_CARPANI);
        return Math.min(7.5, sure);
    }

    public static double seyahatSuresiSn(double mesafeKm, Ekip ekip, OrtamKosulu ortam) {
        OrtamKosulu kosul = ortam == null ? OrtamKosulu.NORMAL : ortam;
        double temel = mesafeKm / (ekip.getHizKatsayisi() * SEYAHAT_HIZ_CARPANI);
        return Math.min(8.5, temel * kosul.seyahatCarpani(ekip));
    }

    /** Bir gorevin fazlari. */
    public enum Faz {
        GIDIS("Olay yerine gidiyor"),
        MUDAHALE("Olay Yerinde Müdahale"),
        ALTYAPI_ONARIM("Altyapı / Vana / GSM Onarımı"),
        SU_IKMALI("Denizden su ikmali"),
        YOL_ACMA("Yol / enkaz açıyor"),
        HASTANE_NAKLI("Hastaneye naklediyor"),
        DONUS("Merkeze dönüyor");

        private final String etiket;

        Faz(String etiket) {
            this.etiket = etiket;
        }

        @Override
        public String toString() {
            return etiket;
        }
    }

    /** Agir gorevden donen ve kisa sureli yakit/bakim molasindaki ekip kaydi. */
    public static final class BakimKaydi {
        private final Ekip ekip;
        private final double toplamSn;
        private volatile double gecenSn;

        BakimKaydi(Ekip ekip, double toplamSn) {
            this.ekip = ekip;
            this.toplamSn = toplamSn;
        }

        public Ekip getEkip() {
            return ekip;
        }

        public double getToplamSn() {
            return toplamSn;
        }

        public double getGecenSn() {
            return gecenSn;
        }

        public int kalanSn() {
            return (int) Math.ceil(Math.max(0.0, toplamSn - gecenSn));
        }
    }

    /** Simulasyonda takip edilen tek bir ekip gorevi. */
    public static final class AktifGorev {
        private static final double SU_IKMALI_SURE_SN = 3.2;

        private final Ekip ekip;
        private final Olay olay;
        private final Gorevlendirme gorevlendirme;
        private final BolgeBaglantisi hedefYol;
        private final OrtamKosulu baslangicOrtami;
        private volatile Rota gidisRotasi;
        private volatile Rota nakilRotasi;
        private volatile Rota donusRotasi;
        private volatile Hastane nakilHastanesi;
        private volatile double gidisSn;
        private final double mudahaleSn;
        private volatile double aktifMudahaleSn;
        private volatile double nakilSn;
        private volatile double donusSn;
        private volatile Faz faz = Faz.GIDIS;
        private volatile double gecenSn;
        private volatile boolean yolBekliyor;
        private volatile Bolge beklemeBolgesi;
        private volatile boolean suIkmaliYapildi = false;
        private volatile double[] ormanMerkezi;
        private volatile double[] ikmalNoktasi;

        AktifGorev(Ekip ekip, Olay olay, Gorevlendirme gorevlendirme, Rota gidisRotasi, OrtamKosulu ortam) {
            this.ekip = ekip;
            this.olay = olay;
            this.gorevlendirme = gorevlendirme;
            this.hedefYol = null;
            this.baslangicOrtami = ortam == null ? OrtamKosulu.NORMAL : ortam;
            this.gidisRotasi = gidisRotasi;
            this.donusRotasi = gidisRotasi.ters();
            this.gidisSn = seyahatSuresiSn(gidisRotasi.mesafeKm(), ekip, this.baslangicOrtami);
            this.mudahaleSn = olay.mudahaleSuresiSn();
            this.aktifMudahaleSn = this.mudahaleSn;
            this.donusSn = gidisSn;
            ikmalKoordinatHazirla();
        }

        AktifGorev(Ekip ekip, BolgeBaglantisi hedefYol, Rota gidisRotasi, OrtamKosulu ortam) {
            this.ekip = ekip;
            this.olay = null;
            this.gorevlendirme = null;
            this.hedefYol = hedefYol;
            this.baslangicOrtami = ortam == null ? OrtamKosulu.NORMAL : ortam;
            this.gidisRotasi = gidisRotasi;
            this.donusRotasi = gidisRotasi.ters();
            this.gidisSn = seyahatSuresiSn(gidisRotasi.mesafeKm(), ekip, this.baslangicOrtami);
            this.mudahaleSn = 3.0;
            this.aktifMudahaleSn = this.mudahaleSn;
            this.donusSn = gidisSn;
        }

        private void ikmalKoordinatHazirla() {
            if (ekip.getTur() == EkipTuru.YANGIN_UCAGI && olay != null
                    && olay.getTur() == OlayTuru.ORMAN_YANGINI && olay.getBolge() != null) {
                IstanbulOrmani orman = IstanbulOrmani.enYakinOrman(olay.getBolge());
                setOrmanVeIkmalNoktasi(
                        new double[]{orman.getHaritaX(), orman.getHaritaY()},
                        orman.getHaritaY() < 260.0
                                ? new double[]{orman.getHaritaX(), 24.0}
                                : new double[]{Math.min(840.0, orman.getHaritaX() - 55.0), 512.0});
            }
        }

        public void setOrmanVeIkmalNoktasi(double[] orman, double[] ikmal) {
            this.ormanMerkezi = orman;
            this.ikmalNoktasi = ikmal;
        }

        public boolean isSuIkmaliYapildi() {
            return suIkmaliYapildi;
        }

        public double[] getOrmanMerkezi() {
            return ormanMerkezi;
        }

        public double[] getIkmalNoktasi() {
            return ikmalNoktasi;
        }

        public boolean yolAcmaGoreviMi() {
            return hedefYol != null;
        }

        public BolgeBaglantisi getHedefYol() {
            return hedefYol;
        }

        void nakilAyarla(Hastane hastane, Rota nakilRotasi, Rota donusRotasi, OrtamKosulu ortam) {
            this.nakilHastanesi = hastane;
            this.nakilRotasi = nakilRotasi;
            this.nakilSn = seyahatSuresiSn(nakilRotasi.mesafeKm(), ekip, ortam);
            this.donusRotasi = donusRotasi;
            this.donusSn = seyahatSuresiSn(donusRotasi.mesafeKm(), ekip, ortam);
        }

        void donusAyarla(Rota yeniDonus, OrtamKosulu ortam) {
            this.donusRotasi = yeniDonus;
            this.donusSn = seyahatSuresiSn(yeniDonus.mesafeKm(), ekip, ortam);
            this.yolBekliyor = false;
            this.beklemeBolgesi = null;
        }

        void aktifRotaGuncelle(Rota yeniRota, double yeniGecenSn, OrtamKosulu ortam) {
            switch (faz) {
                case GIDIS -> {
                    this.gidisRotasi = yeniRota;
                    this.gidisSn = seyahatSuresiSn(yeniRota.mesafeKm(), ekip, ortam);
                }
                case HASTANE_NAKLI -> {
                    this.nakilRotasi = yeniRota;
                    this.nakilSn = seyahatSuresiSn(yeniRota.mesafeKm(), ekip, ortam);
                }
                case DONUS -> {
                    this.donusRotasi = yeniRota;
                    this.donusSn = seyahatSuresiSn(yeniRota.mesafeKm(), ekip, ortam);
                }
                default -> {
                    return;
                }
            }
            this.yolBekliyor = false;
            this.beklemeBolgesi = null;
            this.gecenSn = Math.max(0, yeniGecenSn);
        }

        void yolBeklemeyeAl(Bolge bolge) {
            this.yolBekliyor = true;
            this.beklemeBolgesi = bolge;
            this.gecenSn = 0;
        }

        public boolean isYolBekliyor() {
            return yolBekliyor;
        }

        public Bolge getBeklemeBolgesi() {
            return beklemeBolgesi;
        }

        public double fazSuresi() {
            return switch (faz) {
                case GIDIS -> gidisSn;
                case MUDAHALE, YOL_ACMA, ALTYAPI_ONARIM -> aktifMudahaleSn;
                case SU_IKMALI -> SU_IKMALI_SURE_SN;
                case HASTANE_NAKLI -> nakilSn;
                case DONUS -> donusSn;
            };
        }

        public double ilerleme() {
            double sure = fazSuresi();
            return sure <= 0 ? 1.0 : Math.min(1.0, gecenSn / sure);
        }

        public int kalanSn() {
            return (int) Math.ceil(Math.max(0, fazSuresi() - gecenSn));
        }

        /** Haritadaki anlik konum (harita koordinatlarinda x, y). */
        public double[] konum() {
            if (yolBekliyor && beklemeBolgesi != null) {
                return new double[]{beklemeBolgesi.getX(), beklemeBolgesi.getY()};
            }
            return switch (faz) {
                case GIDIS -> yolUzerindeKonum(gidisRotasi.yol(), ilerleme());
                case MUDAHALE, ALTYAPI_ONARIM -> new double[]{olay.getBolge().getX(), olay.getBolge().getY()};
                case SU_IKMALI -> suIkmaliKonumu(ilerleme());
                case YOL_ACMA -> new double[]{
                        (hedefYol.bolge1().getX() + hedefYol.bolge2().getX()) / 2.0,
                        (hedefYol.bolge1().getY() + hedefYol.bolge2().getY()) / 2.0
                };
                case HASTANE_NAKLI -> yolUzerindeKonum(nakilRotasi.yol(), ilerleme());
                case DONUS -> yolUzerindeKonum(donusRotasi.yol(), ilerleme());
            };
        }

        private double[] suIkmaliKonumu(double p) {
            double[] bas = ormanMerkezi != null
                    ? ormanMerkezi
                    : (olay != null && olay.getBolge() != null
                    ? new double[]{olay.getBolge().getX(), olay.getBolge().getY()}
                    : new double[]{470.0, 60.0});
            double[] deniz = ikmalNoktasi != null ? ikmalNoktasi : new double[]{bas[0], 24.0};
            if (p <= 0.42) {
                double t = p / 0.42;
                return new double[]{bas[0] + (deniz[0] - bas[0]) * t, bas[1] + (deniz[1] - bas[1]) * t};
            }
            if (p <= 0.62) {
                return new double[]{deniz[0], deniz[1]};
            }
            double t = (p - 0.62) / 0.38;
            return new double[]{deniz[0] + (bas[0] - deniz[0]) * t, deniz[1] + (bas[1] - deniz[1]) * t};
        }

        private record SegmentKonum(int index, double t) {
        }

        private static SegmentKonum mevcutSegment(List<Bolge> yol, double oran) {
            if (yol.size() < 2) {
                return new SegmentKonum(0, 0);
            }
            double toplam = 0;
            double[] parcalar = new double[yol.size() - 1];
            for (int i = 0; i < parcalar.length; i++) {
                parcalar[i] = Math.hypot(yol.get(i + 1).getX() - yol.get(i).getX(),
                                         yol.get(i + 1).getY() - yol.get(i).getY());
                toplam += parcalar[i];
            }
            double hedef = Math.max(0, Math.min(1, oran)) * toplam;
            for (int i = 0; i < parcalar.length; i++) {
                if (hedef <= parcalar[i] || i == parcalar.length - 1) {
                    double t = parcalar[i] == 0 ? 1 : Math.min(1, hedef / parcalar[i]);
                    return new SegmentKonum(i, t);
                }
                hedef -= parcalar[i];
            }
            return new SegmentKonum(parcalar.length - 1, 1.0);
        }

        private static double ilkParcaOrani(List<Bolge> yol, double ilkSegT) {
            if (yol.size() < 2) return 0;
            double toplam = 0;
            double ilkPx = 0;
            for (int i = 0; i < yol.size() - 1; i++) {
                double p = Math.hypot(yol.get(i + 1).getX() - yol.get(i).getX(),
                                      yol.get(i + 1).getY() - yol.get(i).getY());
                if (i == 0) ilkPx = p;
                toplam += p;
            }
            return toplam <= 0 ? 0 : (ilkSegT * ilkPx) / toplam;
        }

        private static double[] yolUzerindeKonum(List<Bolge> yol, double oran) {
            if (yol.size() == 1) {
                return new double[]{yol.get(0).getX(), yol.get(0).getY()};
            }
            double toplam = 0;
            double[] parcalar = new double[yol.size() - 1];
            for (int i = 0; i < parcalar.length; i++) {
                parcalar[i] = Math.hypot(yol.get(i + 1).getX() - yol.get(i).getX(),
                                         yol.get(i + 1).getY() - yol.get(i).getY());
                toplam += parcalar[i];
            }
            double hedef = oran * toplam;
            for (int i = 0; i < parcalar.length; i++) {
                if (hedef <= parcalar[i] || i == parcalar.length - 1) {
                    double t = parcalar[i] == 0 ? 1 : Math.min(1, hedef / parcalar[i]);
                    Bolge a = yol.get(i);
                    Bolge b = yol.get(i + 1);
                    return new double[]{a.getX() + (b.getX() - a.getX()) * t, a.getY() + (b.getY() - a.getY()) * t};
                }
                hedef -= parcalar[i];
            }
            Bolge son = yol.get(yol.size() - 1);
            return new double[]{son.getX(), son.getY()};
        }

        public Ekip getEkip() {
            return ekip;
        }

        public Olay getOlay() {
            return olay;
        }

        public Faz getFaz() {
            return faz;
        }

        public Hastane getNakilHastanesi() {
            return nakilHastanesi;
        }

        public Rota getGidisRotasi() {
            return gidisRotasi;
        }

        public Rota getAktifRota() {
            return switch (faz) {
                case HASTANE_NAKLI -> nakilRotasi;
                case DONUS -> donusRotasi;
                default -> gidisRotasi;
            };
        }
    }

    // ------------------------------------------------------------------

    private final EkipDao ekipDao;
    private final OlayDao olayDao;
    private final GorevlendirmeDao gorevDao;
    private final RotaHesaplayici rotaHesaplayici;
    private HasarliBinaDao hasarliBinaDao;
    private ToplanmaAlaniServisi toplanmaAlaniServisi;
    private AltyapiServisi altyapiServisi;

    private final Object kilit = new Object();
    private final List<AktifGorev> aktifGorevler = new CopyOnWriteArrayList<>();
    private final List<BakimKaydi> bakimdakiEkipler = new CopyOnWriteArrayList<>();
    private final Map<Integer, Integer> ekipGorevSayaci = new ConcurrentHashMap<>();
    private final List<SimulasyonDinleyici> dinleyiciler = new CopyOnWriteArrayList<>();
    private final List<String> gunlukGecmisi = new CopyOnWriteArrayList<>();

    private ScheduledExecutorService zamanlayici;
    private volatile double hizCarpani = 1.0;
    private volatile boolean duraklatildi = false;
    private Runnable ekipSerbestKaldiginda = () -> { };
    private Consumer<BolgeBaglantisi> yolAcildiginda;
    private DoubleConsumer tickKancasi;
    private HastaneServisi hastaneServisi;

    public SimulasyonServisi(EkipDao ekipDao, OlayDao olayDao, GorevlendirmeDao gorevDao,
                             RotaHesaplayici rotaHesaplayici) {
        this.ekipDao = ekipDao;
        this.olayDao = olayDao;
        this.gorevDao = gorevDao;
        this.rotaHesaplayici = rotaHesaplayici;
    }

    public void setHastaneServisi(HastaneServisi hastaneServisi) {
        this.hastaneServisi = hastaneServisi;
    }

    public void setHasarliBinaDao(HasarliBinaDao hasarliBinaDao) {
        this.hasarliBinaDao = hasarliBinaDao;
    }

    public void setToplanmaAlaniServisi(ToplanmaAlaniServisi toplanmaAlaniServisi) {
        this.toplanmaAlaniServisi = toplanmaAlaniServisi;
    }

    public void setAltyapiServisi(AltyapiServisi altyapiServisi) {
        this.altyapiServisi = altyapiServisi;
    }

    private OrtamKosulu mevcutOrtam() {
        return rotaHesaplayici != null ? rotaHesaplayici.getOrtamKosulu() : OrtamKosulu.NORMAL;
    }

    // ------------------------------------------------------------------
    //  Yasam dongusu & Duraklatma
    // ------------------------------------------------------------------

    public synchronized void baslat() {
        if (zamanlayici != null) return;
        zamanlayici = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "Simulasyon-Thread");
            t.setDaemon(true);
            return t;
        });
        zamanlayici.scheduleAtFixedRate(this::tick, TICK_MS, TICK_MS, TimeUnit.MILLISECONDS);
        gunluk("[SİSTEM] Simülasyon motoru başlatıldı.");
    }

    public synchronized void durdur() {
        if (zamanlayici != null) {
            zamanlayici.shutdownNow();
            zamanlayici = null;
        }
    }

    public boolean isDuraklatildi() {
        return duraklatildi;
    }

    public void setDuraklatildi(boolean duraklatildi) {
        this.duraklatildi = duraklatildi;
        gunluk(duraklatildi ? "[SİSTEM] Simülasyon duraklatıldı." : "[SİSTEM] Simülasyon devam ediyor.");
        durumDegistiBildir();
    }

    public void baslangicKurtarmasi() {
        synchronized (kilit) {
            int gorev = gorevDao != null ? gorevDao.acikGorevleriSil() : 0;
            int ekip = ekipDao != null ? ekipDao.gorevdekileriSifirla() : 0;
            int olay = olayDao != null ? olayDao.yarimKalanlariBeklemeyeAl() : 0;
            if (gorev + ekip + olay > 0) {
                gunluk(String.format("[SİSTEM] Yarım kalan %d görev temizlendi, %d ekip merkeze alındı, %d olay kuyruğa döndü.",
                        gorev, ekip, olay));
            }
        }
    }

    // ------------------------------------------------------------------
    //  Gorev yonetimi
    // ------------------------------------------------------------------

    void gorevBaslat(Ekip ekip, Olay olay, Gorevlendirme gorev, Rota gidisRotasi) {
        aktifGorevler.add(new AktifGorev(ekip, olay, gorev, gidisRotasi, mevcutOrtam()));
    }

    void yolAcmaGoreviBaslat(Ekip ekip, BolgeBaglantisi yol, Rota gidisRotasi) {
        aktifGorevler.add(new AktifGorev(ekip, yol, gidisRotasi, mevcutOrtam()));
    }

    public boolean yolaEkipAtandiMi(BolgeBaglantisi baglanti) {
        return aktifGorevler.stream()
                .anyMatch(g -> g.yolAcmaGoreviMi() && g.hedefYol.equals(baglanti) && g.faz != Faz.DONUS);
    }

    private void tick() {
        if (duraklatildi) return;
        try {
            double dt = (TICK_MS / 1000.0) * hizCarpani;
            adimIlerlet(dt);
        } catch (Exception e) {
            gunluk("[HATA] Simülasyon: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /** Tek bir zaman adimi ilerletir (arka plan thread'i veya testler tarafindan cagrilir). */
    public void adimIlerlet(double dt) {
        boolean degisti = false;
        for (AktifGorev g : aktifGorevler) {
            if (g.yolBekliyor) continue;
            g.gecenSn += dt;
            if (g.gecenSn >= g.fazSuresi()) {
                synchronized (kilit) {
                    fazGecisi(g);
                }
                degisti = true;
            }
        }
        for (BakimKaydi bk : bakimdakiEkipler) {
            bk.gecenSn += dt;
            if (bk.gecenSn >= bk.toplamSn) {
                synchronized (kilit) {
                    if (bakimdakiEkipler.remove(bk)) {
                        if (bk.ekip.getDurum() == EkipDurumu.BAKIMDA) {
                            bk.ekip.bakimdanCikar();
                            if (ekipDao != null) {
                                ekipDao.durumGuncelle(bk.ekip);
                            }
                        }
                        gunluk(String.format("[MÜSAİT] %s bakım ve yakıt ikmalini tamamladı, göreve hazır.",
                                bk.ekip.getKod()));
                        ekipSerbestKaldiginda.run();
                        degisti = true;
                    }
                }
            }
        }
        if (tickKancasi != null) {
            tickKancasi.accept(dt);
        }
        if (degisti) {
            durumDegistiBildir();
        }
    }

    private void fazGecisi(AktifGorev g) {
        Ekip ekip = g.ekip;
        Olay olay = g.olay;
        switch (g.faz) {
            case GIDIS -> {
                ekip.olayYerineVar();
                if (g.yolAcmaGoreviMi()) {
                    ekip.setKonumBolge(g.gidisRotasi.hedef());
                    if (ekipDao != null) ekipDao.durumGuncelle(ekip);
                    gunluk(String.format("[YOL AÇMA] %s, %s noktasına ulaştı. Enkaz temizliği başladı (~%d sn).",
                            ekip.getKod(), g.hedefYol.gorunenAd(), (int) g.mudahaleSn));
                    g.faz = Faz.YOL_ACMA;
                    break;
                }
                ekip.setKonumBolge(olay.getBolge());
                if (ekipDao != null) ekipDao.durumGuncelle(ekip);
                if (gorevDao != null && g.gorevlendirme != null && g.gorevlendirme.getId() > 0) {
                    gorevDao.varisKaydet(g.gorevlendirme.getId());
                }
                if (olayDao != null && olayDao.durumGecisi(olay.getId(), OlayDurumu.YONLENDIRILDI, OlayDurumu.MUDAHALE_EDILIYOR)) {
                    olay.setDurum(OlayDurumu.MUDAHALE_EDILIYOR);
                } else if (olay.getDurum() == OlayDurumu.YONLENDIRILDI) {
                    olay.setDurum(OlayDurumu.MUDAHALE_EDILIYOR);
                }
                if (ekip.getTur() == EkipTuru.YANGIN_UCAGI && olay.getTur() == OlayTuru.ORMAN_YANGINI) {
                    g.aktifMudahaleSn = Math.max(2.5, g.mudahaleSn * 0.50);
                }
                if (ekip.getTur() == EkipTuru.ENERJI_ALTYAPI) {
                    g.aktifMudahaleSn = Math.max(3.5, g.mudahaleSn);
                    gunluk(String.format("[ALTYAPI] %s, %s bölgesinde trafo, gaz vanası ve GSM onarımına başladı (~%d sn).",
                            ekip.getKod(), olay.getBolge(), (int) Math.ceil(g.aktifMudahaleSn)));
                    g.faz = Faz.ALTYAPI_ONARIM;
                    break;
                }
                gunluk(String.format("[VARIŞ] %s olay yerine ulaştı → #%d %s (%s). Müdahale ~%d sn.",
                        ekip.getKod(), olay.getId(), olay.getTur(), olay.getBolge(), (int) Math.ceil(g.aktifMudahaleSn)));
                g.faz = Faz.MUDAHALE;
            }
            case YOL_ACMA -> {
                ekip.gorevBitir();
                if (ekipDao != null) ekipDao.durumGuncelle(ekip);
                if (yolAcildiginda != null && rotaHesaplayici.yolKapaliMi(g.hedefYol)) {
                    yolAcildiginda.accept(g.hedefYol);
                }
                gunluk(String.format("[BİTTİ] %s, %s enkaz temizliğini tamamladı. Merkeze dönüyor.",
                        ekip.getKod(), g.hedefYol.gorunenAd()));
                donuseGec(g, ekip.getKonumBolge());
            }
            case MUDAHALE -> {
                // Yangin Ucagi ilk sortiden sonra Marmara veya Karadeniz'e su ikmaline cikar
                if (ekip.getTur() == EkipTuru.YANGIN_UCAGI && !g.suIkmaliYapildi
                        && olay != null && olay.getTur() == OlayTuru.ORMAN_YANGINI) {
                    if (g.ikmalNoktasi == null) {
                        g.ikmalKoordinatHazirla();
                    }
                    g.faz = Faz.SU_IKMALI;
                    String deniz = (g.ikmalNoktasi != null && g.ikmalNoktasi[1] < 100.0)
                            ? "Karadeniz" : "Marmara Denizi";
                    gunluk(String.format("[SU İKMALİ] %s tankı boşaldı — %s üzerinden 6.000 L amfibik su ikmali yapıyor!",
                            ekip.getKod(), deniz));
                    break;
                }

                if (gorevDao != null && g.gorevlendirme != null && g.gorevlendirme.getId() > 0) {
                    gorevDao.tamamlanmaKaydet(g.gorevlendirme.getId());
                }
                if (ekip.getTur() == EkipTuru.LOJISTIK_TIR && toplanmaAlaniServisi != null && olay != null) {
                    toplanmaAlaniServisi.lojistikCadirKur(olay.getBolge(), ekip.getKod());
                }
                olayKapanisKontrol(olay);
                String ozelMesaj = ekip.mudahaleBitisMesaji(olay);
                if (ozelMesaj != null) {
                    gunluk(ozelMesaj);
                }

                // Polimorfizm: Ambulans/Helikopter ve yarali varsa en yakin bos yatakli hastaneye nakil!
                if (ekip.hastaNakliYaparMi() && olay.getEtkilenenKisi() > 0 && hastaneServisi != null) {
                    Optional<HastaneServisi.HastaneRotasi> enYakin =
                            hastaneServisi.enYakinMusaitHastane(olay.getBolge(), ekip.havaAraciMi());
                    if (enYakin.isPresent()) {
                        Hastane hastane = enYakin.get().hastane();
                        Rota nakilRotasi = enYakin.get().rota();
                        Rota baslangicDonus = ekip.havaAraciMi()
                                ? rotaHesaplayici.havaRotasi(hastane.getBolge(), ekip.getMerkezBolge())
                                : new Rota(List.of(hastane.getBolge()), 0);
                        g.nakilAyarla(hastane, nakilRotasi, baslangicDonus, mevcutOrtam());

                        ekip.hastaneyeNaklet();
                        if (ekipDao != null) ekipDao.durumGuncelle(ekip);
                        String koridor = ekip.havaAraciMi() ? " (Hava Koridoru)" : "";
                        gunluk(String.format("[NAKİL] %s yaralıyı %s aciline naklediyor%s | Rota: %s",
                                ekip.getKod(), hastane.getAd(), koridor, nakilRotasi));
                        g.faz = Faz.HASTANE_NAKLI;
                        break;
                    } else {
                        gunluk("[UYARI] " + ekip.getKod() + " için boş yataklı/ulaşılabilir hastane bulunamadı; merkeze dönüyor.");
                    }
                }

                ekip.gorevBitir();
                if (ekipDao != null) ekipDao.durumGuncelle(ekip);
                gunluk(String.format("[BİTTİ] %s, #%d numaralı olaydaki görevini tamamladı. Merkeze dönüyor.",
                        ekip.getKod(), olay.getId()));
                donuseGec(g, olay.getBolge());
            }
            case ALTYAPI_ONARIM -> {
                if (altyapiServisi != null && olay.getBolge() != null) {
                    altyapiServisi.altyapiOnar(olay.getBolge().getId());
                }
                if (gorevDao != null && g.gorevlendirme != null && g.gorevlendirme.getId() > 0) {
                    gorevDao.tamamlanmaKaydet(g.gorevlendirme.getId());
                }
                olayKapanisKontrol(olay);
                String ozelMesaj = ekip.mudahaleBitisMesaji(olay);
                if (ozelMesaj != null) {
                    gunluk(ozelMesaj);
                }
                SesUtil.telsizAnonsuOku(olay.getBolge() + " elektrik ve GSM altyapısı normale döndü.");
                ekip.gorevBitir();
                if (ekipDao != null) ekipDao.durumGuncelle(ekip);
                donuseGec(g, olay.getBolge());
            }
            case SU_IKMALI -> {
                g.suIkmaliYapildi = true;
                g.aktifMudahaleSn = Math.max(2.5, g.mudahaleSn * 0.50);
                g.faz = Faz.MUDAHALE;
                gunluk(String.format("[HAVA SÖNDÜRME] %s 6.000 L su ikmalini tamamladı, 2. sortiyle yangına müdahale ediyor!",
                        ekip.getKod()));
            }
            case HASTANE_NAKLI -> {
                Hastane h = g.nakilHastanesi;
                int kap = Math.max(1, ekip.getHastaKapasitesi());
                int hasta = Math.min(kap, Math.max(1, olay.getEtkilenenKisi()));
                Hastane guncelH = hastaneServisi.hastaKabulEt(h.getId(), hasta);
                if (gorevDao != null && g.gorevlendirme != null && g.gorevlendirme.getId() > 0) {
                    gorevDao.hastaneKaydet(g.gorevlendirme.getId(), h.getId());
                }
                ekip.setKonumBolge(h.getBolge());
                ekip.gorevBitir();
                if (ekipDao != null) ekipDao.durumGuncelle(ekip);

                String doluluk = (guncelH == null) ? ""
                        : String.format(" (Doluluk: %d/%d)", guncelH.getDoluYatak(), guncelH.getToplamYatak());
                gunluk(String.format("[HASTANE] %s, %d yaralıyı %s aciline teslim etti%s. Merkeze dönüyor.",
                        ekip.getKod(), hasta, h.getAd(), doluluk));
                donuseGec(g, h.getBolge());
            }
            case DONUS -> {
                ekip.merkezeDon();
                aktifGorevler.remove(g);
                int gorevSay = ekipGorevSayaci.merge(ekip.getId(), 1, Integer::sum);
                boolean agirAfet = olay != null && (olay.getTur() == OlayTuru.DEPREM
                        || olay.getTur() == OlayTuru.TSUNAMI
                        || olay.getTur() == OlayTuru.ORMAN_YANGINI
                        || olay.getTur() == OlayTuru.KBRN_DENIZ_KAZASI);
                if (agirAfet || gorevSay >= 2) {
                    ekipGorevSayaci.put(ekip.getId(), 0);
                    ekip.bakimaAl();
                    if (ekipDao != null) ekipDao.durumGuncelle(ekip);
                    bakimdakiEkipler.add(new BakimKaydi(ekip, 4.5));
                    gunluk(String.format("[BAKIM] %s ağır görev sonrası yakıt/bakım kontrolüne alındı (~5 sn).",
                            ekip.getKod()));
                } else {
                    if (ekipDao != null) ekipDao.durumGuncelle(ekip);
                    gunluk(String.format("[MÜSAİT] %s merkeze (%s) döndü, yeni görevlere hazır.",
                            ekip.getKod(), ekip.getMerkezBolge()));
                    ekipSerbestKaldiginda.run();
                }
            }
        }
        g.gecenSn = 0;
    }

    private void olayKapanisKontrol(Olay olay) {
        int aktifGorev = gorevDao != null ? gorevDao.aktifGorevSayisi(olay.getId()) : 0;
        if (aktifGorev == 0) {
            if (olayDao != null) {
                olayDao.durumDegistir(olay.getId(), OlayDurumu.TAMAMLANDI);
            }
            olay.setDurum(OlayDurumu.TAMAMLANDI);
            olay.setKapanisZamani(LocalDateTime.now());
            gunluk(String.format("[KAPANDI] Olay #%d (%s - %s) saha müdahalesi tamamlandı.",
                    olay.getId(), olay.getTur(), olay.getBolge()));
            int tahliyeKisi = 0;
            if (hasarliBinaDao != null) {
                int kurtarilan = hasarliBinaDao.olayBinalariniTahliyeEt(olay.getId());
                if (kurtarilan > 0) {
                    tahliyeKisi = Math.max(olay.getEtkilenenKisi(), kurtarilan * 3);
                    gunluk(String.format("[KURTARMA] Olay #%d (%s): %d hasarlı/yıkık binada enkaz arama ve tahliye tamamlandı!",
                            olay.getId(), olay.getBolge(), kurtarilan));
                }
            }
            if (tahliyeKisi == 0 && (olay.getTur() == OlayTuru.DEPREM
                    || olay.getTur() == OlayTuru.TSUNAMI
                    || olay.getTur() == OlayTuru.ORMAN_YANGINI) && olay.getEtkilenenKisi() > 0) {
                tahliyeKisi = olay.getEtkilenenKisi();
            }
            if (toplanmaAlaniServisi != null && tahliyeKisi > 0) {
                toplanmaAlaniServisi.vatandasTahliyeEt(olay.getBolge(), tahliyeKisi);
            }
        }
    }

    private void donuseGec(AktifGorev g, Bolge baslangic) {
        OrtamKosulu ortam = mevcutOrtam();
        if (g.ekip.karayolundanBagimsizMi()) {
            g.donusAyarla(rotaHesaplayici.havaRotasi(baslangic, g.ekip.getMerkezBolge()), ortam);
            g.faz = Faz.DONUS;
            return;
        }
        RotaHesaplayici.DijkstraSonucu ds = rotaHesaplayici.dijkstra(baslangic);
        if (ds.ulasilabilirMi(g.ekip.getMerkezBolge())) {
            g.donusAyarla(ds.rota(g.ekip.getMerkezBolge()), ortam);
        } else {
            g.yolBeklemeyeAl(baslangic);
            gunluk(String.format("[BEKLEME] %s kapalı yollar nedeniyle merkeze (%s) dönemiyor; yol açılınca %s noktasından devam edecek.",
                    g.ekip.getKod(), g.ekip.getMerkezBolge(), baslangic));
        }
        g.faz = Faz.DONUS;
    }

    /**
     * Bir yol kapatildiginda veya acildiginda sahadaki tum hareketli kara araclarini canli kontrol eder.
     */
    public void aktifRotalariGuncelle() {
        aktifRotalariGuncelle(false);
    }

    /**
     * Yol kapatma/acma veya canli trafik/firtina degisiminde sahadaki kara araclarinin rotasini gunceller.
     */
    public void aktifRotalariGuncelle(boolean zorlaYenidenHesapla) {
        synchronized (kilit) {
            OrtamKosulu ortam = mevcutOrtam();
            for (AktifGorev g : aktifGorevler) {
                if (g.ekip.karayolundanBagimsizMi()) continue; // Helikopter, Ucak ve Sahil Guvenlik etkilenmez
                if (g.faz == Faz.MUDAHALE || g.faz == Faz.YOL_ACMA || g.faz == Faz.SU_IKMALI) continue;

                if (g.yolBekliyor && g.beklemeBolgesi != null) {
                    hedefRotaBul(g, g.beklemeBolgesi).ifPresent(sonuc -> {
                        if (sonuc.hastane() != null) {
                            g.nakilHastanesi = sonuc.hastane();
                        }
                        g.aktifRotaGuncelle(sonuc.rota(), 0, ortam);
                        gunluk(String.format("[ROTA DEĞİŞTİ] %s yol açıldığı için harekete geçti → %s",
                                g.ekip.getKod(), sonuc.rota()));
                    });
                    continue;
                }

                Rota mevcutRota = g.getAktifRota();
                if (mevcutRota == null || mevcutRota.yol().size() < 2) continue;
                List<Bolge> yol = mevcutRota.yol();
                AktifGorev.SegmentKonum seg = AktifGorev.mevcutSegment(yol, g.ilerleme());

                int kapaliIdx = -1;
                for (int i = seg.index(); i < yol.size() - 1; i++) {
                    if (rotaHesaplayici.yolKapaliMi(yol.get(i), yol.get(i + 1))) {
                        kapaliIdx = i;
                        break;
                    }
                }
                if (kapaliIdx == -1 && !zorlaYenidenHesapla) continue;

                if (kapaliIdx == -1) {
                    // Ortam/trafik degisimi nedeniyle kalan yol icin daha hizli alternatif varsa sap
                    Bolge sonraki = yol.get(seg.index() + 1);
                    Bolge geriDugum = yol.get(seg.index());
                    Rota kalanMevcut = new Rota(yol.subList(seg.index(), yol.size()), 0);
                    double mevcutMaliyet = rotaHesaplayici.rotaMaliyeti(kalanMevcut);
                    Optional<HedefRotaSonucu> devamOpt = hedefRotaBul(g, sonraki);
                    if (devamOpt.isPresent()) {
                        Rota devam = devamOpt.get().rota();
                        double ilkKenarKm = rotaHesaplayici.kenarMesafesiKm(geriDugum, sonraki);
                        List<Bolge> birlesik = new ArrayList<>();
                        birlesik.add(geriDugum);
                        birlesik.addAll(devam.yol());
                        double toplamKm = ilkKenarKm + (devam.yol().size() <= 1 ? 0.0 : devam.mesafeKm());
                        Rota adayRota = new Rota(List.copyOf(birlesik), Math.max(RotaHesaplayici.BOLGE_ICI_MESAFE_KM, toplamKm));
                        double adayMaliyet = rotaHesaplayici.rotaMaliyeti(adayRota);
                        if (!adayRota.yol().equals(kalanMevcut.yol()) && adayMaliyet < mevcutMaliyet * 0.98) {
                            double yeniGecenSn = AktifGorev.ilkParcaOrani(adayRota.yol(), seg.t())
                                    * seyahatSuresiSn(adayRota.mesafeKm(), g.ekip, ortam);
                            g.aktifRotaGuncelle(adayRota, yeniGecenSn, ortam);
                            gunluk(String.format("[ROTA DEĞİŞTİ] %s trafik/hava koşulları nedeniyle daha hızlı rotaya geçti → %s",
                                    g.ekip.getKod(), adayRota));
                        }
                    }
                    continue;
                }

                Bolge geriDugum = yol.get(seg.index());
                if (kapaliIdx == seg.index()) {
                    // Tam uzerinde bulunulan kenar kapandi: geri donup alternatif rotaya sap
                    Optional<HedefRotaSonucu> alt = hedefRotaBul(g, geriDugum);
                    if (alt.isPresent()) {
                        if (alt.get().hastane() != null) {
                            g.nakilHastanesi = alt.get().hastane();
                        }
                        g.aktifRotaGuncelle(alt.get().rota(), 0, ortam);
                        gunluk(String.format("[ROTA DEĞİŞTİ] %s üzerindeki yol kapandı, alternatif rotaya geçti → %s",
                                g.ekip.getKod(), alt.get().rota()));
                    } else {
                        g.yolBeklemeyeAl(geriDugum);
                        gunluk(String.format("[BEKLEME] %s kapalı yollar nedeniyle geçemedi; %s noktasında yol açılmasını bekliyor.",
                                g.ekip.getKod(), geriDugum));
                    }
                    continue;
                }

                // Ilerideki bir kenar kapandi: mevcut kenar hala acik, sonraki dugumden devam edebilir
                Bolge sonraki = yol.get(seg.index() + 1);
                Optional<HedefRotaSonucu> devamOpt = hedefRotaBul(g, sonraki);
                if (devamOpt.isPresent()) {
                    Rota devam = devamOpt.get().rota();
                    if (devamOpt.get().hastane() != null) {
                        g.nakilHastanesi = devamOpt.get().hastane();
                    }
                    if (devam.yol().size() >= 2 && devam.yol().get(1).equals(geriDugum)) {
                        // En kisa alternatif zaten geldigimiz dugumden geri donuyor
                        Optional<HedefRotaSonucu> geriAlt = hedefRotaBul(g, geriDugum);
                        if (geriAlt.isPresent()) {
                            g.aktifRotaGuncelle(geriAlt.get().rota(), 0, ortam);
                            gunluk(String.format("[ROTA DEĞİŞTİ] %s ilerideki yol kapanınca geri saptı → %s",
                                    g.ekip.getKod(), geriAlt.get().rota()));
                            continue;
                        }
                    }
                    List<Bolge> birlesik = new ArrayList<>();
                    birlesik.add(geriDugum);
                    birlesik.addAll(devam.yol());
                    double ilkKenarKm = rotaHesaplayici.kenarMesafesiKm(geriDugum, sonraki);
                    double toplamKm = ilkKenarKm + (devam.yol().size() <= 1 ? 0.0 : devam.mesafeKm());
                    Rota yeniRota = new Rota(List.copyOf(birlesik), Math.max(RotaHesaplayici.BOLGE_ICI_MESAFE_KM, toplamKm));
                    double yeniGecenSn = AktifGorev.ilkParcaOrani(yeniRota.yol(), seg.t())
                            * seyahatSuresiSn(yeniRota.mesafeKm(), g.ekip, ortam);
                    g.aktifRotaGuncelle(yeniRota, yeniGecenSn, ortam);
                    gunluk(String.format("[ROTA DEĞİŞTİ] %s kapalı yol nedeniyle alternatif rotaya saptı → %s",
                            g.ekip.getKod(), yeniRota));
                } else {
                    Optional<HedefRotaSonucu> geriAlt = hedefRotaBul(g, geriDugum);
                    if (geriAlt.isPresent()) {
                        if (geriAlt.get().hastane() != null) {
                            g.nakilHastanesi = geriAlt.get().hastane();
                        }
                        g.aktifRotaGuncelle(geriAlt.get().rota(), 0, ortam);
                        gunluk(String.format("[ROTA DEĞİŞTİ] %s alternatif rotaya geçti → %s",
                                g.ekip.getKod(), geriAlt.get().rota()));
                    } else {
                        g.yolBeklemeyeAl(geriDugum);
                        gunluk(String.format("[BEKLEME] %s kapalı yollar nedeniyle ilerleyemiyor; %s noktasında bekliyor.",
                                g.ekip.getKod(), geriDugum));
                    }
                }
            }
        }
    }

    private record HedefRotaSonucu(Rota rota, Hastane hastane) {
    }

    private Optional<HedefRotaSonucu> hedefRotaBul(AktifGorev g, Bolge baslangic) {
        return switch (g.faz) {
            case GIDIS -> {
                if (g.yolAcmaGoreviMi()) {
                    RotaHesaplayici.DijkstraSonucu ds = rotaHesaplayici.dijkstra(baslangic);
                    Bolge b1 = g.hedefYol.bolge1();
                    Bolge b2 = g.hedefYol.bolge2();
                    double d1 = ds.ulasilabilirMi(b1) ? ds.mesafe(b1) : Double.POSITIVE_INFINITY;
                    double d2 = ds.ulasilabilirMi(b2) ? ds.mesafe(b2) : Double.POSITIVE_INFINITY;
                    if (Double.isFinite(d1) || Double.isFinite(d2)) {
                        Bolge sec = d1 <= d2 ? b1 : b2;
                        yield Optional.of(new HedefRotaSonucu(ds.rota(sec), null));
                    }
                    yield Optional.empty();
                }
                RotaHesaplayici.DijkstraSonucu ds = rotaHesaplayici.dijkstra(baslangic);
                yield ds.ulasilabilirMi(g.olay.getBolge())
                        ? Optional.of(new HedefRotaSonucu(ds.rota(g.olay.getBolge()), null))
                        : Optional.empty();
            }
            case HASTANE_NAKLI -> {
                RotaHesaplayici.DijkstraSonucu ds = rotaHesaplayici.dijkstra(baslangic);
                if (g.nakilHastanesi != null && g.nakilHastanesi.musaitMi()
                        && ds.ulasilabilirMi(g.nakilHastanesi.getBolge())) {
                    yield Optional.of(new HedefRotaSonucu(ds.rota(g.nakilHastanesi.getBolge()), g.nakilHastanesi));
                }
                if (hastaneServisi != null) {
                    yield hastaneServisi.enYakinMusaitHastane(baslangic, false)
                            .map(hr -> new HedefRotaSonucu(hr.rota(), hr.hastane()));
                }
                yield Optional.empty();
            }
            case DONUS -> {
                RotaHesaplayici.DijkstraSonucu ds = rotaHesaplayici.dijkstra(baslangic);
                yield ds.ulasilabilirMi(g.ekip.getMerkezBolge())
                        ? Optional.of(new HedefRotaSonucu(ds.rota(g.ekip.getMerkezBolge()), null))
                        : Optional.empty();
            }
            default -> Optional.empty();
        };
    }

    // ------------------------------------------------------------------
    //  Gunluk & dinleyiciler (Observer)
    // ------------------------------------------------------------------

    public void gunluk(String mesaj) {
        String satir = ZamanUtil.saat(LocalDateTime.now()) + "  " + mesaj;
        gunlukGecmisi.add(satir);
        if (gunlukGecmisi.size() > 500) {
            gunlukGecmisi.remove(0);
        }
        for (SimulasyonDinleyici d : dinleyiciler) {
            d.gunlukMesaji(satir);
        }
    }

    public void durumDegistiBildir() {
        for (SimulasyonDinleyici d : dinleyiciler) {
            d.durumDegisti();
        }
    }

    public void dinleyiciEkle(SimulasyonDinleyici d) {
        dinleyiciler.add(d);
    }

    public void dinleyiciCikar(SimulasyonDinleyici d) {
        dinleyiciler.remove(d);
    }

    public List<AktifGorev> getAktifGorevler() {
        return List.copyOf(aktifGorevler);
    }

    public List<BakimKaydi> getBakimdakiEkipler() {
        return List.copyOf(bakimdakiEkipler);
    }

    public Optional<AktifGorev> ekibinGorevi(int ekipId) {
        return aktifGorevler.stream().filter(g -> g.ekip.getId() == ekipId).findFirst();
    }

    public List<String> getGunlukGecmisi() {
        return List.copyOf(gunlukGecmisi);
    }

    public Object getKilit() {
        return kilit;
    }

    public double getHizCarpani() {
        return hizCarpani;
    }

    public void setHizCarpani(double hizCarpani) {
        if (hizCarpani <= 0) throw new IllegalArgumentException("Hız çarpanı pozitif olmalı");
        this.hizCarpani = hizCarpani;
    }

    public void setEkipSerbestKaldiginda(Runnable r) {
        this.ekipSerbestKaldiginda = r == null ? () -> { } : r;
    }

    public void setYolAcildiginda(Consumer<BolgeBaglantisi> c) {
        this.yolAcildiginda = c;
    }

    public void setTickKancasi(DoubleConsumer kanca) {
        this.tickKancasi = kanca;
    }
}
