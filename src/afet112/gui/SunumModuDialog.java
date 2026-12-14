package afet112.gui;

import afet112.exception.MusaitEkipYokException;
import afet112.model.Bolge;
import afet112.model.BolgeBaglantisi;
import afet112.model.IstanbulOrmani;
import afet112.model.Kullanici;
import afet112.model.OlayTuru;
import afet112.model.OncelikSeviyesi;
import afet112.model.OrtamKosulu;
import afet112.model.YanginSebebi;
import afet112.model.olay.Olay;
import afet112.service.DepremTatbikatiServisi;
import afet112.service.UygulamaBaglami;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridLayout;
import java.util.List;

/**
 * 5 dakikalik canli sunum icin zamanlayicili, 4 sahneli tek tikla demo sihirbazi.
 */
public class SunumModuDialog extends JDialog {

    private final Frame sahip;
    private final UygulamaBaglami baglam;
    private final Kullanici kullanici;
    private final Runnable yenileAksiyonu;
    private final Runnable karneAcAksiyonu;
    private final Runnable triggerAcAksiyonu;
    private final Runnable bolgeOzetAksiyonu;

    private int kalanSn = 300; // 05:00
    private final JLabel lblKronometre = new JLabel("05:00");
    private final Timer sayacTimer;

    public SunumModuDialog(Frame sahip, UygulamaBaglami baglam, Kullanici kullanici,
                           Runnable yenileAksiyonu, Runnable karneAcAksiyonu,
                           Runnable triggerAcAksiyonu, Runnable bolgeOzetAksiyonu) {
        super(sahip, "5 Dakikalık Sunum Sihirbazı", false);
        this.sahip = sahip;
        this.baglam = baglam;
        this.kullanici = kullanici;
        this.yenileAksiyonu = yenileAksiyonu;
        this.karneAcAksiyonu = karneAcAksiyonu;
        this.triggerAcAksiyonu = triggerAcAksiyonu;
        this.bolgeOzetAksiyonu = bolgeOzetAksiyonu;

        setLayout(new BorderLayout(10, 10));
        getContentPane().setBackground(Tema.ARKA_PLAN);

        // 1) Ust Canli Sunum Kronometresi
        JPanel ust = new JPanel(new BorderLayout(10, 0));
        ust.setBackground(Tema.LACIVERT_KOYU);
        ust.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.KENARLIK),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));

        JPanel baslikSol = new JPanel(new GridLayout(2, 1, 0, 2));
        baslikSol.setOpaque(false);
        JLabel lBaslik = new JLabel("5 DAKİKALIK SUNUM REHBERİ");
        lBaslik.setFont(Tema.ALT_BASLIK);
        lBaslik.setForeground(Tema.CAMGOBEGI);
        JLabel lAlt = new JLabel("Her sahnedeki tek tıkla butonlarla canlı gösterimi sırayla oynatın");
        lAlt.setFont(Tema.KUCUK);
        lAlt.setForeground(Tema.METIN_IKINCIL);
        baslikSol.add(lBaslik);
        baslikSol.add(lAlt);

        JPanel kronoSag = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        kronoSag.setOpaque(false);
        lblKronometre.setFont(new Font("Consolas", Font.BOLD, 20));
        lblKronometre.setForeground(Tema.YESIL);

        JButton btnBaslat = Tema.birincilButon("Başlat");
        JButton btnSifirla = Tema.ikincilButon("05:00");
        sayacTimer = new Timer(1000, e -> {
            if (kalanSn > 0) {
                kalanSn--;
                kronometreGuncelle();
            } else {
                ((Timer) e.getSource()).stop();
                btnBaslat.setText("Bitti");
            }
        });
        btnBaslat.addActionListener(e -> {
            if (sayacTimer.isRunning()) {
                sayacTimer.stop();
                btnBaslat.setText("Devam");
            } else {
                sayacTimer.start();
                btnBaslat.setText("Duraklat");
            }
        });
        btnSifirla.addActionListener(e -> {
            sayacTimer.stop();
            kalanSn = 300;
            kronometreGuncelle();
            btnBaslat.setText("Başlat");
        });

        kronoSag.add(lblKronometre);
        kronoSag.add(btnBaslat);
        kronoSag.add(btnSifirla);
        ust.add(baslikSol, BorderLayout.WEST);
        ust.add(kronoSag, BorderLayout.EAST);
        add(ust, BorderLayout.NORTH);

        // 2) 4 Sahne Kartlari
        JPanel sahneler = new JPanel();
        sahneler.setBackground(Tema.ARKA_PLAN);
        sahneler.setLayout(new BoxLayout(sahneler, BoxLayout.Y_AXIS));
        sahneler.setBorder(BorderFactory.createEmptyBorder(8, 12, 10, 12));

        sahneler.add(sahneKarti(
                "SAHNE 1 (0:45) — Dinamik Dijkstra, Köprü Kapanması & Trafik",
                "\"Hocam sistem en yakın ambulansı Dijkstra ile seçiyor; şimdi köprüyü kapatıp canlı sapmayı ve yoğun trafik maliyetini gösteriyorum.\"",
                Tema.CAMGOBEGI,
                buton("Kadıköy İhbarı Aç", Tema.MAVI_ACIK, Color.WHITE, this::sahne1Ihbar),
                buton("15 Temmuz Köprüsünü Kapat", Tema.KIRMIZI_ACIK, Color.WHITE, this::sahne1KopruKapat),
                buton("Yoğun Trafik Aç", Tema.TURUNCU_ACIK, Tema.SARI, () -> {
                    baglam.getYonlendirmeServisi().ortamKosuluDegistir(OrtamKosulu.YOGUN_TRAFIK);
                    yenile();
                })));
        sahneler.add(Box.createVerticalStrut(8));

        sahneler.add(sahneKarti(
                "SAHNE 2 (1:15) — Hızlı Deprem + Altyapı SCADA + İHA & Karne",
                "\"Mw 7.0 depremle hasarlı binalar, İGDAŞ/BEDAŞ kesintisi, Keşif İHA, A/B Kriz Kararı, tsunami ve toplanma tahliyesi + Operasyon Karnesi oluşur.\"",
                Tema.TURUNCU,
                buton("Kadıköy Mw 7.0 Deprem + Tsunami (2x)", new Color(194, 65, 12), Color.WHITE, this::sahne2DepremTsunami),
                buton("Boğaz KBRN Kazası", new Color(180, 83, 9), Color.WHITE, this::sahne2BogazKbrn)));
        sahneler.add(Box.createVerticalStrut(8));

        sahneler.add(sahneKarti(
                "SAHNE 3 (1:15) — Kundaklama Orman Yangını + Su İkmali + Poyraz",
                "\"Kundaklama olduğu için Polis otomatik eklenir; Uçak 1. sorti sonrası Karadeniz'e su ikmaline iner ve poyraz komşu ormana sıçratır.\"",
                Tema.YESIL,
                buton("Poyraz + Belgrad Kundaklama Başlat (2x)", new Color(21, 128, 61), Color.WHITE, this::sahne3OrmanYangini)));
        sahneler.add(Box.createVerticalStrut(8));

        sahneler.add(sahneKarti(
                "SAHNE 4 (0:45) — SQL Trigger, Stored Procedure & Operasyon Karnesi",
                "\"Durum geçişlerini Java değil doğrudan MySQL Trigger'ı yazar; ilçe analizleri ise CallableStatement ile Stored Procedure'den gelir.\"",
                Tema.MOR,
                buton("MySQL Trigger Logları", Tema.LACIVERT, Tema.YESIL, () -> {
                    if (triggerAcAksiyonu != null) triggerAcAksiyonu.run();
                }),
                buton("Kadıköy Stored Proc", Tema.LACIVERT, Tema.CAMGOBEGI, () -> {
                    if (bolgeOzetAksiyonu != null) bolgeOzetAksiyonu.run();
                }),
                buton("Son Karne", Tema.LACIVERT, Tema.SARI, () -> {
                    if (karneAcAksiyonu != null) karneAcAksiyonu.run();
                }),
                buton("Temizle & Sıfırla", Tema.KIRMIZI_ACIK, Color.WHITE, this::tumDemoyuSifirla)));

        JScrollPane sp = Tema.kaydirma(sahneler);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        add(sp, BorderLayout.CENTER);

        setSize(600, 650);
        setLocationRelativeTo(sahip);
    }

    private void kronometreGuncelle() {
        int dk = kalanSn / 60;
        int sn = kalanSn % 60;
        lblKronometre.setText(String.format("%02d:%02d", dk, sn));
        lblKronometre.setForeground(kalanSn <= 60 ? Tema.KIRMIZI : (kalanSn <= 120 ? Tema.TURUNCU : Tema.YESIL));
    }

    private JPanel sahneKarti(String baslik, String konusmaNotu, Color vurgu, JButton... butonlar) {
        JPanel kart = new JPanel(new BorderLayout(0, 8));
        kart.setBackground(Tema.KART);
        kart.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 3, 1, 1, vurgu),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));
        kart.setMaximumSize(new Dimension(Integer.MAX_VALUE, 155));

        JLabel lBaslik = new JLabel(baslik);
        lBaslik.setFont(Tema.KALIN);
        lBaslik.setForeground(vurgu);

        JLabel lNot = new JLabel("<html><body style='width:410px'>" + konusmaNotu + "</body></html>");
        lNot.setFont(Tema.KUCUK);
        lNot.setForeground(Tema.METIN_IKINCIL);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        btnPanel.setOpaque(false);
        for (JButton b : butonlar) {
            btnPanel.add(b);
        }

        kart.add(lBaslik, BorderLayout.NORTH);
        kart.add(lNot, BorderLayout.CENTER);
        kart.add(btnPanel, BorderLayout.SOUTH);
        return kart;
    }

    private JButton buton(String metin, Color bg, Color fg, Runnable aksiyon) {
        JButton b = Tema.buton(metin, bg, fg);
        b.setFont(Tema.KUCUK_KALIN);
        b.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        b.addActionListener(e -> aksiyon.run());
        return b;
    }

    private void sahne1Ihbar() {
        try {
            Bolge kadikoy = bolgeBulIdVeyaIlk(11);
            baglam.getYonlendirmeServisi().ortamKosuluDegistir(OrtamKosulu.NORMAL);
            baglam.getSimulasyonServisi().setHizCarpani(1.0);
            Olay o = baglam.getOlayServisi().ihbarKaydet(
                    OlayTuru.TRAFIK_KAZASI, OncelikSeviyesi.KRITIK, kadikoy,
                    "Sahil yolunda çok araçlı zincirleme kaza, acil ambulans ve polis bekleniyor",
                    "Sunum Senaryosu", "112", 2, kullanici, true);
            baglam.getYonlendirmeServisi().yonlendir(o);
            yenile();
        } catch (MusaitEkipYokException ex) {
            Tema.uyariGoster(this, ex.getMessage());
        } catch (Exception ex) {
            Tema.hataGoster(this, ex.getMessage());
        }
    }

    private void sahne1KopruKapat() {
        List<BolgeBaglantisi> yollar = baglam.getRotaHesaplayici().getBaglantilar();
        BolgeBaglantisi kopru = yollar.stream()
                .filter(y -> y.aciklama() != null && y.aciklama().contains("15 Temmuz"))
                .findFirst()
                .orElse(yollar.isEmpty() ? null : yollar.get(0));
        if (kopru != null) {
            boolean kapali = baglam.getRotaHesaplayici().yolKapaliMi(kopru);
            baglam.getYonlendirmeServisi().yolDurumuDegistir(kopru, !kapali);
            yenile();
        }
    }

    private void sahne2DepremTsunami() {
        Bolge kadikoy = bolgeBulIdVeyaIlk(11);
        baglam.getYonlendirmeServisi().ortamKosuluDegistir(OrtamKosulu.NORMAL);
        baglam.getSimulasyonServisi().setHizCarpani(2.0);
        DepremTatbikatiServisi.DepremPlani plan =
                baglam.getDepremTatbikatiServisi().planHesapla(kadikoy, 7.0, true, false);
        baglam.getDepremTatbikatiServisi().tatbikatiBaslat(plan, kullanici, true);
        yenile();
    }

    private void sahne2BogazKbrn() {
        baglam.getSimulasyonServisi().setHizCarpani(1.5);
        baglam.getDepremTatbikatiServisi().bogazKazasiBaslat(
                DepremTatbikatiServisi.BogazKazaNoktasi.ORTAKOY_KURUCESME,
                DepremTatbikatiServisi.KbrnMaddesi.AMONYAK_GAZI,
                16, kullanici);
        yenile();
    }

    private void sahne3OrmanYangini() {
        baglam.getYonlendirmeServisi().ortamKosuluDegistir(OrtamKosulu.FIRTINA_POYRAZ);
        baglam.getSimulasyonServisi().setHizCarpani(2.0);
        baglam.getDepremTatbikatiServisi().ormanYanginiBaslat(
                IstanbulOrmani.BELGRAD, YanginSebebi.KUNDAKLAMA, 58, false, kullanici);
        yenile();
    }

    private void tumDemoyuSifirla() {
        baglam.getYonlendirmeServisi().ortamKosuluDegistir(OrtamKosulu.NORMAL);
        baglam.getSimulasyonServisi().setHizCarpani(1.0);
        baglam.getDepremTatbikatiServisi().tatbikatiTemizle();
        if (baglam.getToplanmaAlaniServisi() != null) {
            baglam.getToplanmaAlaniServisi().tumAlanlariSifirla();
        }
        baglam.getHastaneServisi().tumYataklariBosalt();
        yenile();
    }

    private Bolge bolgeBulIdVeyaIlk(int id) {
        Bolge b = baglam.getBolgeDao().bolgeGetir(id);
        if (b != null) return b;
        List<Bolge> tum = baglam.getBolgeDao().tumunuGetir();
        return tum.isEmpty() ? null : tum.get(0);
    }

    private void yenile() {
        if (yenileAksiyonu != null) yenileAksiyonu.run();
    }

    @Override
    public void dispose() {
        sayacTimer.stop();
        super.dispose();
    }
}
