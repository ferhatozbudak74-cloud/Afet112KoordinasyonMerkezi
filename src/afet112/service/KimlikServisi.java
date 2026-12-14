package afet112.service;

import afet112.dao.KullaniciDao;
import afet112.exception.GecersizVeriException;
import afet112.exception.KimlikDogrulamaException;
import afet112.model.Kullanici;
import afet112.model.KullaniciRol;
import afet112.util.SifreUtil;

import java.util.List;

/** Kullanici girisi, oturum yonetimi ve kullanici CRUD islemleri. */
public class KimlikServisi {

    private final KullaniciDao kullaniciDao;
    private Kullanici aktifKullanici;

    public KimlikServisi(KullaniciDao kullaniciDao) {
        this.kullaniciDao = kullaniciDao;
    }

    public Kullanici girisYap(String kullaniciAdi, String sifre) throws KimlikDogrulamaException {
        if (kullaniciAdi == null || kullaniciAdi.isBlank() || sifre == null || sifre.isEmpty()) {
            throw new KimlikDogrulamaException("Kullanıcı adı ve şifre boş bırakılamaz.");
        }
        Kullanici k = kullaniciDao.kullaniciAdiIleGetir(kullaniciAdi.trim())
                .orElseThrow(() -> new KimlikDogrulamaException("Kullanıcı adı veya şifre hatalı."));
        if (!SifreUtil.dogrula(sifre, k.getSifreHash())) {
            throw new KimlikDogrulamaException("Kullanıcı adı veya şifre hatalı.");
        }
        this.aktifKullanici = k;
        return k;
    }

    public void cikisYap() {
        this.aktifKullanici = null;
    }

    public Kullanici getAktifKullanici() {
        return aktifKullanici;
    }

    public List<Kullanici> tumKullanicilar() {
        return kullaniciDao.tumunuGetir();
    }

    public Kullanici kullaniciEkle(String kullaniciAdi, String sifre, String adSoyad, KullaniciRol rol)
            throws GecersizVeriException {
        String ka = temizleVeKontrolEt(kullaniciAdi, "Kullanıcı adı", 3);
        String ad = temizleVeKontrolEt(adSoyad, "Ad Soyad", 3);
        if (sifre == null || sifre.length() < 4) {
            throw new GecersizVeriException("Şifre en az 4 karakter olmalıdır.");
        }
        if (kullaniciDao.kullaniciAdiIleGetir(ka).isPresent()) {
            throw new GecersizVeriException("'" + ka + "' kullanıcı adı zaten kayıtlı.");
        }
        Kullanici k = new Kullanici(0, ka, SifreUtil.hashle(sifre), ad, rol);
        return kullaniciDao.ekle(k);
    }

    public void kullaniciGuncelle(Kullanici k, String yeniSifre) throws GecersizVeriException {
        String ka = temizleVeKontrolEt(k.getKullaniciAdi(), "Kullanıcı adı", 3);
        String ad = temizleVeKontrolEt(k.getAdSoyad(), "Ad Soyad", 3);
        k.setKullaniciAdi(ka);
        k.setAdSoyad(ad);

        Kullanici mevcut = kullaniciDao.idIleGetir(k.getId())
                .orElseThrow(() -> new GecersizVeriException("Kullanıcı bulunamadı."));
        if (mevcut.yoneticiMi() && !k.yoneticiMi() && kullaniciDao.yoneticiSayisi() <= 1) {
            throw new GecersizVeriException("Sistemdeki son yöneticinin rolü düşürülemez.");
        }
        kullaniciDao.guncelle(k);

        if (yeniSifre != null && !yeniSifre.isEmpty()) {
            if (yeniSifre.length() < 4) {
                throw new GecersizVeriException("Yeni şifre en az 4 karakter olmalıdır.");
            }
            kullaniciDao.sifreGuncelle(k.getId(), SifreUtil.hashle(yeniSifre));
        }
        if (aktifKullanici != null && aktifKullanici.getId() == k.getId()) {
            aktifKullanici.setAdSoyad(k.getAdSoyad());
            aktifKullanici.setRol(k.getRol());
        }
    }

    public void kullaniciSil(int id) throws GecersizVeriException {
        if (aktifKullanici != null && aktifKullanici.getId() == id) {
            throw new GecersizVeriException("Aktif oturumdaki kullanıcı silinemez.");
        }
        Kullanici k = kullaniciDao.idIleGetir(id)
                .orElseThrow(() -> new GecersizVeriException("Kullanıcı bulunamadı."));
        if (k.yoneticiMi() && kullaniciDao.yoneticiSayisi() <= 1) {
            throw new GecersizVeriException("Sistemdeki son yönetici silinemez.");
        }
        kullaniciDao.sil(id);
    }

    private String temizleVeKontrolEt(String metin, String alan, int minUzunluk) throws GecersizVeriException {
        if (metin == null || metin.trim().length() < minUzunluk) {
            throw new GecersizVeriException(alan + " en az " + minUzunluk + " karakter olmalıdır.");
        }
        return metin.trim();
    }
}
