package afet112.model.olay;

import afet112.model.EkipTuru;
import afet112.model.OlayTuru;

import java.util.ArrayList;
import java.util.List;

/**
 * Marmara kiyi seridi tsunami olayi. Sahil Guvenlik botlari, Su Alti / Dalgic,
 * Helikopter ve Afet Lojistik birimleriyle koordineli kiyi tahliyesi gerektirir.
 */
public class TsunamiOlayi extends Olay {

    @Override
    public OlayTuru getTur() {
        return OlayTuru.TSUNAMI;
    }

    @Override
    public List<EkipTuru> gerekliEkipler() {
        List<EkipTuru> liste = new ArrayList<>();
        liste.add(EkipTuru.SAHIL_GUVENLIK);
        liste.add(EkipTuru.SU_ALTI_KURTARMA);
        liste.add(EkipTuru.AMBULANS);
        if (kritikMi()) {
            liste.add(EkipTuru.HELIKOPTER);
            liste.add(EkipTuru.ARAMA_KURTARMA);
            liste.add(EkipTuru.POLIS);
        }
        return liste;
    }

    @Override
    protected int temelMudahaleSuresiSn() {
        return 5;
    }

    @Override
    public String getGuvenlikTalimati() {
        return "• Derhal kıyı şeridinden uzaklaşıp en az 15-20 m yüksekliğe veya iç kesimlere çıkın.\n"
             + "• Ani deniz çekilmesi tsunami habercisidir; sahile inmeyin, araçla kaçmaya çalışmayın.\n"
             + "• Art arda gelen dalgalar ilkinden büyük olabilir; resmi anons olmadan dönmeyin.\n"
             + "• Sahil Güvenlik botları ve su altı kurtarma ekipleri kıyı tahliyesi için sevk edilmiştir.";
    }
}
