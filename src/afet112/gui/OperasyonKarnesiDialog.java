package afet112.gui;

import afet112.service.DepremTatbikatiServisi;
import afet112.service.RaporServisi;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.io.File;
import java.io.IOException;

/**
 * Deprem, tsunami veya orman yangini tatbikati tamamlandiginda acilan
 * performans puanli ve harf notlu Operasyon Karnesi penceresi.
 */
public class OperasyonKarnesiDialog extends JDialog {

    private final DepremTatbikatiServisi.OperasyonKarnesi karne;
    private final RaporServisi raporServisi;

    public OperasyonKarnesiDialog(Frame sahip,
                                  DepremTatbikatiServisi.OperasyonKarnesi karne,
                                  RaporServisi raporServisi,
                                  Runnable binalariGorAksiyonu) {
        super(sahip, "Tatbikat Operasyon Karnesi — " + karne.senaryoAdi(), true);
        this.karne = karne;
        this.raporServisi = raporServisi;

        setLayout(new BorderLayout(12, 12));
        getContentPane().setBackground(Tema.ARKA_PLAN);

        Color notRenk = switch (karne.harfNotu()) {
            case "A+" -> Tema.YESIL;
            case "A" -> Tema.CAMGOBEGI;
            case "B+" -> Tema.SARI;
            case "B" -> Tema.TURUNCU;
            default -> Tema.KIRMIZI;
        };

        // 1) Ust Hero Bolumu (Baslik + Dairesel Harf Notu Rozeti)
        JPanel hero = new JPanel(new BorderLayout(16, 0));
        hero.setBackground(Tema.LACIVERT_KOYU);
        hero.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.KENARLIK),
                BorderFactory.createEmptyBorder(18, 22, 18, 22)));

        JPanel heroSol = new JPanel(new GridLayout(3, 1, 0, 4));
        heroSol.setOpaque(false);
        JLabel lUst = new JLabel("112 KOMUTA MERKEZİ — OPERASYON KARNESİ");
        lUst.setFont(Tema.KUCUK_KALIN);
        lUst.setForeground(Tema.CAMGOBEGI);
        JLabel lSenaryo = new JLabel(karne.senaryoAdi() + " Tamamlandı");
        lSenaryo.setFont(new Font("Segoe UI", Font.BOLD, 20));
        lSenaryo.setForeground(Color.WHITE);
        JLabel lAlt = new JLabel(String.format("Başarı Puanı: %d / 100   •   Toplam Süre: %d sn   •   Mesafe: %.1f km",
                karne.basariPuani(), karne.toplamSureSn(), karne.toplamMesafeKm()));
        lAlt.setFont(Tema.NORMAL);
        lAlt.setForeground(Tema.METIN_IKINCIL);
        heroSol.add(lUst);
        heroSol.add(lSenaryo);
        heroSol.add(lAlt);

        JLabel harfRozet = new JLabel(karne.harfNotu(), SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(notRenk.getRed(), notRenk.getGreen(), notRenk.getBlue(), 45));
                g2.fillOval(2, 2, getWidth() - 4, getHeight() - 4);
                g2.setColor(notRenk);
                g2.fillOval(8, 8, getWidth() - 16, getHeight() - 16);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        harfRozet.setPreferredSize(new Dimension(78, 78));
        harfRozet.setFont(new Font("Segoe UI", Font.BOLD, 28));
        harfRozet.setForeground(Tema.LACIVERT_KOYU);

        hero.add(heroSol, BorderLayout.CENTER);
        hero.add(harfRozet, BorderLayout.EAST);
        add(hero, BorderLayout.NORTH);

        // 2) Orta 2x3 Metrik Grid + Degerlendirme Kutusu
        JPanel orta = new JPanel(new BorderLayout(0, 12));
        orta.setOpaque(false);
        orta.setBorder(BorderFactory.createEmptyBorder(4, 16, 4, 16));

        JPanel grid = new JPanel(new GridLayout(2, 3, 10, 10));
        grid.setOpaque(false);
        grid.add(metrikKarti("ÇÖZÜLEN OLAY", karne.cozulenOlay() + " / " + karne.toplamOlay(), Tema.YESIL));
        grid.add(metrikKarti("KURTARILAN / ETKİLENEN", karne.kurtarilanKisi() + " kişi", Tema.CAMGOBEGI));
        grid.add(metrikKarti("TAHLİYE EDİLEN BİNA", karne.tahliyeBina() + " bina", Tema.MOR));
        grid.add(metrikKarti("GÖREV ALAN EKİP", karne.gorevAlanEkipSayisi() + " birim", Tema.MAVI));
        grid.add(metrikKarti("ORT. VARIŞ SÜRESİ", String.format("%.1f sn", karne.ortVarisSn()), Tema.TEAL));
        grid.add(metrikKarti("EN HIZLI BİRİM", karne.enHizliEkip(), Tema.TURUNCU));

        JPanel yorumKart = new JPanel(new BorderLayout(6, 4));
        yorumKart.setBackground(Tema.KART);
        yorumKart.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Tema.KENARLIK, 1),
                BorderFactory.createEmptyBorder(12, 14, 12, 14)));
        JLabel lYorumBaslik = new JLabel("SİSTEM PERFORMANS DEĞERLENDİRMESİ");
        lYorumBaslik.setFont(Tema.KUCUK_KALIN);
        lYorumBaslik.setForeground(notRenk);
        JLabel lYorum = new JLabel("<html><body style='width:580px'>" + karne.yorum() + "</body></html>");
        lYorum.setFont(Tema.NORMAL);
        lYorum.setForeground(Tema.METIN);
        yorumKart.add(lYorumBaslik, BorderLayout.NORTH);
        yorumKart.add(lYorum, BorderLayout.CENTER);

        orta.add(grid, BorderLayout.CENTER);
        orta.add(yorumKart, BorderLayout.SOUTH);
        add(orta, BorderLayout.CENTER);

        // 3) Alt Butonlar
        JPanel alt = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        alt.setBackground(Tema.KART);
        alt.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Tema.KENARLIK));

        JButton btnHtml = Tema.birincilButon("HTML / PDF Karne Kaydet");
        btnHtml.setEnabled(raporServisi != null);
        btnHtml.addActionListener(e -> htmlKaydet());
        alt.add(btnHtml);

        if (binalariGorAksiyonu != null && karne.tahliyeBina() > 0) {
            JButton btnBinalar = Tema.ikincilButon("Hasarlı Binaları Gör");
            btnBinalar.addActionListener(e -> {
                dispose();
                binalariGorAksiyonu.run();
            });
            alt.add(btnBinalar);
        }

        JButton btnKapat = Tema.basariButon("Tamam, Kapat");
        btnKapat.addActionListener(e -> dispose());
        alt.add(btnKapat);
        add(alt, BorderLayout.SOUTH);

        setSize(740, 500);
        setResizable(false);
        setLocationRelativeTo(sahip);
    }

    private JPanel metrikKarti(String baslik, String deger, Color vurgu) {
        JPanel kart = new JPanel(new BorderLayout(0, 4));
        kart.setBackground(Tema.KART);
        kart.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(3, 1, 1, 1, vurgu),
                BorderFactory.createEmptyBorder(10, 12, 12, 12)));
        JLabel lBaslik = new JLabel(baslik);
        lBaslik.setFont(Tema.KUCUK_KALIN);
        lBaslik.setForeground(Tema.METIN_IKINCIL);
        JLabel lDeger = new JLabel(deger);
        lDeger.setFont(new Font("Segoe UI", Font.BOLD, 15));
        lDeger.setForeground(Tema.METIN);
        kart.add(lBaslik, BorderLayout.NORTH);
        kart.add(lDeger, BorderLayout.CENTER);
        return kart;
    }

    private void htmlKaydet() {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("operasyon_karnesi.html"));
        fc.setFileFilter(new FileNameExtensionFilter("HTML Raporu (*.html)", "html"));
        if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                raporServisi.karneHtmlYaz(karne, fc.getSelectedFile().toPath());
                Tema.bilgiGoster(this, "Operasyon karnesi kaydedildi:\n" + fc.getSelectedFile().getAbsolutePath());
            } catch (IOException ex) {
                Tema.hataGoster(this, "Dosya yazılamadı: " + ex.getMessage());
            }
        }
    }
}
