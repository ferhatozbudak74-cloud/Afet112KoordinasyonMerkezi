package afet112.gui;

import afet112.model.Bolge;
import afet112.model.IstanbulOrmani;
import afet112.model.YanginSebebi;
import afet112.service.UygulamaBaglami;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/**
 * Istanbul Orman Yangini & Havadan Sondurme (Yangin Ucagi + Orman Arazozu + Itfaiye) Simülatörü.
 */
public class OrmanYanginiDialog extends JDialog {

    private final UygulamaBaglami baglam;

    private final JComboBox<IstanbulOrmani> cmbOrman = new JComboBox<>(IstanbulOrmani.values());
    private final JComboBox<YanginSebebi> cmbSebep = new JComboBox<>(YanginSebebi.values());
    private final JSlider sldRuzgar = new JSlider(10, 65, 32);
    private final JLabel lblRuzgar = new JLabel();
    private final JCheckBox chkIkinciOcak = new JCheckBox("Aynı yakadaki komşu ormanda ikinci yangın cephesi başlat (Çift Cephe)", false);

    private final JLabel lblBirimler = new JLabel();
    private final JTextArea txtAnaliz = new JTextArea(5, 36);
    private boolean baslatildi;

    public OrmanYanginiDialog(Frame sahip, UygulamaBaglami baglam) {
        super(sahip, "İstanbul Orman Yangını — Hava & Kara Müdahale Simülatörü", true);
        this.baglam = baglam;

        setLayout(new BorderLayout(10, 10));
        getContentPane().setBackground(Tema.ARKA_PLAN);

        // Ust afis
        JPanel ust = new JPanel(new BorderLayout());
        ust.setBackground(Tema.LACIVERT_KOYU);
        ust.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 4, 1, 0, Tema.ORMAN_YESIL),
                BorderFactory.createEmptyBorder(14, 18, 14, 18)));

        JLabel baslik = new JLabel("İSTANBUL ORMAN YANGINI & HAVADAN SÖNDÜRME SİMÜLATÖRÜ");
        baslik.setFont(Tema.BASLIK);
        baslik.setForeground(Color.WHITE);
        JLabel altBaslik = new JLabel("Çıkış sebebine göre Yangın Uçağı sortileri, 4x4 Orman Arazözü, İtfaiye ve Kundaklamada Polis sevkiyatı.");
        altBaslik.setFont(Tema.KUCUK);
        altBaslik.setForeground(Tema.METIN_IKINCIL);

        JPanel ustMetin = new JPanel(new BorderLayout(0, 3));
        ustMetin.setOpaque(false);
        ustMetin.add(baslik, BorderLayout.NORTH);
        ustMetin.add(altBaslik, BorderLayout.SOUTH);
        ust.add(ustMetin, BorderLayout.CENTER);
        add(ust, BorderLayout.NORTH);

        // Orta alan
        JPanel orta = new JPanel(new BorderLayout(10, 10));
        orta.setOpaque(false);
        orta.setBorder(BorderFactory.createEmptyBorder(6, 14, 6, 14));
        orta.add(ayarKarti(), BorderLayout.NORTH);
        orta.add(onizlemeKarti(), BorderLayout.CENTER);
        add(orta, BorderLayout.CENTER);

        // Alt buton cubugu
        JPanel alt = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        alt.setBackground(Tema.KART);
        alt.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Tema.KENARLIK));

        JButton btnVazgec = Tema.ikincilButon("Vazgeç");
        JButton btnBaslat = Tema.buton("Orman Yangını Alarmını Başlat",
                Ikonlar.olustur(Ikonlar.Tur.ORMAN_YANGINI, 15, Color.WHITE),
                new Color(194, 65, 12), Color.WHITE);
        btnVazgec.addActionListener(e -> dispose());
        btnBaslat.addActionListener(e -> baslat());

        alt.add(btnVazgec);
        alt.add(btnBaslat);
        add(alt, BorderLayout.SOUTH);

        cmbOrman.addActionListener(e -> onizlemeyiGuncelle());
        cmbSebep.addActionListener(e -> onizlemeyiGuncelle());
        sldRuzgar.addChangeListener(e -> onizlemeyiGuncelle());
        chkIkinciOcak.addActionListener(e -> onizlemeyiGuncelle());

        onizlemeyiGuncelle();
        setSize(760, 520);
        setMinimumSize(new Dimension(680, 480));
        setLocationRelativeTo(sahip);
    }

    private JPanel ayarKarti() {
        JPanel kart = Tema.kartPanel(12);

        JPanel hazir = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        hazir.setOpaque(false);
        JLabel lHazir = new JLabel("Hazır Senaryo:");
        lHazir.setFont(Tema.KUCUK_KALIN);
        lHazir.setForeground(Tema.METIN_IKINCIL);
        hazir.add(lHazir);

        hazir.add(senaryoButon("Kundaklama (Belgrad)", IstanbulOrmani.BELGRAD, YanginSebebi.KUNDAKLAMA, 46, false));
        hazir.add(senaryoButon("Mangal (Aydos)", IstanbulOrmani.AYDOS, YanginSebebi.MANGAL_PIKNIK, 28, false));
        hazir.add(senaryoButon("Cam Şişe (Alemdağ)", IstanbulOrmani.ALEMDAG, YanginSebebi.CAM_SISE, 36, false));
        hazir.add(senaryoButon("Yıldırım (Beykoz)", IstanbulOrmani.BEYKOZ, YanginSebebi.YILDIRIM, 42, false));
        hazir.add(senaryoButon("Çift Cephe", IstanbulOrmani.BELGRAD, YanginSebebi.KUNDAKLAMA, 54, true));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(6, 4, 4, 8);
        g.anchor = GridBagConstraints.WEST;
        g.fill = GridBagConstraints.HORIZONTAL;

        g.gridx = 0; g.gridy = 0; g.weightx = 0;
        JLabel lOrman = new JLabel("Orman Bölgesi:");
        lOrman.setFont(Tema.KALIN);
        form.add(lOrman, g);
        cmbOrman.setFont(Tema.NORMAL);
        g.gridx = 1; g.weightx = 1;
        form.add(cmbOrman, g);

        g.gridx = 0; g.gridy = 1; g.weightx = 0;
        JLabel lSebep = new JLabel("Çıkış Sebebi:");
        lSebep.setFont(Tema.KALIN);
        form.add(lSebep, g);
        cmbSebep.setFont(Tema.NORMAL);
        g.gridx = 1; g.weightx = 1;
        form.add(cmbSebep, g);

        g.gridx = 0; g.gridy = 2; g.weightx = 0;
        JLabel lRuzgar = new JLabel("Rüzgar Şiddeti:");
        lRuzgar.setFont(Tema.KALIN);
        form.add(lRuzgar, g);

        sldRuzgar.setOpaque(false);
        sldRuzgar.setMajorTickSpacing(15);
        sldRuzgar.setMinorTickSpacing(5);
        sldRuzgar.setPaintTicks(true);

        lblRuzgar.setFont(new Font("Segoe UI", Font.BOLD, 14));
        lblRuzgar.setOpaque(true);
        lblRuzgar.setHorizontalAlignment(SwingConstants.CENTER);
        lblRuzgar.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));
        lblRuzgar.setPreferredSize(new Dimension(205, 30));

        JPanel sliderSatir = new JPanel(new BorderLayout(10, 0));
        sliderSatir.setOpaque(false);
        sliderSatir.add(sldRuzgar, BorderLayout.CENTER);
        sliderSatir.add(lblRuzgar, BorderLayout.EAST);
        g.gridx = 1; g.weightx = 1;
        form.add(sliderSatir, g);

        chkIkinciOcak.setOpaque(false);
        chkIkinciOcak.setFont(Tema.KALIN);
        g.gridx = 0; g.gridy = 3; g.gridwidth = 2;
        form.add(chkIkinciOcak, g);

        kart.add(hazir, BorderLayout.NORTH);
        kart.add(form, BorderLayout.CENTER);
        return kart;
    }

    private JPanel onizlemeKarti() {
        JPanel kart = Tema.kartPanel(12);
        kart.add(Tema.bolumBasligi("Olay & Sevk Edilecek Hava / Kara Birimleri"), BorderLayout.NORTH);

        lblBirimler.setFont(Tema.KALIN);
        lblBirimler.setForeground(Tema.CAMGOBEGI);

        txtAnaliz.setEditable(false);
        txtAnaliz.setFont(Tema.NORMAL);
        txtAnaliz.setBackground(Tema.KART_YUZEY);
        txtAnaliz.setForeground(Tema.METIN);
        txtAnaliz.setLineWrap(true);
        txtAnaliz.setWrapStyleWord(true);
        txtAnaliz.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        JPanel ic = new JPanel(new BorderLayout(0, 8));
        ic.setOpaque(false);
        ic.add(lblBirimler, BorderLayout.NORTH);
        ic.add(Tema.kaydirma(txtAnaliz), BorderLayout.CENTER);
        kart.add(ic, BorderLayout.CENTER);
        return kart;
    }

    private JButton senaryoButon(String etiket, IstanbulOrmani orman, YanginSebebi sebep, int ruzgar, boolean cift) {
        JButton b = Tema.ikincilButon(etiket);
        b.setFont(Tema.KUCUK_KALIN);
        b.addActionListener(e -> {
            cmbOrman.setSelectedItem(orman);
            cmbSebep.setSelectedItem(sebep);
            sldRuzgar.setValue(ruzgar);
            chkIkinciOcak.setSelected(cift);
            onizlemeyiGuncelle();
        });
        return b;
    }

    private void onizlemeyiGuncelle() {
        IstanbulOrmani orman = (IstanbulOrmani) cmbOrman.getSelectedItem();
        YanginSebebi sebep = (YanginSebebi) cmbSebep.getSelectedItem();
        if (orman == null || sebep == null) return;

        int ruzgar = sldRuzgar.getValue();
        boolean kritik = (sebep == YanginSebebi.KUNDAKLAMA || ruzgar >= 45);
        lblRuzgar.setText(ruzgar + " km/sa — " + (kritik ? "Kritik Risk" : "Yüksek Risk"));
        lblRuzgar.setForeground(kritik ? Tema.KIRMIZI : Tema.TURUNCU);
        lblRuzgar.setBackground(kritik ? Tema.KIRMIZI_ACIK : Tema.TURUNCU_ACIK);

        Bolge bolge = baglam.getBolgeDao().bolgeGetir(orman.getBolgeId());
        String ilce = bolge != null ? bolge.getAd() : orman.getYaka();

        StringBuilder birimler = new StringBuilder("Sevk: Yangın Uçağı");
        if (kritik || sebep == YanginSebebi.YILDIRIM) birimler.append(" (2 Sorti)");
        birimler.append(", Orman Arazözü, İtfaiye");
        if (sebep.isPolisGerekli() || kritik) birimler.append(", Polis");
        if (kritik || sebep == YanginSebebi.YILDIRIM) birimler.append(", Ambulans");
        lblBirimler.setText(birimler.toString());

        String asayisNot = sebep.isPolisGerekli()
                ? "\n• ASAYİŞ PROTOKOLÜ: Kundaklama şüphesi nedeniyle olay yerine otomatik POLİS ekibi yönlendirilir ve telsizde [ASAYİŞ] uyarısı geçilir."
                : "";
        String ciftNot = chkIkinciOcak.isSelected()
                ? "\n• ÇİFT CEPHE: Aynı yakadaki komşu ormanda eşzamanlı ikinci yangın cephesi açılır."
                : "";
        txtAnaliz.setText(String.format(
                "• Hedef Orman : %s (%s Yakası — Bağlı İlçe: %s)\n"
              + "• Çıkış Sebebi: %s\n"
              + "• Senaryo Notu: %s\n"
              + "• Hava Desteği: OGM Amfibik Yangın Uçakları kapalı köprülerden etkilenmeden orman üzerinde sorti atıp havadan su boşaltır.%s%s",
                orman.getAd(), orman.getYaka(), ilce, sebep.getEtiket(), sebep.getKisaAciklama(), asayisNot, ciftNot));
    }

    private void baslat() {
        IstanbulOrmani orman = (IstanbulOrmani) cmbOrman.getSelectedItem();
        YanginSebebi sebep = (YanginSebebi) cmbSebep.getSelectedItem();
        if (orman == null || sebep == null) return;
        baglam.getDepremTatbikatiServisi().ormanYanginiBaslat(
                orman, sebep, sldRuzgar.getValue(), chkIkinciOcak.isSelected(),
                baglam.getKimlikServisi().getAktifKullanici());
        baslatildi = true;
        dispose();
    }

    public boolean isBaslatildi() {
        return baslatildi;
    }
}
