package afet112.model.olay;

import afet112.model.Bolge;
import afet112.model.EkipTuru;
import afet112.model.OlayDurumu;
import afet112.model.OlayTuru;
import afet112.model.OncelikSeviyesi;
import afet112.model.Raporlanabilir;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

/**
 * Tum olay turlerinin ortak atasi.
 * <p>
 * Comparable: PriorityQueue icinde once yuksek oncelikli, esitse once eski olay gelir.
 * Template Method: mudahaleSuresiSn() ortak formulu kullanir, temel sureyi alt sinif verir.
 */
public abstract class Olay implements Comparable<Olay>, Raporlanabilir {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");

    private int id;
    private OncelikSeviyesi oncelik = OncelikSeviyesi.ORTA;
    private Bolge bolge;
    private String aciklama;
    private String ihbarEden;
    private String telefon;
    private int etkilenenKisi;
    private OlayDurumu durum = OlayDurumu.BEKLEMEDE;
    private LocalDateTime olusturmaZamani = LocalDateTime.now();
    private LocalDateTime kapanisZamani;
    private Integer kaydedenId;

    // ------------------------------------------------------------------
    //  Polimorfik metotlar
    // ------------------------------------------------------------------

    public abstract OlayTuru getTur();

    /** Bu olaya gonderilmesi gereken ekip turleri (ayni tur birden fazla olabilir). */
    public abstract List<EkipTuru> gerekliEkipler();

    /** Olay yerinde gecen temel mudahale suresi (simulasyon saniyesi). */
    protected abstract int temelMudahaleSuresiSn();

    /** Operatorun ihbar edene soylemesi gereken guvenlik talimati. */
    public abstract String getGuvenlikTalimati();

    /** Oncelige gore olceklenmis mudahale suresi. */
    public final int mudahaleSuresiSn() {
        return (int) Math.round(temelMudahaleSuresiSn() * oncelik.getSureKatsayisi());
    }

    public boolean kritikMi() {
        return oncelik == OncelikSeviyesi.KRITIK;
    }

    // ------------------------------------------------------------------
    //  Comparable & Raporlanabilir
    // ------------------------------------------------------------------

    @Override
    public int compareTo(Olay diger) {
        int fark = Integer.compare(diger.oncelik.getPuan(), this.oncelik.getPuan());
        if (fark != 0) return fark;
        return this.olusturmaZamani.compareTo(diger.olusturmaZamani);
    }

    @Override
    public String raporOlustur() {
        StringBuilder sb = new StringBuilder();
        sb.append("=========== OLAY #").append(id).append(" ===========\n");
        sb.append("Tür            : ").append(getTur()).append('\n');
        sb.append("Öncelik        : ").append(oncelik).append('\n');
        sb.append("Durum          : ").append(durum).append('\n');
        sb.append("Bölge          : ").append(bolge).append('\n');
        sb.append("Etkilenen Kişi : ").append(etkilenenKisi).append('\n');
        sb.append("İhbar Eden     : ").append(ihbarEden == null ? "-" : ihbarEden)
          .append(telefon == null || telefon.isBlank() ? "" : " (" + telefon + ")").append('\n');
        sb.append("Oluşturma      : ").append(olusturmaZamani.format(FORMAT)).append('\n');
        if (kapanisZamani != null) {
            sb.append("Kapanış        : ").append(kapanisZamani.format(FORMAT)).append('\n');
        }
        sb.append("Gerekli Ekipler: ").append(gerekliEkipler()).append('\n');
        sb.append("Açıklama       : ").append(aciklama == null ? "-" : aciklama).append('\n');
        return sb.toString();
    }

    // ------------------------------------------------------------------
    //  Getter / Setter (dogrulamali)
    // ------------------------------------------------------------------

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public OncelikSeviyesi getOncelik() {
        return oncelik;
    }

    public void setOncelik(OncelikSeviyesi oncelik) {
        this.oncelik = Objects.requireNonNull(oncelik, "Öncelik boş olamaz");
    }

    public Bolge getBolge() {
        return bolge;
    }

    public void setBolge(Bolge bolge) {
        this.bolge = bolge;
    }

    public String getAciklama() {
        return aciklama;
    }

    public void setAciklama(String aciklama) {
        this.aciklama = aciklama;
    }

    public String getIhbarEden() {
        return ihbarEden;
    }

    public void setIhbarEden(String ihbarEden) {
        this.ihbarEden = ihbarEden;
    }

    public String getTelefon() {
        return telefon;
    }

    public void setTelefon(String telefon) {
        this.telefon = telefon;
    }

    public int getEtkilenenKisi() {
        return etkilenenKisi;
    }

    public void setEtkilenenKisi(int etkilenenKisi) {
        if (etkilenenKisi < 0) {
            throw new IllegalArgumentException("Etkilenen kişi sayısı negatif olamaz");
        }
        this.etkilenenKisi = etkilenenKisi;
    }

    public OlayDurumu getDurum() {
        return durum;
    }

    public void setDurum(OlayDurumu durum) {
        this.durum = Objects.requireNonNull(durum);
    }

    public LocalDateTime getOlusturmaZamani() {
        return olusturmaZamani;
    }

    public void setOlusturmaZamani(LocalDateTime olusturmaZamani) {
        this.olusturmaZamani = olusturmaZamani;
    }

    public LocalDateTime getKapanisZamani() {
        return kapanisZamani;
    }

    public void setKapanisZamani(LocalDateTime kapanisZamani) {
        this.kapanisZamani = kapanisZamani;
    }

    public Integer getKaydedenId() {
        return kaydedenId;
    }

    public void setKaydedenId(Integer kaydedenId) {
        this.kaydedenId = kaydedenId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Olay)) return false;
        return id == ((Olay) o).id;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(id);
    }

    @Override
    public String toString() {
        return "#" + id + " " + getTur() + " - " + bolge + " (" + oncelik + ")";
    }
}
