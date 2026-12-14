package afet112.service;

import afet112.model.KrizKarari;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Canli tatbikat sirasinda kriz komutanina iki secenekli (A/B) acil karar kartlari uretir,
 * secilen aksiyonun operasyon puanini ve sonuc metnini kaydeder.
 */
public class KrizKararServisi {

    public static final String KARAR_DEPREM = "DEPREM_KOPRU_HASTANE";
    public static final String KARAR_DEPREM_JENERATOR = "DEPREM_HASTANE_JENERATOR";
    public static final String KARAR_TSUNAMI = "TSUNAMI_TAHLIYE_DARBOGAZI";
    public static final String KARAR_ORMAN = "ORMAN_RUZGAR_TAHLIYE";
    public static final String KARAR_ORMAN_UCAK = "ORMAN_UCAK_ARIZASI";
    public static final String KARAR_BOGAZ = "BOGAZ_KBRN_TAHLIYE";
    public static final String KARAR_BOGAZ_AKINTI = "BOGAZ_AKINTI_PATLAMA";

    public record KararSonucu(KrizKarari karar, char secenek, int bonusPuan, String ozetMesaj) {}

    private final Map<String, KrizKarari> senaryolar = new LinkedHashMap<>();
    private final Set<String> tetiklenenler = ConcurrentHashMap.newKeySet();
    private final Map<String, KararSonucu> verilenKararlar = new ConcurrentHashMap<>();
    private volatile Consumer<KrizKarari> kararDinleyici;
    private volatile boolean kararEkranda = false;
    private int demoSira = 0;

    public KrizKararServisi() {
        senaryolar.put(KARAR_DEPREM, new KrizKarari(
                KARAR_DEPREM,
                "SÜRPRİZ KRİZ: Köprü Hasarı & Acil Sevkiyat",
                "Boğaz köprüsü ayaklarında çatlak ve viyadükte hasar tespit edildi. Ağır ambulans ve kurtarma konvoyları bekliyor!",
                "Köprüleri Kapat + Hava Köprüsü Kur",
                "Risk sıfırlanır; hasta nakli Helikopter ve Deniz yoluna kaydırılır (+6 Operasyon Puanı).",
                "Tek Şerit Kontrollü Konvoy Geçişi",
                "Karayolu kısa süreli açık kalır; hız artar ancak güvenlik marjı düşer (+2 Operasyon Puanı).",
                20
        ));
        senaryolar.put(KARAR_DEPREM_JENERATOR, new KrizKarari(
                KARAR_DEPREM_JENERATOR,
                "SÜRPRİZ KRİZ: Artçı Sonrası Hastane Jeneratör Arızası",
                "Artçı sarsıntı nedeniyle bölge hastanesinde ana şebeke ve yoğun bakım jeneratörü devre dışı kaldı!",
                "Mobil Enerji Ekibi Sevk Et + Acil Hasta Transferi",
                "Altyapı ekibi mobil trafo kurar, yoğun bakım hastaları güvenle nakledilir (+6 Operasyon Puanı).",
                "Mevcut Yedek Akü ile Şebekenin Dönmesini Bekle",
                "Saha ekibi tasarruf edilir ancak hastanede kesinti riski sürer (+2 Operasyon Puanı).",
                20
        ));
        senaryolar.put(KARAR_TSUNAMI, new KrizKarari(
                KARAR_TSUNAMI,
                "SÜRPRİZ KRİZ: Kıyı Tahliyesinde Trafik Darboğazı",
                "Tsunami uyarısıyla sahil yoluna çıkan sivil araçlar kilitlendi; ambulans ve itfaiye konvoyları sıkıştı!",
                "Sahil Şeridini Sivil Trafiğe Kapat + Denizden Tahliye",
                "Sahil Güvenlik botları kıyıyı boşaltır, vatandaşlar toplanma alanına yürütülür (+6 Operasyon Puanı).",
                "Polis Eskortu ile Kademeli Karadan Geçiş Aç",
                "Araç tahliyesi sürer ancak acil araç varış süreleri uzar (+3 Operasyon Puanı).",
                20
        ));
        senaryolar.put(KARAR_ORMAN, new KrizKarari(
                KARAR_ORMAN,
                "SÜRPRİZ KRİZ: Lodos Rüzgarı Yön Değiştirdi",
                "Şiddetli lodos alev cephesini orman kenarı yerleşimlere çevirdi. Hava ve kara kaynaklarını önceliklendirin!",
                "Yerleşim Tahliyesi + Su Perdesi Önceliği",
                "Sivil can kaybı riski düşer; itfaiye ve polis yerleşim hattını korur (+6 Operasyon Puanı).",
                "Tüm Filoyu Tepe Yangın Odağına Odakla",
                "Yangın hızlı bastırılır ancak yerleşim tahliyesi ikincil plana düşer (+4 Operasyon Puanı).",
                20
        ));
        senaryolar.put(KARAR_ORMAN_UCAK, new KrizKarari(
                KARAR_ORMAN_UCAK,
                "SÜRPRİZ KRİZ: Yangın Uçağı Hidrolik Kapak Arızası",
                "CL-415 yangın uçağının su boşaltma kapağında basınç düşüşü bildirildi! Acil uçuş kararı verin:",
                "Uçağı Güvenli Bakıma Çek + İHA & Arazöz Desteği",
                "Pilot/uçak güvenliği korunur, İHA termal yönlendirmesiyle arazözler cepheyi tutar (+6 Operasyon Puanı).",
                "Son Bir Düşük İrtifa Sortisi Daha Yaptır",
                "Yangına anlık baskı kurulur fakat uçuş emniyet riski yükselir (+2 Operasyon Puanı).",
                20
        ));
        senaryolar.put(KARAR_BOGAZ, new KrizKarari(
                KARAR_BOGAZ,
                "SÜRPRİZ KRİZ: Boğaz KBRN Toksik Bulut Riski",
                "Tanker çarpışması sonrası kimyasal buhar rüzgarla kıyıdaki kalabalık iskelelere sürükleniyor!",
                "Boğaz Trafiğini Durdur + Kıyı Tahliyesi Başlat",
                "Halk maruziyeti önlenir; KBRN ve Sahil Güvenlik tam izolasyon kurar (+6 Operasyon Puanı).",
                "Sadece Deniz Bariyeri Ser, Trafiği Açık Tut",
                "Deniz ulaşımı aksamaz fakat kıyı şeridinde koku/duman riski sürer (+2 Operasyon Puanı).",
                20
        ));
        senaryolar.put(KARAR_BOGAZ_AKINTI, new KrizKarari(
                KARAR_BOGAZ_AKINTI,
                "SÜRPRİZ KRİZ: Boğaz Ters Akıntısı & Makine Dairesi Dumanı",
                "Boğaz'daki ters akıntı petrol bariyerini zorluyor; kazazede tankerin makine dairesinden sıcak duman yükseliyor!",
                "Çift Katmanlı Bariyer + Köpüklü Soğutma Başlat",
                "Parlama riski tamamen söndürülür ve kıyıya sızıntı engellenir (+6 Operasyon Puanı).",
                "Tankeri Römorkörle Açık Denize Çek",
                "Boğaz hızlı açılır ancak sızıntının Marmara'ya yayılma riski doğar (+3 Operasyon Puanı).",
                20
        ));
    }

    public int senaryoSayisi() {
        return senaryolar.size();
    }

    public boolean isKararEkranda() {
        return kararEkranda;
    }

    public void kararKapatildi() {
        kararEkranda = false;
    }

    public void setKararDinleyici(Consumer<KrizKarari> dinleyici) {
        this.kararDinleyici = dinleyici;
    }

    public KrizKarari tetikle(String kararId) {
        KrizKarari k = senaryolar.get(kararId);
        if (k == null || kararEkranda || !tetiklenenler.add(kararId)) {
            return null;
        }
        Consumer<KrizKarari> d = kararDinleyici;
        if (d != null) {
            kararEkranda = true;
            d.accept(k);
        }
        return k;
    }

    /** Demo / Test menusunden tek tikla siradaki surpriz kriz kartini acar. */
    public KrizKarari rastgeleSurprizTetikle() {
        KrizKarari secilen = null;
        for (KrizKarari aday : senaryolar.values()) {
            if (!tetiklenenler.contains(aday.id())) {
                secilen = aday;
                break;
            }
        }
        if (secilen == null && !senaryolar.isEmpty()) {
            var liste = new java.util.ArrayList<>(senaryolar.values());
            secilen = liste.get(demoSira++ % liste.size());
        }
        if (secilen == null || kararEkranda) return null;
        tetiklenenler.add(secilen.id());
        Consumer<KrizKarari> d = kararDinleyici;
        if (d != null) {
            kararEkranda = true;
            d.accept(secilen);
        }
        return secilen;
    }

    public KararSonucu kararVer(String kararId, char secenek) {
        kararEkranda = false;
        KrizKarari k = senaryolar.get(kararId);
        if (k == null) return null;
        char s = Character.toUpperCase(secenek) == 'B' ? 'B' : 'A';
        int puan;
        if (s == 'A') {
            puan = 6;
        } else if (KARAR_ORMAN.equals(kararId)) {
            puan = 4;
        } else if (KARAR_TSUNAMI.equals(kararId) || KARAR_BOGAZ_AKINTI.equals(kararId)) {
            puan = 3;
        } else {
            puan = 2;
        }
        String etiket = s == 'A' ? k.secenekAEtiket() : k.secenekBEtiket();
        String ozet = "[KRİZ KARARI - " + s + "] " + etiket + " (+" + puan + " puan)";
        KararSonucu sonuc = new KararSonucu(k, s, puan, ozet);
        verilenKararlar.put(kararId, sonuc);
        return sonuc;
    }

    public int toplamBonusPuan() {
        int top = 0;
        for (KararSonucu ks : verilenKararlar.values()) {
            top += ks.bonusPuan();
        }
        return Math.min(10, top);
    }

    public Map<String, KararSonucu> getVerilenKararlar() {
        return Collections.unmodifiableMap(verilenKararlar);
    }

    public KrizKarari getSenaryo(String id) {
        return senaryolar.get(id);
    }

    public void sifirla() {
        tetiklenenler.clear();
        verilenKararlar.clear();
        kararEkranda = false;
    }
}
