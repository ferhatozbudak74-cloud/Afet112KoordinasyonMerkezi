package afet112.service;

import afet112.dao.ToplanmaAlaniDao;
import afet112.exception.GecersizVeriException;
import afet112.model.Bolge;
import afet112.model.ToplanmaAlani;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Afet sonrasi tahliye edilen vatandaslarin en yakin acil toplanma alanina yerlestirilmesini
 * ve AFAD Lojistik TIR'larin cadir kapasitesini artirmasini yonetir.
 */
public class ToplanmaAlaniServisi {

    private final ToplanmaAlaniDao dao;
    private final SimulasyonServisi simulasyon;

    public ToplanmaAlaniServisi(ToplanmaAlaniDao dao, SimulasyonServisi simulasyon) {
        this.dao = dao;
        this.simulasyon = simulasyon;
    }

    public List<ToplanmaAlani> tumAlanlar() {
        return dao.tumunuGetir();
    }

    /** Verilen bolgeye en yakin, bos kapasitesi bulunan toplanma alanini dondurur. */
    public Optional<ToplanmaAlani> enYakinMusaitAlan(Bolge kaynak) {
        if (kaynak == null) return Optional.empty();
        List<ToplanmaAlani> musaitler = dao.tumunuGetir().stream()
                .filter(ToplanmaAlani::musaitMi)
                .toList();
        if (musaitler.isEmpty()) return Optional.empty();

        return musaitler.stream().min(Comparator.comparingDouble(a -> {
            double dx = a.getHaritaX() - kaynak.getX();
            double dy = a.getHaritaY() - kaynak.getY();
            double mesafe = Math.hypot(dx, dy);
            return a.getBolge() != null && a.getBolge().equals(kaynak) ? mesafe * 0.5 : mesafe;
        }));
    }

    /** Tahliye edilen vatandaslari en yakin toplanma alanina yerlestirir; gercekten yerlesen kisiyi dondurur. */
    public int vatandasTahliyeEt(Bolge kaynakBolge, int kisi) {
        if (kaynakBolge == null || kisi <= 0) return 0;
        int kalan = kisi;
        int yerlesenToplam = 0;
        while (kalan > 0) {
            Optional<ToplanmaAlani> opt = enYakinMusaitAlan(kaynakBolge);
            if (opt.isEmpty()) break;
            ToplanmaAlani alan = opt.get();
            int eklenecek = Math.min(kalan, alan.bosKapasite());
            if (eklenecek <= 0) break;
            dao.vatandasYerlestir(alan.getId(), eklenecek);
            yerlesenToplam += eklenecek;
            kalan -= eklenecek;
            int yeniDolu = Math.min(alan.getKapasite(), alan.getDoluKisi() + eklenecek);
            if (simulasyon != null) {
                simulasyon.gunluk(String.format(
                        "[TAHLİYE] %d vatandaş → %s toplanma alanına yerleştirildi (Doluluk: %d/%d)",
                        eklenecek, alan.getAd(), yeniDolu, alan.getKapasite()));
            }
        }
        if (yerlesenToplam > 0 && simulasyon != null) {
            simulasyon.durumDegistiBildir();
        }
        return yerlesenToplam;
    }

    /** AFAD Lojistik TIR olay yerine ulasinca en yakin toplanma alanina +50 cadir (+250 kapasite) ekler. */
    public Optional<ToplanmaAlani> lojistikCadirKur(Bolge bolge, String ekipKodu) {
        if (bolge == null) return Optional.empty();
        List<ToplanmaAlani> tum = dao.tumunuGetir();
        Optional<ToplanmaAlani> enYakin = tum.stream()
                .min(Comparator.comparingDouble(a -> Math.hypot(a.getHaritaX() - bolge.getX(), a.getHaritaY() - bolge.getY())));
        enYakin.ifPresent(alan -> {
            dao.cadirKur(alan.getId(), 50, 250);
            if (simulasyon != null) {
                simulasyon.gunluk(String.format(
                        "[TOPLANMA ALANI] %s, %s alanında +50 çadır (+250 kapasite) kurdu!",
                        ekipKodu, alan.getAd()));
                simulasyon.durumDegistiBildir();
            }
        });
        return enYakin;
    }

    public void manuelCadirKur(int alanId, int ekCadir) throws GecersizVeriException {
        if (ekCadir <= 0 || ekCadir > 200) {
            throw new GecersizVeriException("Çadır sayısı 1 ile 200 arasında olmalıdır.");
        }
        ToplanmaAlani alan = dao.idIleGetir(alanId)
                .orElseThrow(() -> new GecersizVeriException("Toplanma alanı bulunamadı."));
        int ekKapasite = ekCadir * 5;
        dao.cadirKur(alanId, ekCadir, ekKapasite);
        if (simulasyon != null) {
            simulasyon.gunluk(String.format(
                    "[TOPLANMA ALANI] %s alanına +%d çadır (+%d kapasite) eklendi.",
                    alan.getAd(), ekCadir, ekKapasite));
            simulasyon.durumDegistiBildir();
        }
    }

    public ToplanmaAlani yeniAlanEkle(String ad, Bolge bolge, int kapasite, int cadirSayisi)
            throws GecersizVeriException {
        if (ad == null || ad.trim().length() < 3) {
            throw new GecersizVeriException("Alan adı en az 3 karakter olmalıdır.");
        }
        if (bolge == null) throw new GecersizVeriException("Bölge seçilmelidir.");
        if (kapasite < 20 || kapasite > 10_000) {
            throw new GecersizVeriException("Kapasite 20 ile 10.000 arasında olmalıdır.");
        }
        if (cadirSayisi < 0 || cadirSayisi > 2_000) {
            throw new GecersizVeriException("Çadır sayısı 0 ile 2.000 arasında olmalıdır.");
        }
        double hx = Math.max(45.0, Math.min(975.0, bolge.getX() + 26.0));
        double hy = Math.max(45.0, Math.min(565.0, bolge.getY() - 22.0));
        ToplanmaAlani yeni = dao.ekle(new ToplanmaAlani(0, ad.trim(), bolge, hx, hy, kapasite, 0, cadirSayisi));
        if (simulasyon != null) {
            simulasyon.gunluk("[TOPLANMA ALANI] Yeni acil toplanma alanı eklendi: " + yeni.getAd());
            simulasyon.durumDegistiBildir();
        }
        return yeni;
    }

    public void tumAlanlariSifirla() {
        dao.tumunuSifirla();
        if (simulasyon != null) {
            simulasyon.gunluk("[TOPLANMA ALANI] Tüm toplanma alanlarındaki doluluk kayıtları sıfırlandı.");
            simulasyon.durumDegistiBildir();
        }
    }
}
