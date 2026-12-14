package afet112.model;

/** Sistemin destekledigi olay (ihbar) turleri. */
public enum OlayTuru {

    DEPREM("Deprem"),
    YANGIN("Yangın"),
    TRAFIK_KAZASI("Trafik Kazası"),
    SEL("Sel / Su Baskını"),
    SAGLIK("Acil Sağlık"),
    TSUNAMI("Tsunami"),
    ORMAN_YANGINI("Orman Yangını"),
    KBRN_DENIZ_KAZASI("KBRN / Deniz Kazası");

    private final String etiket;

    OlayTuru(String etiket) {
        this.etiket = etiket;
    }

    public String getEtiket() {
        return etiket;
    }

    @Override
    public String toString() {
        return etiket;
    }
}
