package afet112.model.olay;

import afet112.model.EkipTuru;
import afet112.model.OlayTuru;

import java.util.ArrayList;
import java.util.List;

/** Deprem / bina cokmesi olayi. En cok ekip gerektiren olay turudur. */
public class DepremOlayi extends Olay {

    @Override
    public OlayTuru getTur() {
        return OlayTuru.DEPREM;
    }

    @Override
    public List<EkipTuru> gerekliEkipler() {
        List<EkipTuru> liste = new ArrayList<>();
        liste.add(EkipTuru.ARAMA_KURTARMA);
        liste.add(EkipTuru.AMBULANS);
        liste.add(EkipTuru.ITFAIYE);
        if (kritikMi()) {
            liste.add(EkipTuru.UMKE);
            liste.add(EkipTuru.LOJISTIK_TIR);
            liste.add(EkipTuru.HELIKOPTER);
            liste.add(EkipTuru.POLIS);
            liste.add(EkipTuru.KESIF_IHA);
        }
        if (!kritikMi() && getEtkilenenKisi() > 14) {
            liste.add(EkipTuru.LOJISTIK_TIR);
        }
        return liste;
    }

    @Override
    protected int temelMudahaleSuresiSn() {
        return 5;
    }

    @Override
    public String getGuvenlikTalimati() {
        return "• Asansör kullanmamasını, merdivenle tahliye olmasını söyleyin.\n"
             + "• Hasarlı binalara tekrar girmemesini isteyin.\n"
             + "• Doğalgaz ve elektriği kapatmasını hatırlatın.\n"
             + "• Enkaz altında ses duyuluyorsa yerini net tarif etmesini isteyin.";
    }
}
