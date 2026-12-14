package afet112.model.ekip;

import afet112.model.Bolge;
import afet112.model.EkipTuru;

/** 112 Acil Saglik ambulans ekibi. */
public class AmbulansEkibi extends Ekip {

    private static final int HASTA_KAPASITESI = 2;

    public AmbulansEkibi(int id, String kod, Bolge merkezBolge) {
        super(id, kod, merkezBolge);
    }

    @Override
    public EkipTuru getTur() {
        return EkipTuru.AMBULANS;
    }

    @Override
    public double getHizKatsayisi() {
        return 1.3;
    }

    @Override
    public String getEkipmanBilgisi() {
        return "Defibrilatör, sedye, oksijen tüpü, ilk yardım seti";
    }

    @Override
    protected String ekBilgi() {
        return "Hasta Kap.  : " + HASTA_KAPASITESI + " hasta";
    }

    @Override
    public boolean hastaNakliYaparMi() {
        return true;
    }

    @Override
    public int getHastaKapasitesi() {
        return HASTA_KAPASITESI;
    }
}
