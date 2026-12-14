package afet112.model.ekip;

import afet112.model.Bolge;
import afet112.model.EkipTuru;
import afet112.model.olay.Olay;

/**
 * UMKE (Ulusal Medikal Kurtarma Ekibi): enkaz basinda sahra triyaji ve
 * ileri yasam destegi saglayan uzman medikal kurtarma birimi.
 */
public class UmkeEkibi extends Ekip {

    public UmkeEkibi(int id, String kod, Bolge merkezBolge) {
        super(id, kod, merkezBolge);
    }

    @Override
    public EkipTuru getTur() {
        return EkipTuru.UMKE;
    }

    @Override
    public double getHizKatsayisi() {
        return 1.2;
    }

    @Override
    public String getEkipmanBilgisi() {
        return "Sahra triyaj çadırı, ileri yaşam desteği (İYD), travma ve enkaz medikal kiti";
    }

    @Override
    protected String ekBilgi() {
        return "Görev Tipi  : Enkaz başı tıbbi kurtarma ve sahra triyajı";
    }

    @Override
    public String mudahaleBitisMesaji(Olay olay) {
        return String.format("[UMKE] %s, %s enkaz başında sahra triyaj çadırı ve tıbbi müdahaleyi tamamladı.",
                getKod(), olay.getBolge());
    }
}
