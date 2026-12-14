package afet112.model.ekip;

import afet112.model.Bolge;
import afet112.model.EkipDurumu;
import afet112.model.EkipTuru;
import afet112.model.Raporlanabilir;
import afet112.model.Yonlendirilebilir;
import afet112.model.olay.Olay;

import java.util.Objects;

/**
 * Tum ekip turlerinin ortak atasi (abstract class).
 * Durum makinesi (state machine) mantigi burada, ture ozgu davranislar alt siniflarda.
 */
public abstract class Ekip implements Yonlendirilebilir, Raporlanabilir {

    private int id;
    private String kod;
    private Bolge merkezBolge;
    private Bolge konumBolge;
    private EkipDurumu durum = EkipDurumu.MUSAIT;
    private int personelSayisi;

    protected Ekip(int id, String kod, Bolge merkezBolge) {
        this.id = id;
        this.kod = kod;
        this.merkezBolge = Objects.requireNonNull(merkezBolge, "Merkez bölge boş olamaz");
        this.konumBolge = merkezBolge;
    }

    // ------------------------------------------------------------------
    //  Alt siniflarin doldurmasi gereken (polimorfik) metotlar
    // ------------------------------------------------------------------

    /** Ekibin turu. */
    public abstract EkipTuru getTur();

    /** Simulasyondaki hiz katsayisi (km / saniye). Ambulans ve polis daha hizlidir. */
    public abstract double getHizKatsayisi();

    /** Ekipte bulunan temel ekipman listesi. */
    public abstract String getEkipmanBilgisi();

    /** Alt siniflar rapora ozel bilgi ekleyebilir (hook method). */
    protected String ekBilgi() {
        return "";
    }

    /** Bu ekip turu yaralilari hastaneye nakleder mi? (Ambulans ve Helikopter true doner - polimorfizm). */
    public boolean hastaNakliYaparMi() {
        return false;
    }

    /** Ayni seferde nakledebilecegi maksimum yarali sayisi. */
    public int getHastaKapasitesi() {
        return 0;
    }

    /** Hava araci mi? True ise kapali yol/kopruleri asarak kus ucusu ucar. */
    public boolean havaAraciMi() {
        return false;
    }

    /** Deniz araci mi? True ise deniz/bogaz koridorundan kapali kara yollarindan bagimsiz ulasir. */
    public boolean denizAraciMi() {
        return false;
    }

    /** Kara yollarindan ve kapali koprulerden bagimsiz ulasabilen birim mi? (Helikopter veya Sahil Guvenlik). */
    public boolean karayolundanBagimsizMi() {
        return havaAraciMi() || denizAraciMi();
    }

    /** Kapali yol/kopru enkazini temizleyip trafige acabilir mi? */
    public boolean yolAcabilirMi() {
        return false;
    }

    /** Mudahaleyi tamamladiginda telsize dusulecek ture ozgu ozel mesaj (yoksa null). */
    public String mudahaleBitisMesaji(Olay olay) {
        return null;
    }

    // ------------------------------------------------------------------
    //  Yonlendirilebilir arayuzu - durum gecisleri
    // ------------------------------------------------------------------

    @Override
    public boolean musaitMi() {
        return durum == EkipDurumu.MUSAIT;
    }

    @Override
    public void goreveAta(Olay olay) {
        if (!musaitMi()) {
            throw new IllegalStateException(kod + " müsait değil (durum: " + durum + ")");
        }
        durum = EkipDurumu.GOREVE_GIDIYOR;
    }

    /** Kapali yol/enkaz acma gibi olay-disi saha gorevleri icin durum gecisi. */
    public void yolGorevineCik() {
        if (!musaitMi()) {
            throw new IllegalStateException(kod + " müsait değil (durum: " + durum + ")");
        }
        durum = EkipDurumu.GOREVE_GIDIYOR;
    }

    @Override
    public void olayYerineVar() {
        durumKontrol(EkipDurumu.GOREVE_GIDIYOR);
        durum = EkipDurumu.OLAY_YERINDE;
    }

    public void hastaneyeNaklet() {
        durumKontrol(EkipDurumu.OLAY_YERINDE);
        durum = EkipDurumu.HASTANEYE_NAKL;
    }

    @Override
    public void gorevBitir() {
        if (durum != EkipDurumu.OLAY_YERINDE && durum != EkipDurumu.HASTANEYE_NAKL) {
            throw new IllegalStateException(
                    kod + " için geçersiz durum geçişi. Beklenen: OLAY_YERINDE/HASTANEYE_NAKL, mevcut: " + durum);
        }
        durum = EkipDurumu.DONUYOR;
    }

    @Override
    public void merkezeDon() {
        durumKontrol(EkipDurumu.DONUYOR);
        durum = EkipDurumu.MUSAIT;
        konumBolge = merkezBolge;
    }

    public void bakimaAl() {
        if (!musaitMi()) {
            throw new IllegalStateException("Sadece müsait ekipler bakıma alınabilir.");
        }
        durum = EkipDurumu.BAKIMDA;
    }

    public void bakimdanCikar() {
        durumKontrol(EkipDurumu.BAKIMDA);
        durum = EkipDurumu.MUSAIT;
    }

    private void durumKontrol(EkipDurumu beklenen) {
        if (durum != beklenen) {
            throw new IllegalStateException(
                    kod + " için geçersiz durum geçişi. Beklenen: " + beklenen + ", mevcut: " + durum);
        }
    }

    // ------------------------------------------------------------------
    //  Raporlanabilir
    // ------------------------------------------------------------------

    @Override
    public String raporOlustur() {
        StringBuilder sb = new StringBuilder();
        sb.append("Ekip Kodu   : ").append(kod).append('\n');
        sb.append("Tür         : ").append(getTur()).append('\n');
        sb.append("Merkez      : ").append(merkezBolge).append('\n');
        sb.append("Konum       : ").append(konumBolge).append('\n');
        sb.append("Durum       : ").append(durum).append('\n');
        sb.append("Personel    : ").append(personelSayisi).append(" kişi\n");
        sb.append("Ekipman     : ").append(getEkipmanBilgisi()).append('\n');
        String ek = ekBilgi();
        if (!ek.isEmpty()) {
            sb.append(ek).append('\n');
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------
    //  Getter / Setter
    // ------------------------------------------------------------------

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getKod() {
        return kod;
    }

    public void setKod(String kod) {
        this.kod = kod;
    }

    public Bolge getMerkezBolge() {
        return merkezBolge;
    }

    public void setMerkezBolge(Bolge merkezBolge) {
        this.merkezBolge = Objects.requireNonNull(merkezBolge);
    }

    public Bolge getKonumBolge() {
        return konumBolge;
    }

    public void setKonumBolge(Bolge konumBolge) {
        this.konumBolge = Objects.requireNonNull(konumBolge);
    }

    public EkipDurumu getDurum() {
        return durum;
    }

    /** Veritabanindan yuklerken kullanilir. Is mantigi icin durum gecis metotlarini kullanin. */
    public void setDurum(EkipDurumu durum) {
        this.durum = Objects.requireNonNull(durum);
    }

    public int getPersonelSayisi() {
        return personelSayisi;
    }

    public void setPersonelSayisi(int personelSayisi) {
        this.personelSayisi = personelSayisi;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Ekip)) return false;
        return id == ((Ekip) o).id;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(id);
    }

    @Override
    public String toString() {
        return kod + " (" + getTur() + ")";
    }
}
