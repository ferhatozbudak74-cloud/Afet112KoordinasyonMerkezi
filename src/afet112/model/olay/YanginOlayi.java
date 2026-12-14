package afet112.model.olay;

import afet112.model.EkipTuru;
import afet112.model.OlayTuru;
import afet112.model.OncelikSeviyesi;

import java.util.ArrayList;
import java.util.List;

/** Yangin olayi. */
public class YanginOlayi extends Olay {

    @Override
    public OlayTuru getTur() {
        return OlayTuru.YANGIN;
    }

    @Override
    public List<EkipTuru> gerekliEkipler() {
        List<EkipTuru> liste = new ArrayList<>();
        liste.add(EkipTuru.ITFAIYE);
        liste.add(EkipTuru.AMBULANS);
        if (getOncelik() == OncelikSeviyesi.YUKSEK || kritikMi()) {
            liste.add(EkipTuru.ITFAIYE);
        }
        if (kritikMi()) {
            liste.add(EkipTuru.POLIS);
        }
        return liste;
    }

    @Override
    protected int temelMudahaleSuresiSn() {
        return 4;
    }

    @Override
    public String getGuvenlikTalimati() {
        return "• Binayı derhal terk etmesini, asansör kullanmamasını söyleyin.\n"
             + "• Duman varsa ağzını ıslak bezle kapatıp eğilerek ilerlemesini isteyin.\n"
             + "• Kapı kolu sıcaksa kapıyı açmamasını söyleyin.\n"
             + "• Mahsur kalan kişi olup olmadığını sorun.";
    }
}
