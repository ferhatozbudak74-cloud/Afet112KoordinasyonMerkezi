package afet112.model.olay;

import afet112.model.OlayTuru;

/** Factory deseni: olay turune gore dogru alt sinifi uretir. */
public final class OlayFabrikasi {

    private OlayFabrikasi() {
    }

    public static Olay olustur(OlayTuru tur) {
        return switch (tur) {
            case DEPREM -> new DepremOlayi();
            case YANGIN -> new YanginOlayi();
            case TRAFIK_KAZASI -> new TrafikKazasiOlayi();
            case SEL -> new SelOlayi();
            case SAGLIK -> new SaglikOlayi();
            case TSUNAMI -> new TsunamiOlayi();
            case ORMAN_YANGINI -> new OrmanYanginiOlayi();
            case KBRN_DENIZ_KAZASI -> new KbrnDenizKazasiOlayi();
        };
    }
}
