package afet112.exception;

import afet112.model.EkipTuru;
import afet112.model.olay.Olay;

import java.util.List;

/** Bir olay icin hic musait ekip bulunamadiginda firlatilir. Olay kuyrukta bekletilir. */
public class MusaitEkipYokException extends Exception {

    private final transient Olay olay;
    private final List<EkipTuru> eksikTurler;

    public MusaitEkipYokException(Olay olay, List<EkipTuru> eksikTurler) {
        super("Olay #" + olay.getId() + " için müsait ekip bulunamadı. Eksik: " + eksikTurler);
        this.olay = olay;
        this.eksikTurler = List.copyOf(eksikTurler);
    }

    public Olay getOlay() {
        return olay;
    }

    public List<EkipTuru> getEksikTurler() {
        return eksikTurler;
    }
}
