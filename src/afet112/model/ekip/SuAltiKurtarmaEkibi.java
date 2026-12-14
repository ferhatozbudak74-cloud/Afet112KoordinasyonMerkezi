package afet112.model.ekip;

import afet112.model.Bolge;
import afet112.model.EkipTuru;
import afet112.model.olay.Olay;

/**
 * Su Alti & Zodyak Kurtarma Dalgic Ekibi: tsunami dalgasi ve agir su baskini
 * sonrasinda sahilde mahsur kalanlari kurtarir ve sonar su alti taramasi yapar.
 */
public class SuAltiKurtarmaEkibi extends Ekip {

    public SuAltiKurtarmaEkibi(int id, String kod, Bolge merkezBolge) {
        super(id, kod, merkezBolge);
    }

    @Override
    public EkipTuru getTur() {
        return EkipTuru.SU_ALTI_KURTARMA;
    }

    @Override
    public double getHizKatsayisi() {
        return 1.1;
    }

    @Override
    public String getEkipmanBilgisi() {
        return "Zodyak şişme kurtarma botu, su altı dalış takımı, sonar tarama cihazı, su tahliye pompası";
    }

    @Override
    protected String ekBilgi() {
        return "Uzmanlık    : Tsunami, kıyı su baskını ve su altı arama-kurtarma";
    }

    @Override
    public String mudahaleBitisMesaji(Olay olay) {
        return String.format("[DALGIÇ] %s, %s sahilinde zodyak bot ve su altı taramasını tamamladı.",
                getKod(), olay.getBolge());
    }
}
