package afet112.model.olay;

import afet112.model.EkipTuru;
import afet112.model.OlayTuru;

import java.util.ArrayList;
import java.util.List;

/** Sel / su baskini olayi. */
public class SelOlayi extends Olay {

    @Override
    public OlayTuru getTur() {
        return OlayTuru.SEL;
    }

    @Override
    public List<EkipTuru> gerekliEkipler() {
        List<EkipTuru> liste = new ArrayList<>();
        liste.add(EkipTuru.ARAMA_KURTARMA);
        liste.add(EkipTuru.ITFAIYE);
        if (getEtkilenenKisi() > 0) {
            liste.add(EkipTuru.AMBULANS);
        }
        if (kritikMi()) {
            liste.add(EkipTuru.POLIS);
            liste.add(EkipTuru.LOJISTIK_TIR);
            liste.add(EkipTuru.SU_ALTI_KURTARMA);
        }
        return liste;
    }

    @Override
    protected int temelMudahaleSuresiSn() {
        return 9;
    }

    @Override
    public String getGuvenlikTalimati() {
        return "• Yüksek bir kata veya çatıya çıkmasını söyleyin.\n"
             + "• Akan suya araçla veya yürüyerek girmemesini isteyin.\n"
             + "• Elektrik panosunu kapatmasını hatırlatın.";
    }
}
