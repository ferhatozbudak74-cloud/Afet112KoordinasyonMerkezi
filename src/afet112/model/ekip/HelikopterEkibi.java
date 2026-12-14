package afet112.model.ekip;

import afet112.model.Bolge;
import afet112.model.EkipTuru;

/**
 * 112 Helikopter Ambulans ekibi: kapali yol ve koprulerden etkilenmeden
 * kus ucusu hava koridorundan ulasir ve agir yaralilari hastaneye nakleder.
 */
public class HelikopterEkibi extends Ekip {

    private static final int HASTA_KAPASITESI = 2;

    public HelikopterEkibi(int id, String kod, Bolge merkezBolge) {
        super(id, kod, merkezBolge);
    }

    @Override
    public EkipTuru getTur() {
        return EkipTuru.HELIKOPTER;
    }

    @Override
    public double getHizKatsayisi() {
        return 2.8;
    }

    @Override
    public String getEkipmanBilgisi() {
        return "Hava yoğun bakım ünitesi, ventilatör, defibrilatör, gece görüş sistemi";
    }

    @Override
    protected String ekBilgi() {
        return "Ulaşım Modu : Kuş uçuşu hava koridoru (kapalı köprüden bağımsız) | Kapasite: 2 hasta";
    }

    @Override
    public boolean havaAraciMi() {
        return true;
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
