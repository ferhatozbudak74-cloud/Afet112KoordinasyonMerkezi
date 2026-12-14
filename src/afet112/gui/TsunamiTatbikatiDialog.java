package afet112.gui;

import afet112.model.Bolge;
import afet112.model.OncelikSeviyesi;
import afet112.service.DepremTatbikatiServisi;
import afet112.service.UygulamaBaglami;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;

/**
 * Marmara Kiyi Tsunami Alarmi & Deniz Kurtarma Simülatörü.
 * Tsunami kaynak noktasi ve dalga yuksekligi secildiginde tehdit altindaki
 * Marmara kiyi ilcelerini ve sevk edilecek deniz/hava/kara birimlerini onizler.
 */
public class TsunamiTatbikatiDialog extends JDialog {

    private final UygulamaBaglami baglam;

    private final JComboBox<DepremTatbikatiServisi.TsunamiKaynak> cmbKaynak =
            new JComboBox<>(DepremTatbikatiServisi.TsunamiKaynak.values());
    private final JSlider sldDalga = new JSlider(15, 60, 35);
    private final JLabel lblDalga = new JLabel();

    private final DefaultTableModel onizlemeModel;
    private final JLabel lblOzet = new JLabel();
    private boolean baslatildi;

    public TsunamiTatbikatiDialog(Frame sahip, UygulamaBaglami baglam) {
        super(sahip, "Marmara Tsunami Alarmı — Kıyı & Deniz Kurtarma Simülatörü", true);
        this.baglam = baglam;

        setLayout(new BorderLayout(10, 10));
        getContentPane().setBackground(Tema.ARKA_PLAN);

        // Ust afis
        JPanel ust = new JPanel(new BorderLayout());
        ust.setBackground(Tema.LACIVERT_KOYU);
        ust.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 4, 1, 0, Tema.CAMGOBEGI),
                BorderFactory.createEmptyBorder(14, 18, 14, 18)));

        JLabel baslik = new JLabel("MARMARA TSUNAMİ ERKEN UYARI & DENİZ KURTARMA");
        baslik.setFont(Tema.BASLIK);
        baslik.setForeground(Color.WHITE);
        JLabel altBaslik = new JLabel("Deniz tabanı heyelanı veya deprem sonrası kıyı şeridi dalga etkisi, Sahil Güvenlik ve Dalgıç sevkiyatı.");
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

        onizlemeModel = new DefaultTableModel(
                new String[]{"Kıyı İlçesi", "Kaynağa Uzaklık", "Tahmini Varış", "Öncelik", "Sevk Edilecek Birimler"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        JTable tblOnizleme = new JTable(onizlemeModel);
        Tema.tabloBicimlendir(tblOnizleme);
        tblOnizleme.setAutoCreateRowSorter(false);
        tblOnizleme.getColumnModel().getColumn(3).setCellRenderer(Tema.rozetRenderer());
        tblOnizleme.getColumnModel().getColumn(4).setPreferredWidth(240);

        JPanel onizlemeKart = Tema.kartPanel(10);
        onizlemeKart.add(Tema.bolumBasligi("Tehdit Altındaki Marmara Kıyı İlçeleri"), BorderLayout.NORTH);
        onizlemeKart.add(Tema.kaydirma(tblOnizleme), BorderLayout.CENTER);
        lblOzet.setFont(Tema.KALIN);
        lblOzet.setBorder(BorderFactory.createEmptyBorder(6, 4, 2, 4));
        onizlemeKart.add(lblOzet, BorderLayout.SOUTH);

        orta.add(onizlemeKart, BorderLayout.CENTER);
        add(orta, BorderLayout.CENTER);

        // Alt buton cubugu
        JPanel alt = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        alt.setBackground(Tema.KART);
        alt.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Tema.KENARLIK));

        JButton btnVazgec = Tema.ikincilButon("Vazgeç");
        JButton btnBaslat = Tema.buton("Tsunami Alarmını Başlat",
                Ikonlar.olustur(Ikonlar.Tur.TSUNAMI, 15, Color.WHITE),
                new Color(14, 116, 144), Color.WHITE);
        btnVazgec.addActionListener(e -> dispose());
        btnBaslat.addActionListener(e -> baslat());

        alt.add(btnVazgec);
        alt.add(btnBaslat);
        add(alt, BorderLayout.SOUTH);

        cmbKaynak.addActionListener(e -> onizlemeyiGuncelle());
        sldDalga.addChangeListener(e -> onizlemeyiGuncelle());

        onizlemeyiGuncelle();
        setSize(760, 560);
        setMinimumSize(new Dimension(680, 500));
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

        hazir.add(senaryoButon("Kıyı Uyarısı (2.2 m)", DepremTatbikatiServisi.TsunamiKaynak.BATI_MARMARA, 22));
        hazir.add(senaryoButon("Orta Marmara (3.5 m)", DepremTatbikatiServisi.TsunamiKaynak.ORTA_MARMARA, 35));
        hazir.add(senaryoButon("Büyük Marmara Tsunamisi (5.0 m)", DepremTatbikatiServisi.TsunamiKaynak.DOGU_MARMARA, 50));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(6, 4, 4, 8);
        g.anchor = GridBagConstraints.WEST;
        g.fill = GridBagConstraints.HORIZONTAL;

        g.gridx = 0; g.gridy = 0; g.weightx = 0;
        JLabel lKaynak = new JLabel("Dalga Kaynak Bölgesi:");
        lKaynak.setFont(Tema.KALIN);
        form.add(lKaynak, g);

        cmbKaynak.setFont(Tema.NORMAL);
        g.gridx = 1; g.weightx = 1;
        form.add(cmbKaynak, g);

        g.gridx = 0; g.gridy = 1; g.weightx = 0;
        JLabel lDalga = new JLabel("Tahmini Dalga Yüksekliği:");
        lDalga.setFont(Tema.KALIN);
        form.add(lDalga, g);

        sldDalga.setOpaque(false);
        sldDalga.setMajorTickSpacing(10);
        sldDalga.setMinorTickSpacing(5);
        sldDalga.setPaintTicks(true);

        lblDalga.setFont(new Font("Segoe UI", Font.BOLD, 15));
        lblDalga.setOpaque(true);
        lblDalga.setHorizontalAlignment(SwingConstants.CENTER);
        lblDalga.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));
        lblDalga.setPreferredSize(new Dimension(190, 30));

        JPanel sliderSatir = new JPanel(new BorderLayout(10, 0));
        sliderSatir.setOpaque(false);
        sliderSatir.add(sldDalga, BorderLayout.CENTER);
        sliderSatir.add(lblDalga, BorderLayout.EAST);

        g.gridx = 1; g.weightx = 1;
        form.add(sliderSatir, g);

        kart.add(hazir, BorderLayout.NORTH);
        kart.add(form, BorderLayout.CENTER);
        return kart;
    }

    private JButton senaryoButon(String etiket, DepremTatbikatiServisi.TsunamiKaynak kaynak, int dalga10) {
        JButton b = Tema.ikincilButon(etiket);
        b.setFont(Tema.KUCUK_KALIN);
        b.addActionListener(e -> {
            cmbKaynak.setSelectedItem(kaynak);
            sldDalga.setValue(dalga10);
            onizlemeyiGuncelle();
        });
        return b;
    }

    private void onizlemeyiGuncelle() {
        DepremTatbikatiServisi.TsunamiKaynak kaynak =
                (DepremTatbikatiServisi.TsunamiKaynak) cmbKaynak.getSelectedItem();
        if (kaynak == null) return;

        double dalgaM = sldDalga.getValue() / 10.0;
        String seviye;
        Color fg, bg;
        if (dalgaM >= 4.0) {
            seviye = "Kritik Dalga";
            fg = Tema.KIRMIZI;
            bg = Tema.KIRMIZI_ACIK;
        } else if (dalgaM >= 2.8) {
            seviye = "Yüksek Dalga";
            fg = Tema.TURUNCU;
            bg = Tema.TURUNCU_ACIK;
        } else {
            seviye = "Kıyı Uyarısı";
            fg = Tema.SARI;
            bg = Tema.SARI_ACIK;
        }
        lblDalga.setText(String.format("%.1f m — %s", dalgaM, seviye));
        lblDalga.setForeground(fg);
        lblDalga.setBackground(bg);

        List<Bolge> kiyilar = baglam.getDepremTatbikatiServisi().tsunamiEtkilenenKiyilar(kaynak, dalgaM);
        onizlemeModel.setRowCount(0);
        for (int i = 0; i < kiyilar.size(); i++) {
            Bolge b = kiyilar.get(i);
            double km = Math.hypot(b.getX() - kaynak.getHaritaX(), b.getY() - kaynak.getHaritaY())
                    / DepremTatbikatiServisi.PIKSEL_PER_KM;
            int dk = Math.max(3, (int) Math.round(km * 1.1));
            OncelikSeviyesi oncelik = i < 2 ? OncelikSeviyesi.KRITIK : OncelikSeviyesi.YUKSEK;
            String birimler = i < 2
                    ? "Sahil Güvenlik, Su Altı Dalgıç, Helikopter, AFAD, TIR, Ambulans"
                    : "Sahil Güvenlik, Su Altı Dalgıç, AFAD, Ambulans";
            onizlemeModel.addRow(new Object[]{
                    b.getAd(),
                    String.format("%.1f km", km),
                    "~" + dk + " dk",
                    oncelik,
                    birimler
            });
        }

        lblOzet.setText(String.format(
                "<html>Tehdit Altındaki Kıyı: <font color='#38bdf8'>%d İlçe</font> &nbsp;|&nbsp; "
              + "Dalga Yüksekliği: <font color='#f87171'>%.1f m</font> &nbsp;|&nbsp; "
              + "Sahil Güvenlik botları kapalı kara yollarından bağımsız denizden ulaşır.</html>",
                kiyilar.size(), dalgaM));
    }

    private void baslat() {
        DepremTatbikatiServisi.TsunamiKaynak kaynak =
                (DepremTatbikatiServisi.TsunamiKaynak) cmbKaynak.getSelectedItem();
        if (kaynak == null) return;
        baglam.getDepremTatbikatiServisi().tsunamiBaslat(
                kaynak, sldDalga.getValue() / 10.0, baglam.getKimlikServisi().getAktifKullanici());
        baslatildi = true;
        dispose();
    }

    public boolean isBaslatildi() {
        return baslatildi;
    }
}
