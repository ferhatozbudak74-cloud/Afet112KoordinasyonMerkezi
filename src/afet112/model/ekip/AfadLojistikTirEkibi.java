package afet112.model.ekip;

import afet112.model.Bolge;
import afet112.model.EkipTuru;
import afet112.model.olay.Olay;

/**
 * AFAD Mobil Afet Lojistik TIR'i: buyuk depremlerde ve sellerde barinma,
 * enerji, isinma ve gida destegi saglar.
 */
public class AfadLojistikTirEkibi extends Ekip {

    public AfadLojistikTirEkibi(int id, String kod, Bolge merkezBolge) {
        super(id, kod, merkezBolge);
    }

    @Override
    public EkipTuru getTur() {
        return EkipTuru.LOJISTIK_TIR;
    }

    @Override
    public double getHizKatsayisi() {
        return 0.7;
    }

    @Override
    public String getEkipmanBilgisi() {
        return "50 afet çadırı, 250 battaniye, mobil jeneratör, uydu telefonu, kumanya";
    }

    @Override
    protected String ekBilgi() {
        return "Lojistik Kap.: 250 kişilik barınma ve iaşe desteği";
    }

    @Override
    public String mudahaleBitisMesaji(Olay olay) {
        return String.format("[LOJİSTİK] %s, %s bölgesinde 50 çadır, 250 battaniye ve mobil jeneratör kurulumunu tamamladı.",
                getKod(), olay.getBolge());
    }
}
