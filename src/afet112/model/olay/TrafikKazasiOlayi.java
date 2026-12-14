package afet112.model.olay;

import afet112.model.EkipTuru;
import afet112.model.OlayTuru;

import java.util.ArrayList;
import java.util.List;

/** Trafik kazasi olayi. */
public class TrafikKazasiOlayi extends Olay {

    @Override
    public OlayTuru getTur() {
        return OlayTuru.TRAFIK_KAZASI;
    }

    @Override
    public List<EkipTuru> gerekliEkipler() {
        List<EkipTuru> liste = new ArrayList<>();
        liste.add(EkipTuru.POLIS);
        if (getEtkilenenKisi() > 0 || kritikMi()) {
            liste.add(EkipTuru.AMBULANS);
        }
        if (getEtkilenenKisi() > 3) {
            liste.add(EkipTuru.AMBULANS);
        }
        if (kritikMi()) {
            liste.add(EkipTuru.ITFAIYE); // arac icinde sikisma
        }
        return liste;
    }

    @Override
    protected int temelMudahaleSuresiSn() {
        return 6;
    }

    @Override
    public String getGuvenlikTalimati() {
        return "• Yaralıları hareket ettirmemesini söyleyin (omurga yaralanması riski).\n"
             + "• Dörtlü flaşörleri yakıp reflektör koymasını isteyin.\n"
             + "• Yakıt sızıntısı varsa sigara/ateş yakılmamasını hatırlatın.";
    }
}
