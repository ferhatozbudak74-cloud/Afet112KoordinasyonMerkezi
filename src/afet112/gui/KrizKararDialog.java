package afet112.gui;

import afet112.model.KrizKarari;
import afet112.model.OrtamKosulu;
import afet112.service.KrizKararServisi;
import afet112.service.UygulamaBaglami;
import afet112.util.SesUtil;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JTextArea;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;

/**
 * Canli tatbikat sirasinda kriz komutanina sunulan 2 secenekli (A/B) acil karar karti.
 */
public class KrizKararDialog extends JDialog {

    private final UygulamaBaglami baglam;
    private final KrizKarari karar;
    private final JProgressBar pbSure = new JProgressBar(0, 100);
    private final JLabel lblSayac = new JLabel();
    private Timer geriSayim;
    private double kalanSn;
    private char secilenSecenek = 0;

    public KrizKararDialog(JFrame sahip, UygulamaBaglami baglam, KrizKarari karar) {
        this(sahip, baglam, karar, true);
    }

    public KrizKararDialog(JFrame sahip, UygulamaBaglami baglam, KrizKarari karar, boolean zamanlayiciBaslat) {
        super(sahip, "Kriz Komutanı — Acil Karar Kartı", true);
        this.baglam = baglam;
        this.karar = karar;
        this.kalanSn = Math.max(8, karar.sureSn());

        setSize(620, 390);
        setLocationRelativeTo(sahip);
        setLayout(new BorderLayout(10, 10));
        getContentPane().setBackground(Tema.ARKA_PLAN);

        JPanel ust = new JPanel(new java.awt.GridLayout(2, 1, 0, 2));
        ust.setBackground(Tema.LACIVERT_KOYU);
        ust.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.KENARLIK),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));
        JLabel lUst = new JLabel(karar.baslik());
        lUst.setFont(Tema.ALT_BASLIK);
        lUst.setForeground(Tema.KEHRIBAR);
        JLabel lAlt = new JLabel("Canlı Saha Kararı — Doğrudan Operasyon Karnesi Puanını Etkiler");
        lAlt.setFont(Tema.KUCUK);
        lAlt.setForeground(Tema.METIN_IKINCIL);
        ust.add(lUst);
        ust.add(lAlt);
        add(ust, BorderLayout.NORTH);

        JPanel govde = new JPanel(new BorderLayout(10, 10));
        govde.setOpaque(false);
        govde.setBorder(BorderFactory.createEmptyBorder(10, 14, 14, 14));

        JTextArea txtDurum = new JTextArea(karar.durumOzeti());
        txtDurum.setEditable(false);
        txtDurum.setLineWrap(true);
        txtDurum.setWrapStyleWord(true);
        txtDurum.setFont(Tema.KALIN);
        txtDurum.setForeground(Tema.METIN);
        txtDurum.setBackground(Tema.KART);
        txtDurum.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Tema.KENARLIK, 1),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));
        govde.add(txtDurum, BorderLayout.NORTH);

        JPanel secenekler = new JPanel(new GridLayout(1, 2, 12, 0));
        secenekler.setOpaque(false);
        secenekler.add(secenekKarti('A', karar.secenekAEtiket(), karar.secenekAAciklama(), Tema.YESIL));
        secenekler.add(secenekKarti('B', karar.secenekBEtiket(), karar.secenekBAciklama(), Tema.TURUNCU));
        govde.add(secenekler, BorderLayout.CENTER);

        JPanel altSayac = new JPanel(new BorderLayout(8, 4));
        altSayac.setOpaque(false);
        lblSayac.setFont(Tema.KUCUK_KALIN);
        lblSayac.setForeground(Tema.KEHRIBAR);
        lblSayac.setText("Otomatik A seçimine kalan süre: " + (int) kalanSn + " sn");
        pbSure.setValue(100);
        pbSure.setPreferredSize(new Dimension(100, 10));
        pbSure.setForeground(Tema.KEHRIBAR);
        pbSure.setBackground(Tema.KART_YUZEY);
        altSayac.add(lblSayac, BorderLayout.NORTH);
        altSayac.add(pbSure, BorderLayout.CENTER);
        govde.add(altSayac, BorderLayout.SOUTH);

        add(govde, BorderLayout.CENTER);

        if (zamanlayiciBaslat) {
            geriSayim = new Timer(200, e -> {
                kalanSn -= 0.2;
                int yuzde = (int) Math.max(0, Math.min(100, (kalanSn / Math.max(1.0, karar.sureSn())) * 100));
                pbSure.setValue(yuzde);
                lblSayac.setText("Otomatik A seçimine kalan süre: " + Math.max(0, (int) Math.ceil(kalanSn)) + " sn");
                if (kalanSn <= 0) {
                    secimYap('A');
                }
            });
            geriSayim.start();
        }
    }

    private JPanel secenekKarti(char kod, String baslik, String aciklama, Color vurgu) {
        JPanel p = Tema.kartPanel(12);
        p.setLayout(new BorderLayout(8, 8));
        JLabel lBaslik = new JLabel("<html><body style='width:190px'>Seçenek " + kod + " • " + baslik + "</body></html>");
        lBaslik.setFont(Tema.KALIN);
        lBaslik.setForeground(vurgu);

        JTextArea lAcik = new JTextArea(aciklama);
        lAcik.setEditable(false);
        lAcik.setOpaque(false);
        lAcik.setLineWrap(true);
        lAcik.setWrapStyleWord(true);
        lAcik.setFont(Tema.KUCUK);
        lAcik.setForeground(Tema.METIN_IKINCIL);

        JButton btn = Tema.buton("Karar " + kod + "'yı Uygula", vurgu == Tema.YESIL ? Tema.TEAL_BUTON : Tema.TURUNCU, Color.WHITE);
        btn.addActionListener(e -> secimYap(kod));

        p.add(lBaslik, BorderLayout.NORTH);
        p.add(lAcik, BorderLayout.CENTER);
        p.add(btn, BorderLayout.SOUTH);
        return p;
    }

    private void secimYap(char secenek) {
        if (geriSayim != null) {
            geriSayim.stop();
        }
        secilenSecenek = secenek;
        KrizKararServisi.KararSonucu sonuc = baglam.getKrizKararServisi().kararVer(karar.id(), secenek);
        if (sonuc != null) {
            baglam.getSimulasyonServisi().gunluk(sonuc.ozetMesaj());
            if (KrizKararServisi.KARAR_DEPREM.equals(karar.id()) && secenek == 'A'
                    && baglam.getYonlendirmeServisi() != null) {
                baglam.getYonlendirmeServisi().ortamKosuluDegistir(OrtamKosulu.YOGUN_TRAFIK);
            } else if (KrizKararServisi.KARAR_DEPREM_JENERATOR.equals(karar.id()) && secenek == 'A') {
                baglam.getSimulasyonServisi().gunluk("[HASTANE JENERATÖR] Mobil enerji ünitesi kritik yoğun bakım servislerini besledi.");
            } else if (KrizKararServisi.KARAR_TSUNAMI.equals(karar.id())) {
                if (secenek == 'A' && baglam.getToplanmaAlaniServisi() != null && baglam.getBolgeDao() != null) {
                    var bolgeler = baglam.getBolgeDao().tumunuGetir();
                    if (!bolgeler.isEmpty()) {
                        baglam.getToplanmaAlaniServisi().vatandasTahliyeEt(bolgeler.get(0), 25);
                    }
                } else if (secenek == 'B' && baglam.getYonlendirmeServisi() != null) {
                    baglam.getYonlendirmeServisi().ortamKosuluDegistir(OrtamKosulu.YOGUN_TRAFIK);
                }
            } else if (KrizKararServisi.KARAR_ORMAN.equals(karar.id()) && secenek == 'A'
                    && baglam.getYonlendirmeServisi() != null) {
                baglam.getYonlendirmeServisi().ortamKosuluDegistir(OrtamKosulu.FIRTINA_POYRAZ);
            } else if (KrizKararServisi.KARAR_ORMAN_UCAK.equals(karar.id()) && secenek == 'A'
                    && baglam.getDepremTatbikatiServisi() != null) {
                var yanginlar = baglam.getDepremTatbikatiServisi().getAktifOrmanYanginlari();
                if (!yanginlar.isEmpty() && yanginlar.get(0).bolge() != null) {
                    baglam.getDepremTatbikatiServisi().ihaTaramasiBaslat(yanginlar.get(0).bolge(), "IHA-02");
                }
                baglam.getSimulasyonServisi().gunluk("[HAVA EMNİYET] Arızalı uçak bakıma alındı, İHA + arazöz koordinesi aktif.");
            } else if (KrizKararServisi.KARAR_BOGAZ.equals(karar.id()) && secenek == 'A'
                    && baglam.getToplanmaAlaniServisi() != null && baglam.getDepremTatbikatiServisi() != null) {
                var kazalar = baglam.getDepremTatbikatiServisi().getAktifBogazKazalari();
                if (!kazalar.isEmpty() && kazalar.get(0).bolge() != null) {
                    baglam.getToplanmaAlaniServisi().vatandasTahliyeEt(kazalar.get(0).bolge(), 20);
                }
            } else if (KrizKararServisi.KARAR_BOGAZ_AKINTI.equals(karar.id()) && secenek == 'A') {
                baglam.getSimulasyonServisi().gunluk("[BOĞAZ KBRN] Çift katmanlı deniz bariyeri ve köpüklü soğutma devreye alındı.");
            }
            SesUtil.telsizAnonsuOku("Kriz komutanı kararı uygulandı: " + sonuc.ozetMesaj());
            baglam.getSimulasyonServisi().durumDegistiBildir();
        }
        dispose();
    }

    @Override
    public void dispose() {
        if (geriSayim != null) {
            geriSayim.stop();
        }
        if (baglam != null && baglam.getKrizKararServisi() != null) {
            baglam.getKrizKararServisi().kararKapatildi();
        }
        super.dispose();
    }

    public char getSecilenSecenek() {
        return secilenSecenek;
    }
}
