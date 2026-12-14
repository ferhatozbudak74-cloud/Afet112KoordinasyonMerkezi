package afet112.model;

/** Bir ekipte gorev yapan personel. */
public class Personel {

    private int id;
    private String adSoyad;
    private String unvan;
    private String telefon;
    private Integer ekipId;      // null olabilir (ekibe atanmamis)
    private String ekipKodu;     // sadece goruntuleme icin (JOIN ile gelir)

    public Personel() {
    }

    public Personel(int id, String adSoyad, String unvan, String telefon, Integer ekipId) {
        this.id = id;
        this.adSoyad = adSoyad;
        this.unvan = unvan;
        this.telefon = telefon;
        this.ekipId = ekipId;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getAdSoyad() {
        return adSoyad;
    }

    public void setAdSoyad(String adSoyad) {
        this.adSoyad = adSoyad;
    }

    public String getUnvan() {
        return unvan;
    }

    public void setUnvan(String unvan) {
        this.unvan = unvan;
    }

    public String getTelefon() {
        return telefon;
    }

    public void setTelefon(String telefon) {
        this.telefon = telefon;
    }

    public Integer getEkipId() {
        return ekipId;
    }

    public void setEkipId(Integer ekipId) {
        this.ekipId = ekipId;
    }

    public String getEkipKodu() {
        return ekipKodu;
    }

    public void setEkipKodu(String ekipKodu) {
        this.ekipKodu = ekipKodu;
    }

    @Override
    public String toString() {
        return adSoyad + " - " + unvan;
    }
}
