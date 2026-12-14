package afet112.model.ekip;

import afet112.model.Bolge;
import afet112.model.EkipTuru;
import afet112.model.olay.Olay;

/** BEDAŞ / AYEDAŞ / İGDAŞ / Turkcell acil enerji, gaz vanası ve mobil baz istasyonu ekibi. */
public class EnerjiAltyapiEkibi extends Ekip {

    public EnerjiAltyapiEkibi(int id, String kod, Bolge merkezBolge) {
        super(id, kod, merkezBolge);
    }

    @Override
    public EkipTuru getTur() {
        return EkipTuru.ENERJI_ALTYAPI;
    }

    @Override
    public double getHizKatsayisi() {
        return 1.15;
    }

    @Override
    public String getEkipmanBilgisi() {
        return "Mobil trafo jeneratörü, İGDAŞ gaz kesme kiti, taşınabilir 4.5G baz istasyonu";
    }

    @Override
    protected String ekBilgi() {
        return "Görev Tipi : Elektrik / Doğalgaz / GSM Acil Onarım";
    }

    @Override
    public String mudahaleBitisMesaji(Olay olay) {
        return String.format("[ALTYAPI ONARIM] %s, %s bölgesinde enerji, doğalgaz ve GSM şebekesini stabilize etti.",
                getKod(), olay.getBolge());
    }
}
