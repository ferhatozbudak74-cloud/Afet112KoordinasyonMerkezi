package afet112.model.ekip;

import afet112.model.Bolge;
import afet112.model.EkipTuru;

/**
 * Agir Is Makinesi / Enkaz Kaldirma ve Yol Acma ekibi: deprem veya kaza sonucu
 * kapanan yol ve koprulere gonderilerek enkaz temizligi yapar ve yolu acar.
 */
public class IsMakinesiEkibi extends Ekip {

    public IsMakinesiEkibi(int id, String kod, Bolge merkezBolge) {
        super(id, kod, merkezBolge);
    }

    @Override
    public EkipTuru getTur() {
        return EkipTuru.IS_MAKINESI;
    }

    @Override
    public double getHizKatsayisi() {
        return 0.8;
    }

    @Override
    public String getEkipmanBilgisi() {
        return "Paletli ekskavatör, ağır mobil vinç, hidrolik kırıcı, enkaz kaldırma dozeri";
    }

    @Override
    protected String ekBilgi() {
        return "Özel Yetki  : Kapalı yol ve köprülerdeki enkazı temizleyerek trafiğe açabilir";
    }

    @Override
    public boolean yolAcabilirMi() {
        return true;
    }
}
