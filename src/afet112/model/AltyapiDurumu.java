package afet112.model;

/**
 * Bir ilcenin anlik enerji, dogalgaz ve GSM iletisim altyapi durumunu tutar.
 * Buyuk depremlerde kesinti veya gaz kacagi olusabilir ve operator tarafindan
 * uzaktan vana kapatma / altyapi ekibi sevki ile onarilabilir.
 */
public class AltyapiDurumu {

    private final int bolgeId;
    private boolean elektrikKesik;
    private boolean dogalgazKacagi;
    private boolean dogalgazVanasiKapali;
    private boolean gsmAriza;
    private String sonOlayMesaji = "Normal şebeke";

    public AltyapiDurumu(int bolgeId) {
        this.bolgeId = bolgeId;
    }

    public int getBolgeId() {
        return bolgeId;
    }

    public boolean isElektrikKesik() {
        return elektrikKesik;
    }

    public void setElektrikKesik(boolean elektrikKesik) {
        this.elektrikKesik = elektrikKesik;
    }

    public boolean isDogalgazKacagi() {
        return dogalgazKacagi;
    }

    public void setDogalgazKacagi(boolean dogalgazKacagi) {
        this.dogalgazKacagi = dogalgazKacagi;
    }

    public boolean isDogalgazVanasiKapali() {
        return dogalgazVanasiKapali;
    }

    public void setDogalgazVanasiKapali(boolean dogalgazVanasiKapali) {
        this.dogalgazVanasiKapali = dogalgazVanasiKapali;
    }

    public boolean isGsmAriza() {
        return gsmAriza;
    }

    public void setGsmAriza(boolean gsmAriza) {
        this.gsmAriza = gsmAriza;
    }

    public String getSonOlayMesaji() {
        return sonOlayMesaji;
    }

    public void setSonOlayMesaji(String sonOlayMesaji) {
        this.sonOlayMesaji = sonOlayMesaji;
    }

    public boolean herhangiArizaVarMi() {
        return elektrikKesik || (dogalgazKacagi && !dogalgazVanasiKapali) || gsmAriza;
    }

    public void sifirla() {
        elektrikKesik = false;
        dogalgazKacagi = false;
        dogalgazVanasiKapali = false;
        gsmAriza = false;
        sonOlayMesaji = "Normal şebeke";
    }
}
