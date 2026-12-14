package afet112.model.ekip;

import afet112.model.Bolge;
import afet112.model.EkipTuru;

/** Polis / trafik ekibi. */
public class PolisEkibi extends Ekip {

    public PolisEkibi(int id, String kod, Bolge merkezBolge) {
        super(id, kod, merkezBolge);
    }

    @Override
    public EkipTuru getTur() {
        return EkipTuru.POLIS;
    }

    @Override
    public double getHizKatsayisi() {
        return 1.4;
    }

    @Override
    public String getEkipmanBilgisi() {
        return "Telsiz, güvenlik şeridi, trafik konisi, ilk yardım çantası";
    }
}
