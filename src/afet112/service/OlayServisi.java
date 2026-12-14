package afet112.service;

import afet112.dao.BolgeDao;
import afet112.dao.GorevlendirmeDao;
import afet112.dao.HasarliBinaDao;
import afet112.dao.OlayDao;
import afet112.dao.OlayLogDao;
import afet112.exception.GecersizVeriException;
import afet112.exception.MusaitEkipYokException;
import afet112.model.Bolge;
import afet112.model.Gorevlendirme;
import afet112.model.Kullanici;
import afet112.model.OlayDurumu;
import afet112.model.OlayLog;
import afet112.model.OlayTuru;
import afet112.model.OncelikSeviyesi;
import afet112.model.olay.Olay;
import afet112.model.olay.OlayFabrikasi;
import afet112.util.SesUtil;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.function.Consumer;

/** Olay (ihbar) kaydetme, listeleme, iptal/kapatma ve demo test ihbari uretme servisi. */
public class OlayServisi {

    private static final String[] ORNEK_ISIMLER = {
            "Ahmet Yılmaz", "Fatma Kaya", "Mehmet Demir", "Zeynep Çelik",
            "Ali Şahin", "Elif Yıldız", "Mustafa Aydın", "Selin Öztürk"
    };

    private static final String[][] ORNEK_ACIKLAMALAR = {
            {"DEPREM", "Sarsıntı sonrası eski binada derin çatlaklar ve kısmi çökme bildirildi"},
            {"YANGIN", "4 katlı apartmanın 2. katında elektrik kontağından yangın çıktı"},
            {"TRAFIK_KAZASI", "Ana arterde 3 araçlı zincirleme kaza, araçta sıkışan yaralı var"},
            {"SEL", "Şiddetli yağış nedeniyle alt geçit ve bodrum katlar su altında kaldı"},
            {"SAGLIK", "Ani göğüs ağrısı ve nefes darlığı şikayeti, acil ambulans isteniyor"},
            {"TSUNAMI", "Marmara kıyısında ani deniz çekilmesi ve 2.5m tsunami dalgası, sahilde mahsur kalanlar var"},
            {"ORMAN_YANGINI", "[Sebep: Cam Şişe (Mercek Etkisi)] Ormanlık alanda kuru otlardan hızla yayılan yangın ihbarı"},
            {"KBRN_DENIZ_KAZASI", "İstanbul Boğazı geçişinde tanker çarpışması, kimyasal/petrol sızıntısı ve toksik duman"}
    };

    private final OlayDao olayDao;
    private final BolgeDao bolgeDao;
    private final GorevlendirmeDao gorevDao;
    private final OlayLogDao olayLogDao;
    private final YonlendirmeServisi yonlendirmeServisi;
    private final SimulasyonServisi simulasyon;
    private final Random rastgele = new Random();
    private HasarliBinaDao hasarliBinaDao;
    private Consumer<Olay> ormanYanginiDinleyici;

    public OlayServisi(OlayDao olayDao, BolgeDao bolgeDao, GorevlendirmeDao gorevDao, OlayLogDao olayLogDao,
                       YonlendirmeServisi yonlendirmeServisi, SimulasyonServisi simulasyon) {
        this.olayDao = olayDao;
        this.bolgeDao = bolgeDao;
        this.gorevDao = gorevDao;
        this.olayLogDao = olayLogDao;
        this.yonlendirmeServisi = yonlendirmeServisi;
        this.simulasyon = simulasyon;
    }

    public void setHasarliBinaDao(HasarliBinaDao hasarliBinaDao) {
        this.hasarliBinaDao = hasarliBinaDao;
    }

    public void setOrmanYanginiDinleyici(Consumer<Olay> ormanYanginiDinleyici) {
        this.ormanYanginiDinleyici = ormanYanginiDinleyici;
    }

    /** Yeni ihbar kaydi olusturur ve veritabanina yazar. */
    public Olay ihbarKaydet(OlayTuru tur, OncelikSeviyesi oncelik, Bolge bolge, String aciklama,
                            String ihbarEden, String telefon, int etkilenenKisi, Kullanici kaydeden)
            throws GecersizVeriException {
        return ihbarKaydet(tur, oncelik, bolge, aciklama, ihbarEden, telefon, etkilenenKisi, kaydeden, true);
    }

    /** Yeni ihbar kaydi olusturur; toplu tatbikatta bireysel alarm sesini susturmak icin kullanilir. */
    public Olay ihbarKaydet(OlayTuru tur, OncelikSeviyesi oncelik, Bolge bolge, String aciklama,
                            String ihbarEden, String telefon, int etkilenenKisi, Kullanici kaydeden,
                            boolean alarmCal)
            throws GecersizVeriException {
        if (tur == null) throw new GecersizVeriException("Olay türü seçilmelidir.");
        if (oncelik == null) throw new GecersizVeriException("Öncelik seviyesi seçilmelidir.");
        if (bolge == null) throw new GecersizVeriException("Bölge seçilmelidir.");
        if (etkilenenKisi < 0) throw new GecersizVeriException("Etkilenen kişi sayısı negatif olamaz.");
        if (aciklama == null || aciklama.trim().length() < 5) {
            throw new GecersizVeriException("Açıklama en az 5 karakter olmalıdır.");
        }

        Olay olay = OlayFabrikasi.olustur(tur);
        olay.setOncelik(oncelik);
        olay.setBolge(bolge);
        olay.setAciklama(aciklama.trim());
        olay.setIhbarEden(ihbarEden == null ? "" : ihbarEden.trim());
        olay.setTelefon(telefon == null ? "" : telefon.trim());
        olay.setEtkilenenKisi(etkilenenKisi);
        olay.setDurum(OlayDurumu.BEKLEMEDE);
        olay.setOlusturmaZamani(LocalDateTime.now());
        if (kaydeden != null) {
            olay.setKaydedenId(kaydeden.getId());
        }

        olayDao.ekle(olay);
        if (tur == OlayTuru.ORMAN_YANGINI && ormanYanginiDinleyici != null) {
            ormanYanginiDinleyici.accept(olay);
        }
        if (alarmCal && olay.kritikMi()) {
            SesUtil.kritikAlarmCal();
        }
        simulasyon.gunluk(String.format("[İHBAR #%d] %s | %s | %s | Etkilenen: %d",
                olay.getId(), olay.getOncelik(), olay.getTur(), olay.getBolge(), olay.getEtkilenenKisi()));
        simulasyon.durumDegistiBildir();
        return olay;
    }

    public List<OlayLog> olayLoglari(int olayId) {
        return olayLogDao == null ? List.of() : olayLogDao.olayaGoreGetir(olayId);
    }

    /** Sunumda canli gosterim icin tek tikla rastgele bir acil ihbar olusturur ve yonlendirir. */
    public Olay rastgeleTestIhbariOlustur(Kullanici kaydeden) {
        try {
            List<Bolge> bolgeler = bolgeDao.tumunuGetir();
            OlayTuru[] turler = OlayTuru.values();
            OlayTuru tur = turler[rastgele.nextInt(turler.length)];
            Bolge bolge;
            if (tur == OlayTuru.TSUNAMI) {
                List<Bolge> kiyilar = bolgeler.stream()
                        .filter(b -> DepremTatbikatiServisi.KIYI_BOLGE_IDLERI.contains(b.getId()))
                        .toList();
                bolge = kiyilar.isEmpty()
                        ? bolgeler.get(rastgele.nextInt(bolgeler.size()))
                        : kiyilar.get(rastgele.nextInt(kiyilar.size()));
            } else if (tur == OlayTuru.ORMAN_YANGINI) {
                List<Integer> ormanBolgeler = List.of(1, 2, 10, 14, 15);
                List<Bolge> adaylar = bolgeler.stream()
                        .filter(b -> ormanBolgeler.contains(b.getId()))
                        .toList();
                bolge = adaylar.isEmpty()
                        ? bolgeler.get(rastgele.nextInt(bolgeler.size()))
                        : adaylar.get(rastgele.nextInt(adaylar.size()));
            } else {
                bolge = bolgeler.get(rastgele.nextInt(bolgeler.size()));
            }
            OncelikSeviyesi[] oncelikler = OncelikSeviyesi.values();
            OncelikSeviyesi oncelik = oncelikler[rastgele.nextInt(oncelikler.length)];

            String aciklama = ORNEK_ACIKLAMALAR[tur.ordinal()][1];
            String isim = ORNEK_ISIMLER[rastgele.nextInt(ORNEK_ISIMLER.length)];
            String tel = "05" + (30 + rastgele.nextInt(25)) + String.format("%07d", rastgele.nextInt(10_000_000));
            int etkilenen = (tur == OlayTuru.DEPREM || tur == OlayTuru.TSUNAMI)
                    ? (4 + rastgele.nextInt(14))
                    : rastgele.nextInt(6);

            Olay olay = ihbarKaydet(tur, oncelik, bolge, aciklama, isim, tel, etkilenen, kaydeden);
            try {
                yonlendirmeServisi.yonlendir(olay);
            } catch (MusaitEkipYokException e) {
                simulasyon.gunluk("[KUYRUK] " + e.getMessage());
            }
            return olay;
        } catch (GecersizVeriException e) {
            throw new IllegalStateException(e);
        }
    }

    public List<Olay> tumOlaylar() {
        return olayDao.tumunuGetir();
    }

    /** Aktif olaylari oncelik sirasina gore (triyaj) dondurur. */
    public List<Olay> aktifOlaylarSirali() {
        return olayDao.aktifOlaylar().stream().sorted().toList();
    }

    public Optional<Olay> idIleGetir(int id) {
        return olayDao.idIleGetir(id);
    }

    public List<Gorevlendirme> gorevlendirmeler(int olayId) {
        return gorevDao == null ? List.of() : gorevDao.olayaGoreGetir(olayId);
    }

    /** Beklemedeki veya ekip atamasi olmayan olayi iptal eder. */
    public void olayIptalEt(int olayId) throws GecersizVeriException {
        synchronized (simulasyon.getKilit()) {
            Olay olay = olayDao.idIleGetir(olayId)
                    .orElseThrow(() -> new GecersizVeriException("Olay bulunamadı."));
            if (!olay.getDurum().aktifMi()) {
                throw new GecersizVeriException("Bu olay zaten kapanmış.");
            }
            if (gorevDao.aktifGorevSayisi(olayId) > 0) {
                throw new GecersizVeriException("Olayda şu an aktif görev yapan ekipler var; tamamlanmasını bekleyin.");
            }
            olayDao.durumDegistir(olayId, OlayDurumu.IPTAL);
            simulasyon.gunluk("[İPTAL] Olay #" + olayId + " iptal edildi.");
            simulasyon.durumDegistiBildir();
        }
    }

    /** Aktif gorevi kalmamis bir olayi manuel olarak tamamlandi isaretler. */
    public void olayTamamla(int olayId) throws GecersizVeriException {
        synchronized (simulasyon.getKilit()) {
            Olay olay = olayDao.idIleGetir(olayId)
                    .orElseThrow(() -> new GecersizVeriException("Olay bulunamadı."));
            if (!olay.getDurum().aktifMi()) {
                throw new GecersizVeriException("Bu olay zaten kapanmış.");
            }
            if (gorevDao.aktifGorevSayisi(olayId) > 0) {
                throw new GecersizVeriException("Ekipler henüz olay yerinde görevde. Ekipler görevini bitirdiğinde olay otomatik kapanacaktır.");
            }
            olayDao.durumDegistir(olayId, OlayDurumu.TAMAMLANDI);
            simulasyon.gunluk("[KAPANDI] Olay #" + olayId + " operatör tarafından tamamlandı.");
            if (hasarliBinaDao != null) {
                int kurtarilan = hasarliBinaDao.olayBinalariniTahliyeEt(olayId);
                if (kurtarilan > 0) {
                    simulasyon.gunluk("[KURTARMA] Olay #" + olayId + " kapsamındaki "
                            + kurtarilan + " bina tahliye edildi olarak güncellendi.");
                }
            }
            simulasyon.durumDegistiBildir();
        }
    }
}
