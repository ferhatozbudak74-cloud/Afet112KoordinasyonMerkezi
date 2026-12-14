package afet112.model;

import java.time.LocalDateTime;

/** Bir ekibin bir olaya atanmasi kaydi. */
public class Gorevlendirme {

    private int id;
    private int olayId;
    private int ekipId;
    private String ekipKodu;
    private EkipTuru ekipTuru;
    private LocalDateTime atamaZamani;
    private LocalDateTime varisZamani;
    private LocalDateTime tamamlanmaZamani;
    private double mesafeKm;
    private Integer hastaneId;
    private String hastaneAdi;

    public Gorevlendirme() {
    }

    public Gorevlendirme(int id, int olayId, int ekipId, double mesafeKm) {
        this.id = id;
        this.olayId = olayId;
        this.ekipId = ekipId;
        this.mesafeKm = mesafeKm;
        this.atamaZamani = LocalDateTime.now();
    }

    /** Gorev henuz tamamlanmadiysa aktiftir. */
    public boolean aktifMi() {
        return tamamlanmaZamani == null;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getOlayId() {
        return olayId;
    }

    public void setOlayId(int olayId) {
        this.olayId = olayId;
    }

    public int getEkipId() {
        return ekipId;
    }

    public void setEkipId(int ekipId) {
        this.ekipId = ekipId;
    }

    public String getEkipKodu() {
        return ekipKodu;
    }

    public void setEkipKodu(String ekipKodu) {
        this.ekipKodu = ekipKodu;
    }

    public EkipTuru getEkipTuru() {
        return ekipTuru;
    }

    public void setEkipTuru(EkipTuru ekipTuru) {
        this.ekipTuru = ekipTuru;
    }

    public LocalDateTime getAtamaZamani() {
        return atamaZamani;
    }

    public void setAtamaZamani(LocalDateTime atamaZamani) {
        this.atamaZamani = atamaZamani;
    }

    public LocalDateTime getVarisZamani() {
        return varisZamani;
    }

    public void setVarisZamani(LocalDateTime varisZamani) {
        this.varisZamani = varisZamani;
    }

    public LocalDateTime getTamamlanmaZamani() {
        return tamamlanmaZamani;
    }

    public void setTamamlanmaZamani(LocalDateTime tamamlanmaZamani) {
        this.tamamlanmaZamani = tamamlanmaZamani;
    }

    public double getMesafeKm() {
        return mesafeKm;
    }

    public void setMesafeKm(double mesafeKm) {
        this.mesafeKm = mesafeKm;
    }

    public Integer getHastaneId() {
        return hastaneId;
    }

    public void setHastaneId(Integer hastaneId) {
        this.hastaneId = hastaneId;
    }

    public String getHastaneAdi() {
        return hastaneAdi;
    }

    public void setHastaneAdi(String hastaneAdi) {
        this.hastaneAdi = hastaneAdi;
    }
}
