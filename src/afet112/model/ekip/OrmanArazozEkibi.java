package afet112.model.ekip;

import afet112.model.Bolge;
import afet112.model.EkipTuru;
import afet112.model.olay.Olay;

/**
 * OGM 4x4 Orman Arazozu: orman ici sarp patikalarda serit acma,
 * yuksek basincli su ve kopukle sogutma calismasi yuruten ozel arazi birimi.
 */
public class OrmanArazozEkibi extends Ekip {

    public OrmanArazozEkibi(int id, String kod, Bolge merkezBolge) {
        super(id, kod, merkezBolge);
    }

    @Override
    public EkipTuru getTur() {
        return EkipTuru.ORMAN_ARAZOZU;
    }

    @Override
    public double getHizKatsayisi() {
        return 1.25;
    }

    @Override
    public String getEkipmanBilgisi() {
        return "4.000 L yüksek basınçlı su tankı, 4x4 arazi şasisi, köpük monitörü, motorlu testere";
    }

    @Override
    protected String ekBilgi() {
        return "Uzmanlık    : OGM 4x4 orman içi müdahale, şerit açma ve soğutma";
    }

    @Override
    public String mudahaleBitisMesaji(Olay olay) {
        return String.format("[ORMAN ARAZÖZ] %s, %s orman hattında şerit açma ve soğutma çalışmasını tamamladı.",
                getKod(), olay.getBolge());
    }
}
