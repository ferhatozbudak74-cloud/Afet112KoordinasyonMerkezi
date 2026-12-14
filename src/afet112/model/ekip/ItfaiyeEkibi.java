package afet112.model.ekip;

import afet112.model.Bolge;
import afet112.model.EkipTuru;

/** Itfaiye ekibi. */
public class ItfaiyeEkibi extends Ekip {

    private static final int SU_KAPASITESI_LITRE = 5000;

    public ItfaiyeEkibi(int id, String kod, Bolge merkezBolge) {
        super(id, kod, merkezBolge);
    }

    @Override
    public EkipTuru getTur() {
        return EkipTuru.ITFAIYE;
    }

    @Override
    public double getHizKatsayisi() {
        return 1.0;
    }

    @Override
    public String getEkipmanBilgisi() {
        return "Merdivenli araç, yangın hortumu, solunum cihazı";
    }

    @Override
    protected String ekBilgi() {
        return "Su Tankı    : " + SU_KAPASITESI_LITRE + " litre";
    }

    public int getSuKapasitesiLitre() {
        return SU_KAPASITESI_LITRE;
    }
}
