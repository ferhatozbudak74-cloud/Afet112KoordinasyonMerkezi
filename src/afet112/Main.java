package afet112;

import afet112.db.SemaGuncelleyici;
import afet112.db.VeritabaniBaglantisi;
import afet112.exception.VeritabaniException;
import afet112.gui.GirisEkrani;
import afet112.gui.Tema;
import afet112.service.UygulamaBaglami;

import javax.swing.SwingUtilities;

/**
 * 112 Afet Kriz Koordinasyon & Ekip Yonlendirme Merkezi - Baslangic noktasi.
 * Eclipse'te bu sinifa sag tiklayip "Run As -> Java Application" ile calistirin.
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        Tema.uygula();

        SwingUtilities.invokeLater(() -> {
            try {
                VeritabaniBaglantisi.getInstance().baglantiyiTestEt();
                SemaGuncelleyici.kontrolEtVeGuncelle();
                UygulamaBaglami baglam = new UygulamaBaglami();
                new GirisEkrani(baglam).setVisible(true);
            } catch (VeritabaniException ex) {
                Tema.hataGoster(null, ex.getMessage());
                System.exit(1);
            } catch (Exception ex) {
                Tema.hataGoster(null, "Başlatma hatası: " + ex.getMessage());
                ex.printStackTrace();
                System.exit(1);
            }
        });
    }
}
