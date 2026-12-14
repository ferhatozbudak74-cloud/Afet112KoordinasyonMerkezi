package afet112.model.olay;

import afet112.model.EkipTuru;
import afet112.model.OlayTuru;

import java.util.ArrayList;
import java.util.List;

/** Acil saglik vakasi (kalp krizi, bayilma, yaralanma vb.). */
public class SaglikOlayi extends Olay {

    @Override
    public OlayTuru getTur() {
        return OlayTuru.SAGLIK;
    }

    @Override
    public List<EkipTuru> gerekliEkipler() {
        List<EkipTuru> liste = new ArrayList<>();
        liste.add(EkipTuru.AMBULANS);
        if (getEtkilenenKisi() > 2) {
            liste.add(EkipTuru.AMBULANS);
        }
        return liste;
    }

    @Override
    protected int temelMudahaleSuresiSn() {
        return 5;
    }

    @Override
    public String getGuvenlikTalimati() {
        return "• Hastanın bilinç ve solunum durumunu sorun.\n"
             + "• Solunum yoksa telefonda kalp masajı tarif edin (dakikada 100-120 bası).\n"
             + "• Hastaya yiyecek/içecek verilmemesini söyleyin.\n"
             + "• Kapının açık bırakılmasını ve bina önünde birinin beklemesini isteyin.";
    }
}
