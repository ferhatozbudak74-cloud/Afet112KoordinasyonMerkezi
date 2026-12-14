package afet112.model.ekip;

import afet112.model.Bolge;
import afet112.model.EkipTuru;
import afet112.model.olay.Olay;

/**
 * Otonom Kesif ve Termal Tarama IHA Ekibi (Bayraktar TB2 / FLIR):
 * Karayolu engellerinden bagimsiz yuksek irtifa hava koridorundan ucar,
 * enkaz altindaki canli isi imzalarini, yangin odaklarini ve KBRN yayilimini tespit eder.
 */
public class KesifIhaEkibi extends Ekip {

    public KesifIhaEkibi(int id, String kod, Bolge merkezBolge) {
        super(id, kod, merkezBolge);
    }

    @Override
    public EkipTuru getTur() {
        return EkipTuru.KESIF_IHA;
    }

    @Override
    public double getHizKatsayisi() {
        return 3.8;
    }

    @Override
    public boolean havaAraciMi() {
        return true;
    }

    @Override
    public String getEkipmanBilgisi() {
        return "FLIR termal kamera, SAR yer radarı, multispektral gaz algılayıcı, 4G/Uydu canlı röle";
    }

    @Override
    protected String ekBilgi() {
        return "Ulaşım Modu : Otonom hava koridoru | Termal canlı ısı & hasar haritalama";
    }

    @Override
    public String mudahaleBitisMesaji(Olay olay) {
        return String.format("[KEŞİF İHA] %s, %s üzerinde termal & optik keşif taramasını tamamlayıp koordinatları komuta merkezine aktardı.",
                getKod(), olay.getBolge());
    }
}
