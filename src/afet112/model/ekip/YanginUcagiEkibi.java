package afet112.model.ekip;

import afet112.model.Bolge;
import afet112.model.EkipTuru;
import afet112.model.olay.Olay;

/**
 * OGM Amfibik Yangin Sondurme Ucagi (CL-415):
 * Karayollarindan ve kapali koprulerden bagimsiz hava koridorundan ucar,
 * orman yanginlarinin uzerinde sorti atarak havadan 6.000 L su ve geciktirici bosaltir.
 */
public class YanginUcagiEkibi extends Ekip {

    public YanginUcagiEkibi(int id, String kod, Bolge merkezBolge) {
        super(id, kod, merkezBolge);
    }

    @Override
    public EkipTuru getTur() {
        return EkipTuru.YANGIN_UCAGI;
    }

    @Override
    public double getHizKatsayisi() {
        return 3.4;
    }

    @Override
    public boolean havaAraciMi() {
        return true;
    }

    @Override
    public String getEkipmanBilgisi() {
        return "6.000 L amfibik su tankı (CL-415), köpük-geciktirici püskürtme, termal kamera";
    }

    @Override
    protected String ekBilgi() {
        return "Ulaşım Modu : Amfibik hava koridoru (köprü/yol engelinden bağımsız) | 6.000 L su";
    }

    @Override
    public String mudahaleBitisMesaji(Olay olay) {
        return String.format("[HAVA SÖNDÜRME] %s, %s orman yangınına 6.000 L su ve geciktirici sortisini tamamladı.",
                getKod(), olay.getBolge());
    }
}
