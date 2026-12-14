package afet112.model.ekip;

import afet112.model.Bolge;
import afet112.model.EkipTuru;

/** AFAD / AKUT arama kurtarma ekibi. */
public class AramaKurtarmaEkibi extends Ekip {

    public AramaKurtarmaEkibi(int id, String kod, Bolge merkezBolge) {
        super(id, kod, merkezBolge);
    }

    @Override
    public EkipTuru getTur() {
        return EkipTuru.ARAMA_KURTARMA;
    }

    @Override
    public double getHizKatsayisi() {
        return 0.9; // agir ekipman tasidigi icin daha yavas
    }

    @Override
    public String getEkipmanBilgisi() {
        return "Termal kamera, hidrolik kesici, akustik dinleme cihazı, arama köpeği";
    }

    @Override
    protected String ekBilgi() {
        return "Uzmanlık    : Enkaz altı arama, su baskını tahliyesi";
    }
}
