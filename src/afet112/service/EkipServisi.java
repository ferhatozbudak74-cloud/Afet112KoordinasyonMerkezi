package afet112.service;

import afet112.dao.EkipDao;
import afet112.dao.PersonelDao;
import afet112.exception.GecersizVeriException;
import afet112.model.Bolge;
import afet112.model.EkipDurumu;
import afet112.model.EkipTuru;
import afet112.model.Personel;
import afet112.model.ekip.Ekip;
import afet112.model.ekip.EkipFabrikasi;

import java.util.List;

/** Ekip ve personel yonetim islemleri. */
public class EkipServisi {

    private final EkipDao ekipDao;
    private final PersonelDao personelDao;
    private final SimulasyonServisi simulasyon;
    private final YonlendirmeServisi yonlendirmeServisi;

    public EkipServisi(EkipDao ekipDao, PersonelDao personelDao,
                       SimulasyonServisi simulasyon, YonlendirmeServisi yonlendirmeServisi) {
        this.ekipDao = ekipDao;
        this.personelDao = personelDao;
        this.simulasyon = simulasyon;
        this.yonlendirmeServisi = yonlendirmeServisi;
    }

    // ------------------------------------------------------------------
    //  Ekipler
    // ------------------------------------------------------------------

    public List<Ekip> tumEkipler() {
        return ekipDao.tumunuGetir();
    }

    public Ekip ekipEkle(String kod, EkipTuru tur, Bolge merkezBolge) throws GecersizVeriException {
        String temizKod = kodKontrol(kod, 0);
        if (tur == null) throw new GecersizVeriException("Ekip türü seçilmelidir.");
        if (merkezBolge == null) throw new GecersizVeriException("Merkez bölge seçilmelidir.");

        Ekip ekip = EkipFabrikasi.olustur(tur, 0, temizKod, merkezBolge);
        ekipDao.ekle(ekip);
        simulasyon.gunluk("[EKİP] Yeni ekip eklendi: " + ekip.getKod() + " (" + tur + " - " + merkezBolge + ")");
        yonlendirmeServisi.bekleyenleriYonlendir();
        simulasyon.durumDegistiBildir();
        return ekip;
    }

    public void ekipGuncelle(int id, String kod, EkipTuru tur, Bolge merkezBolge) throws GecersizVeriException {
        synchronized (simulasyon.getKilit()) {
            Ekip mevcut = ekipDao.idIleGetir(id)
                    .orElseThrow(() -> new GecersizVeriException("Ekip bulunamadı."));
            if (mevcut.getDurum().gorevdeMi()) {
                throw new GecersizVeriException("Görevdeki ekip düzenlenemez.");
            }
            String temizKod = kodKontrol(kod, id);
            Ekip guncel = EkipFabrikasi.olustur(tur, id, temizKod, merkezBolge);
            guncel.setDurum(mevcut.getDurum());
            ekipDao.guncelle(guncel);
            simulasyon.durumDegistiBildir();
        }
    }

    public void ekipSil(int id) throws GecersizVeriException {
        synchronized (simulasyon.getKilit()) {
            Ekip mevcut = ekipDao.idIleGetir(id)
                    .orElseThrow(() -> new GecersizVeriException("Ekip bulunamadı."));
            if (mevcut.getDurum().gorevdeMi()) {
                throw new GecersizVeriException("Görevdeki ekip silinemez.");
            }
            ekipDao.sil(id);
            simulasyon.gunluk("[EKİP] Ekip devre dışı bırakıldı: " + mevcut.getKod());
            simulasyon.durumDegistiBildir();
        }
    }

    public void bakimDurumuDegistir(int id) throws GecersizVeriException {
        synchronized (simulasyon.getKilit()) {
            Ekip ekip = ekipDao.idIleGetir(id)
                    .orElseThrow(() -> new GecersizVeriException("Ekip bulunamadı."));
            if (ekip.getDurum() == EkipDurumu.MUSAIT) {
                ekip.bakimaAl();
                ekipDao.durumGuncelle(ekip);
                simulasyon.gunluk("[BAKIM] " + ekip.getKod() + " bakıma alındı.");
            } else if (ekip.getDurum() == EkipDurumu.BAKIMDA) {
                ekip.bakimdanCikar();
                ekipDao.durumGuncelle(ekip);
                simulasyon.gunluk("[BAKIM] " + ekip.getKod() + " bakımdan çıktı, müsait.");
                yonlendirmeServisi.bekleyenleriYonlendir();
            } else {
                throw new GecersizVeriException("Sadece müsait veya bakımdaki ekiplerin bakım durumu değiştirilebilir.");
            }
            simulasyon.durumDegistiBildir();
        }
    }

    private String kodKontrol(String kod, int haricId) throws GecersizVeriException {
        if (kod == null || kod.trim().length() < 3) {
            throw new GecersizVeriException("Ekip kodu en az 3 karakter olmalıdır (ör: AMB-08).");
        }
        String temiz = kod.trim().toUpperCase();
        if (ekipDao.kodKullaniliyorMu(temiz, haricId)) {
            throw new GecersizVeriException("'" + temiz + "' ekip kodu zaten kullanılıyor.");
        }
        return temiz;
    }

    // ------------------------------------------------------------------
    //  Personel
    // ------------------------------------------------------------------

    public List<Personel> tumPersonel() {
        return personelDao.tumunuGetir();
    }

    public List<Personel> ekipPersoneli(int ekipId) {
        return personelDao.ekibeGoreGetir(ekipId);
    }

    public List<String> unvanlar() {
        return personelDao.unvanlar();
    }

    public Personel personelEkle(String adSoyad, String unvan, String telefon, Integer ekipId)
            throws GecersizVeriException {
        if (adSoyad == null || adSoyad.trim().length() < 3) {
            throw new GecersizVeriException("Ad Soyad en az 3 karakter olmalıdır.");
        }
        if (unvan == null || unvan.trim().length() < 2) {
            throw new GecersizVeriException("Ünvan boş bırakılamaz.");
        }
        Personel p = new Personel(0, adSoyad.trim(), unvan.trim(),
                telefon == null ? "" : telefon.trim(), ekipId);
        personelDao.ekle(p);
        simulasyon.durumDegistiBildir();
        return p;
    }

    public void personelGuncelle(Personel p) throws GecersizVeriException {
        if (p.getAdSoyad() == null || p.getAdSoyad().trim().length() < 3) {
            throw new GecersizVeriException("Ad Soyad en az 3 karakter olmalıdır.");
        }
        if (p.getUnvan() == null || p.getUnvan().trim().length() < 2) {
            throw new GecersizVeriException("Ünvan boş bırakılamaz.");
        }
        p.setAdSoyad(p.getAdSoyad().trim());
        p.setUnvan(p.getUnvan().trim());
        personelDao.guncelle(p);
        simulasyon.durumDegistiBildir();
    }

    public void personelSil(int id) {
        personelDao.sil(id);
        simulasyon.durumDegistiBildir();
    }
}
