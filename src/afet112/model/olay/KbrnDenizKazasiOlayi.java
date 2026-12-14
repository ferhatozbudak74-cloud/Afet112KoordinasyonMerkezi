package afet112.model.olay;

import afet112.model.EkipTuru;
import afet112.model.OlayTuru;

import java.util.ArrayList;
import java.util.List;

/**
 * Istanbul Bogazi gemi carpismasi ve KBRN (kimyasal/petrol) sizintisi olayi.
 * KBRN Hazmat ekibi, Sahil Guvenlik botu, Su Alti, Itfaiye ve Kesif IHA ile
 * deniz bariyeri + kimyasal izolasyon + tahliye koordinasyonu gerektirir.
 */
public class KbrnDenizKazasiOlayi extends Olay {

    @Override
    public OlayTuru getTur() {
        return OlayTuru.KBRN_DENIZ_KAZASI;
    }

    @Override
    public List<EkipTuru> gerekliEkipler() {
        List<EkipTuru> liste = new ArrayList<>();
        liste.add(EkipTuru.KBRN);
        liste.add(EkipTuru.SAHIL_GUVENLIK);
        liste.add(EkipTuru.ITFAIYE);
        liste.add(EkipTuru.AMBULANS);
        if (kritikMi() || getEtkilenenKisi() > 10) {
            liste.add(EkipTuru.SU_ALTI_KURTARMA);
            liste.add(EkipTuru.KESIF_IHA);
            liste.add(EkipTuru.POLIS);
        }
        return liste;
    }

    @Override
    protected int temelMudahaleSuresiSn() {
        return 7;
    }

    @Override
    public String getGuvenlikTalimati() {
        return "• Kıyı şeridinde rüzgar altı bölgede pencereleri kapatın ve klimaları durdurun.\n"
             + "• Kimyasal/petrol sızıntısı nedeniyle sahil yürüyüş yolları ve iskeleleri boşaltın.\n"
             + "• Boğaz geçiş trafiği durduruldu; Sahil Güvenlik ve KBRN ekipleri bariyer seriyor.\n"
             + "• Solunum güçlüğü veya göz yanması yaşayanları açık rüzgar üstü alana tahliye edin.";
    }
}
