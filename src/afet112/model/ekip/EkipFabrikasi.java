package afet112.model.ekip;

import afet112.model.Bolge;
import afet112.model.EkipTuru;

/**
 * Factory (Fabrika) tasarim deseni: ture gore dogru alt sinifi uretir.
 * Kodun geri kalani somut siniflari bilmek zorunda kalmaz.
 */
public final class EkipFabrikasi {

    private EkipFabrikasi() {
    }

    public static Ekip olustur(EkipTuru tur, int id, String kod, Bolge merkezBolge) {
        return switch (tur) {
            case AMBULANS -> new AmbulansEkibi(id, kod, merkezBolge);
            case ITFAIYE -> new ItfaiyeEkibi(id, kod, merkezBolge);
            case ARAMA_KURTARMA -> new AramaKurtarmaEkibi(id, kod, merkezBolge);
            case POLIS -> new PolisEkibi(id, kod, merkezBolge);
            case LOJISTIK_TIR -> new AfadLojistikTirEkibi(id, kod, merkezBolge);
            case UMKE -> new UmkeEkibi(id, kod, merkezBolge);
            case HELIKOPTER -> new HelikopterEkibi(id, kod, merkezBolge);
            case IS_MAKINESI -> new IsMakinesiEkibi(id, kod, merkezBolge);
            case SAHIL_GUVENLIK -> new SahilGuvenlikEkibi(id, kod, merkezBolge);
            case SU_ALTI_KURTARMA -> new SuAltiKurtarmaEkibi(id, kod, merkezBolge);
            case YANGIN_UCAGI -> new YanginUcagiEkibi(id, kod, merkezBolge);
            case ORMAN_ARAZOZU -> new OrmanArazozEkibi(id, kod, merkezBolge);
            case KESIF_IHA -> new KesifIhaEkibi(id, kod, merkezBolge);
            case KBRN -> new KbrnEkibi(id, kod, merkezBolge);
            case ENERJI_ALTYAPI -> new EnerjiAltyapiEkibi(id, kod, merkezBolge);
        };
    }
}
