package afet112.model;

/** Bir ekibin anlik durumu. */
public enum EkipDurumu {

    MUSAIT("Müsait"),
    GOREVE_GIDIYOR("Göreve Gidiyor"),
    OLAY_YERINDE("Olay Yerinde"),
    HASTANEYE_NAKL("Hastaneye Nakil"),
    DONUYOR("Merkeze Dönüyor"),
    BAKIMDA("Bakımda");

    private final String etiket;

    EkipDurumu(String etiket) {
        this.etiket = etiket;
    }

    /** Ekip su an bir gorevle mesgul mu? */
    public boolean gorevdeMi() {
        return this == GOREVE_GIDIYOR || this == OLAY_YERINDE
                || this == HASTANEYE_NAKL || this == DONUYOR;
    }

    public String getEtiket() {
        return etiket;
    }

    @Override
    public String toString() {
        return etiket;
    }
}
