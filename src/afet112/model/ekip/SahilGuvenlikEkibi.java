package afet112.model.ekip;

import afet112.model.Bolge;
import afet112.model.EkipTuru;
import afet112.model.olay.Olay;

/**
 * Sahil Guvenlik SAR Kurtarma Botu: tsunami ve deniz aciklarindaki acil durumlarda
 * kapali kara yollarindan etkilenmeden deniz koridoru uzerinden kiyiya ulasir.
 */
public class SahilGuvenlikEkibi extends Ekip {

    public SahilGuvenlikEkibi(int id, String kod, Bolge merkezBolge) {
        super(id, kod, merkezBolge);
    }

    @Override
    public EkipTuru getTur() {
        return EkipTuru.SAHIL_GUVENLIK;
    }

    @Override
    public double getHizKatsayisi() {
        return 1.9;
    }

    @Override
    public String getEkipmanBilgisi() {
        return "Yüksek hızlı SAR kurtarma botu, termal deniz radarı, can salı, su üstü kurtarma kiti";
    }

    @Override
    protected String ekBilgi() {
        return "Ulaşım Modu : Deniz koridoru (kapalı yol/köprüden bağımsız) | Kapasite: 20 kişi tahliye";
    }

    @Override
    public boolean denizAraciMi() {
        return true;
    }

    @Override
    public String mudahaleBitisMesaji(Olay olay) {
        return String.format("[SAHİL GÜVENLİK] %s, %s kıyı şeridinde denizden arama-kurtarma ve güvenli limana tahliyeyi tamamladı.",
                getKod(), olay.getBolge());
    }
}
