package afet112.model.olay;

import afet112.model.EkipTuru;
import afet112.model.OlayTuru;
import afet112.model.YanginSebebi;

import java.util.ArrayList;
import java.util.List;

/**
 * Orman yangini olayi. Cikis sebebine (kundaklama, mangal, cam sise, yildirim vb.) gore
 * gerekli ekipler (Yangin Ucagi, Orman Arazozu, Itfaiye ve kundaklamada Polis) dinamik secilir.
 */
public class OrmanYanginiOlayi extends Olay {

    private YanginSebebi sebep;

    public YanginSebebi getSebep() {
        return sebep != null ? sebep : YanginSebebi.tespitEt(getAciklama());
    }

    public void setSebep(YanginSebebi sebep) {
        this.sebep = sebep;
    }

    @Override
    public OlayTuru getTur() {
        return OlayTuru.ORMAN_YANGINI;
    }

    @Override
    public List<EkipTuru> gerekliEkipler() {
        YanginSebebi aktifSebep = getSebep();
        List<EkipTuru> liste = new ArrayList<>();
        liste.add(EkipTuru.YANGIN_UCAGI);
        liste.add(EkipTuru.ORMAN_ARAZOZU);
        liste.add(EkipTuru.ITFAIYE);

        if (kritikMi() || aktifSebep == YanginSebebi.YILDIRIM) {
            liste.add(EkipTuru.YANGIN_UCAGI);
            liste.add(EkipTuru.AMBULANS);
            liste.add(EkipTuru.KESIF_IHA);
        }
        if (aktifSebep.isPolisGerekli() || kritikMi()) {
            liste.add(EkipTuru.POLIS);
        }
        if (getEtkilenenKisi() > 5) {
            liste.add(EkipTuru.ORMAN_ARAZOZU);
        }
        return liste;
    }

    @Override
    protected int temelMudahaleSuresiSn() {
        return 7;
    }

    @Override
    public String getGuvenlikTalimati() {
        YanginSebebi s = getSebep();
        String ekNot = s.isPolisGerekli()
                ? "• KUNDAKLAMA ŞÜPHESİ: Şüpheli kişi/araç bilgisini ve başlangıç noktasını bozmadan Polis ekiplerine aktarın.\n"
                : "• Bölgeye sivil araç ve piknikçilerin girişini durdurun; arazöz geçiş şeritlerini açık tutun.\n";
        return String.format("• Çıkış Sebebi: %s — %s\n", s.getEtiket(), s.getKisaAciklama())
             + "• Rüzgar yönünün TERSİNE doğru açık ve ormansız alana tahliye isteyin.\n"
             + "• Yangın uçakları sortideyken su boşaltma hattının altından uzak durulmasını söyleyin.\n"
             + ekNot;
    }
}
