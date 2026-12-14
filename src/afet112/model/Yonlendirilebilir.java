package afet112.model;

import afet112.model.olay.Olay;

/**
 * Bir olaya yonlendirilebilen (gorev verilebilen) birimlerin sozlesmesi.
 * Durum gecisleri: MUSAIT -> GOREVE_GIDIYOR -> OLAY_YERINDE -> DONUYOR -> MUSAIT
 */
public interface Yonlendirilebilir {

    boolean musaitMi();

    void goreveAta(Olay olay);

    void olayYerineVar();

    void gorevBitir();

    void merkezeDon();
}
