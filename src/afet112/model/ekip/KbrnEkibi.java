package afet112.model.ekip;

import afet112.model.Bolge;
import afet112.model.EkipTuru;
import afet112.model.olay.Olay;

/**
 * AFAD KBRN (Kimyasal, Biyolojik, Radyolojik, Nukleer) ve Deniz Kirliligi Mudehale Ekibi.
 */
public class KbrnEkibi extends Ekip {

    public KbrnEkibi(int id, String kod, Bolge merkezBolge) {
        super(id, kod, merkezBolge);
    }

    @Override
    public EkipTuru getTur() {
        return EkipTuru.KBRN;
    }

    @Override
    public double getHizKatsayisi() {
        return 1.05;
    }

    @Override
    public String getEkipmanBilgisi() {
        return "A-seviye gaz sızdırmaz kıyafet, spektrometre, dekontaminasyon duşu, deniz yağı bariyer & skimmer seti";
    }

    @Override
    protected String ekBilgi() {
        return "Uzmanlık    : Kimyasal Sızıntı İzolasyonu & Dekontaminasyon";
    }

    @Override
    public String mudahaleBitisMesaji(Olay olay) {
        return String.format("[KBRN HAZMAT] %s, %s bölgesinde kimyasal sızıntıyı nötralize edip emniyet çemberini doğruladı.",
                getKod(), olay.getBolge());
    }
}
