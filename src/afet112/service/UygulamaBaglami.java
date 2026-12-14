package afet112.service;

import afet112.dao.BolgeDao;
import afet112.dao.EkipDao;
import afet112.dao.GorevlendirmeDao;
import afet112.dao.HasarliBinaDao;
import afet112.dao.HastaneDao;
import afet112.dao.IstatistikDao;
import afet112.dao.KullaniciDao;
import afet112.dao.OlayDao;
import afet112.dao.OlayLogDao;
import afet112.dao.PersonelDao;
import afet112.dao.ToplanmaAlaniDao;

/**
 * Dependency Injection (Bagimlilik Enjeksiyonu) merkezi:
 * Tum DAO ve servis nesnelerini tek noktada olusturup birbirine baglar.
 */
public class UygulamaBaglami {

    private final BolgeDao bolgeDao;
    private final EkipDao ekipDao;
    private final OlayDao olayDao;
    private final GorevlendirmeDao gorevDao;
    private final OlayLogDao olayLogDao;
    private final HasarliBinaDao hasarliBinaDao;
    private final HastaneDao hastaneDao;
    private final PersonelDao personelDao;
    private final KullaniciDao kullaniciDao;
    private final IstatistikDao istatistikDao;
    private final ToplanmaAlaniDao toplanmaAlaniDao;

    private final RotaHesaplayici rotaHesaplayici;
    private final SimulasyonServisi simulasyonServisi;
    private final HastaneServisi hastaneServisi;
    private final YonlendirmeServisi yonlendirmeServisi;
    private final KimlikServisi kimlikServisi;
    private final OlayServisi olayServisi;
    private final DepremTatbikatiServisi depremTatbikatiServisi;
    private final EkipServisi ekipServisi;
    private final RaporServisi raporServisi;
    private final ToplanmaAlaniServisi toplanmaAlaniServisi;
    private final AltyapiServisi altyapiServisi;
    private final KrizKararServisi krizKararServisi;
    private final VatandasSunucuServisi vatandasSunucuServisi;

    public UygulamaBaglami() {
        this.bolgeDao = new BolgeDao();
        this.ekipDao = new EkipDao(bolgeDao);
        this.olayDao = new OlayDao(bolgeDao);
        this.gorevDao = new GorevlendirmeDao();
        this.olayLogDao = new OlayLogDao();
        this.hasarliBinaDao = new HasarliBinaDao(bolgeDao);
        this.hastaneDao = new HastaneDao(bolgeDao);
        this.personelDao = new PersonelDao();
        this.kullaniciDao = new KullaniciDao();
        this.istatistikDao = new IstatistikDao();
        this.toplanmaAlaniDao = new ToplanmaAlaniDao(bolgeDao);

        this.rotaHesaplayici = new RotaHesaplayici(bolgeDao.tumunuGetir(), bolgeDao.baglantilariGetir());
        this.altyapiServisi = new AltyapiServisi();
        this.krizKararServisi = new KrizKararServisi();
        this.simulasyonServisi = new SimulasyonServisi(ekipDao, olayDao, gorevDao, rotaHesaplayici);
        this.simulasyonServisi.setHasarliBinaDao(hasarliBinaDao);
        this.simulasyonServisi.setAltyapiServisi(altyapiServisi);
        this.toplanmaAlaniServisi = new ToplanmaAlaniServisi(toplanmaAlaniDao, simulasyonServisi);
        this.simulasyonServisi.setToplanmaAlaniServisi(toplanmaAlaniServisi);
        this.hastaneServisi = new HastaneServisi(hastaneDao, rotaHesaplayici, simulasyonServisi);
        this.simulasyonServisi.setHastaneServisi(hastaneServisi);
        this.yonlendirmeServisi = new YonlendirmeServisi(
                bolgeDao, ekipDao, olayDao, gorevDao, rotaHesaplayici, simulasyonServisi);
        this.kimlikServisi = new KimlikServisi(kullaniciDao);
        this.olayServisi = new OlayServisi(olayDao, bolgeDao, gorevDao, olayLogDao, yonlendirmeServisi, simulasyonServisi);
        this.olayServisi.setHasarliBinaDao(hasarliBinaDao);
        this.depremTatbikatiServisi = new DepremTatbikatiServisi(
                bolgeDao, rotaHesaplayici, olayServisi, yonlendirmeServisi, simulasyonServisi, hasarliBinaDao);
        this.depremTatbikatiServisi.setToplanmaAlaniServisi(toplanmaAlaniServisi);
        this.depremTatbikatiServisi.setAltyapiServisi(altyapiServisi);
        this.depremTatbikatiServisi.setKrizKararServisi(krizKararServisi);
        this.olayServisi.setOrmanYanginiDinleyici(depremTatbikatiServisi::manuelOrmanYanginiKaydet);
        this.ekipServisi = new EkipServisi(ekipDao, personelDao, simulasyonServisi, yonlendirmeServisi);
        this.raporServisi = new RaporServisi(olayDao, gorevDao, istatistikDao, hastaneDao);
        this.vatandasSunucuServisi = new VatandasSunucuServisi(
                bolgeDao, olayServisi, yonlendirmeServisi, simulasyonServisi);

        // Bir ekip merkeze dondugunde kuyrukta bekleyen olay varsa otomatik yonlendir
        this.simulasyonServisi.setEkipSerbestKaldiginda(yonlendirmeServisi::bekleyenleriYonlendir);
        this.simulasyonServisi.setYolAcildiginda(yol -> yonlendirmeServisi.yolDurumuDegistir(yol, false));
        this.simulasyonServisi.setTickKancasi(depremTatbikatiServisi::simulasyonAdimi);
    }

    /** Veritabani baglantisi olmadan birim ve goruntu testleri icin hafif DI yapicisi. */
    protected UygulamaBaglami(BolgeDao bolgeDao, RotaHesaplayici rotaHesaplayici,
                               SimulasyonServisi simulasyonServisi,
                               DepremTatbikatiServisi depremTatbikatiServisi) {
        this.bolgeDao = bolgeDao;
        this.ekipDao = null;
        this.olayDao = null;
        this.gorevDao = null;
        this.olayLogDao = null;
        this.hasarliBinaDao = null;
        this.hastaneDao = null;
        this.personelDao = null;
        this.kullaniciDao = null;
        this.istatistikDao = null;
        this.toplanmaAlaniDao = null;
        this.rotaHesaplayici = rotaHesaplayici;
        this.simulasyonServisi = simulasyonServisi;
        this.hastaneServisi = null;
        this.yonlendirmeServisi = null;
        this.kimlikServisi = null;
        this.olayServisi = null;
        this.depremTatbikatiServisi = depremTatbikatiServisi;
        this.ekipServisi = null;
        this.raporServisi = null;
        this.toplanmaAlaniServisi = null;
        this.altyapiServisi = new AltyapiServisi();
        this.krizKararServisi = new KrizKararServisi();
        this.vatandasSunucuServisi = null;
    }

    public BolgeDao getBolgeDao() {
        return bolgeDao;
    }

    public HasarliBinaDao getHasarliBinaDao() {
        return hasarliBinaDao;
    }

    public IstatistikDao getIstatistikDao() {
        return istatistikDao;
    }

    public RotaHesaplayici getRotaHesaplayici() {
        return rotaHesaplayici;
    }

    public SimulasyonServisi getSimulasyonServisi() {
        return simulasyonServisi;
    }

    public HastaneServisi getHastaneServisi() {
        return hastaneServisi;
    }

    public YonlendirmeServisi getYonlendirmeServisi() {
        return yonlendirmeServisi;
    }

    public KimlikServisi getKimlikServisi() {
        return kimlikServisi;
    }

    public OlayServisi getOlayServisi() {
        return olayServisi;
    }

    public DepremTatbikatiServisi getDepremTatbikatiServisi() {
        return depremTatbikatiServisi;
    }

    public EkipServisi getEkipServisi() {
        return ekipServisi;
    }

    public RaporServisi getRaporServisi() {
        return raporServisi;
    }

    public ToplanmaAlaniServisi getToplanmaAlaniServisi() {
        return toplanmaAlaniServisi;
    }

    public OlayLogDao getOlayLogDao() {
        return olayLogDao;
    }

    public AltyapiServisi getAltyapiServisi() {
        return altyapiServisi;
    }

    public KrizKararServisi getKrizKararServisi() {
        return krizKararServisi;
    }

    public VatandasSunucuServisi getVatandasSunucuServisi() {
        return vatandasSunucuServisi;
    }
}
