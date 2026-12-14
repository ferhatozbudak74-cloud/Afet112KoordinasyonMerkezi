package afet112.service;

import afet112.dao.HastaneDao;
import afet112.exception.GecersizVeriException;
import afet112.model.Bolge;
import afet112.model.Hastane;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Hastane acil kapasite yonetimi ve kisitli Dijkstra (en yakin BOS YATAKLI hastane) servisi.
 */
public class HastaneServisi {

    public record HastaneRotasi(Hastane hastane, Rota rota) {
    }

    private final HastaneDao hastaneDao;
    private final RotaHesaplayici rotaHesaplayici;
    private final SimulasyonServisi simulasyon;

    public HastaneServisi(HastaneDao hastaneDao, RotaHesaplayici rotaHesaplayici, SimulasyonServisi simulasyon) {
        this.hastaneDao = hastaneDao;
        this.rotaHesaplayici = rotaHesaplayici;
        this.simulasyon = simulasyon;
    }

    public List<Hastane> tumHastaneler() {
        return hastaneDao.tumunuGetir();
    }

    /**
     * Verilen bolgeden Dijkstra ile ulasilabilen ve bos yatagi bulunan EN YAKIN hastaneyi bulur.
     */
    public Optional<HastaneRotasi> enYakinMusaitHastane(Bolge kaynakBolge) {
        return enYakinMusaitHastane(kaynakBolge, false);
    }

    /**
     * Hava araci ise kus ucusu (kapali kopruleri asarak), degilse Dijkstra ile en yakin musait hastaneyi bulur.
     */
    public Optional<HastaneRotasi> enYakinMusaitHastane(Bolge kaynakBolge, boolean havaAraci) {
        if (havaAraci) {
            return hastaneDao.musaitHastaneler().stream()
                    .filter(Hastane::musaitMi)
                    .min(Comparator.comparingDouble(h -> rotaHesaplayici.havaMesafesiKm(kaynakBolge, h.getBolge())))
                    .map(h -> new HastaneRotasi(h, rotaHesaplayici.havaRotasi(kaynakBolge, h.getBolge())));
        }
        RotaHesaplayici.DijkstraSonucu ds = rotaHesaplayici.dijkstra(kaynakBolge);
        return hastaneDao.musaitHastaneler().stream()
                .filter(h -> h.musaitMi() && ds.ulasilabilirMi(h.getBolge()))
                .min(Comparator.comparingDouble(h -> ds.mesafe(h.getBolge())))
                .map(h -> new HastaneRotasi(h, ds.rota(h.getBolge())));
    }

    public Hastane hastaKabulEt(int hastaneId, int hastaSayisi) {
        hastaneDao.hastaKabul(hastaneId, Math.max(1, hastaSayisi));
        return hastaneDao.idIleGetir(hastaneId).orElse(null);
    }

    public void hastaTaburcuEt(int hastaneId, int sayi) {
        hastaneDao.hastaTaburcu(hastaneId, Math.max(1, sayi));
        hastaneDao.idIleGetir(hastaneId).ifPresent(h ->
                simulasyon.gunluk(String.format("[HASTANE] %s: %d hasta taburcu edildi (Boş yatak: %d/%d).",
                        h.getAd(), sayi, h.bosYatak(), h.getToplamYatak())));
        simulasyon.durumDegistiBildir();
    }

    public void tumYataklariBosalt() {
        hastaneDao.tumYataklariSifirla();
        simulasyon.gunluk("[HASTANE] Tüm hastanelerdeki acil servis yatakları boşaltıldı.");
        simulasyon.durumDegistiBildir();
    }

    public Hastane hastaneEkle(String ad, Bolge bolge, int toplamYatak, int doluYatak, String telefon)
            throws GecersizVeriException {
        dogrula(ad, bolge, toplamYatak, doluYatak);
        Hastane h = hastaneDao.ekle(new Hastane(0, ad.trim(), bolge, toplamYatak, doluYatak,
                telefon == null ? "" : telefon.trim()));
        simulasyon.durumDegistiBildir();
        return h;
    }

    public void hastaneGuncelle(Hastane h) throws GecersizVeriException {
        dogrula(h.getAd(), h.getBolge(), h.getToplamYatak(), h.getDoluYatak());
        h.setAd(h.getAd().trim());
        hastaneDao.guncelle(h);
        simulasyon.durumDegistiBildir();
    }

    public void hastaneSil(int id) {
        hastaneDao.sil(id);
        simulasyon.durumDegistiBildir();
    }

    private void dogrula(String ad, Bolge bolge, int toplam, int dolu) throws GecersizVeriException {
        if (ad == null || ad.trim().length() < 3) {
            throw new GecersizVeriException("Hastane adı en az 3 karakter olmalıdır.");
        }
        if (bolge == null) throw new GecersizVeriException("Bölge seçilmelidir.");
        if (toplam <= 0) throw new GecersizVeriException("Toplam yatak kapasitesi 0'dan büyük olmalıdır.");
        if (dolu < 0 || dolu > toplam) {
            throw new GecersizVeriException("Dolu yatak sayısı 0 ile toplam yatak arasında olmalıdır.");
        }
    }
}
