package afet112.gui;

import afet112.model.Bolge;
import afet112.model.BolgeBaglantisi;
import afet112.service.DepremTatbikatiServisi;
import afet112.service.UygulamaBaglami;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.util.stream.Collectors;

/**
 * Gercekci Deprem Tatbikati yapilandirma ve canli etki onizleme penceresi.
 * Kullanici merkez ussu ve buyukluk (Mw) sectiginde etkilenecek ilceler,
 * hasar seviyeleri ve kapanacak kopru/yollar aninda onizlenir.
 */
public class DepremTatbikatiDialog extends JDialog {

    private final UygulamaBaglami baglam;

    private final JComboBox<Bolge> cmbMerkez = new JComboBox<>();
    private final JSlider sldBuyukluk = new JSlider(50, 78, 68);
    private final JLabel lblBuyukluk = new JLabel();
    private final JCheckBox chkYolHasari = new JCheckBox("Köprü ve ana yollarda hasar/kapanma simüle et (Dinamik Dijkstra)", true);
    private final JCheckBox chkYangin = new JCheckBox("Ağır hasarlı ilçelerde ikincil doğalgaz yangını oluştur", true);
    private final JCheckBox chkTsunami = new JCheckBox("Marmara kıyı şeridinde zincirleme tsunami dalgası simüle et (Mw >= 6.5)", true);

    private final DefaultTableModel onizlemeModel;
    private final JLabel lblOzet = new JLabel();

    private DepremTatbikatiServisi.DepremPlani sonPlan;
    private boolean baslatildi;

    public DepremTatbikatiDialog(Frame sahip, UygulamaBaglami baglam) {
        super(sahip, "Deprem Tatbikatı Senaryosu — Sismik Simülatör", true);
        this.baglam = baglam;

        for (Bolge b : baglam.getBolgeDao().tumunuGetir()) {
            cmbMerkez.addItem(b);
        }
        bolgeSec("Bakırköy");

        setLayout(new BorderLayout(10, 10));
        getContentPane().setBackground(Tema.ARKA_PLAN);

        // Ust afis
        JPanel ust = new JPanel(new BorderLayout());
        ust.setBackground(Tema.LACIVERT_KOYU);
        ust.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        JLabel baslik = new JLabel("DEPREM TATBİKATI SENARYOSU (SİSMİK SİMÜLATÖR)");
        baslik.setFont(Tema.BASLIK);
        baslik.setForeground(Color.WHITE);
        JLabel altBaslik = new JLabel("Merkez üssü ve büyüklük seçin; sismik zayıflama modeli hasar ve yol kapanmalarını otomatik hesaplar.");
        altBaslik.setFont(Tema.KUCUK);
        altBaslik.setForeground(new Color(148, 163, 184));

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

        orta.add(ayarKartiOlustur(), BorderLayout.NORTH);

        // Canli etki onizleme tablosu
        onizlemeModel = new DefaultTableModel(
                new String[]{"İlçe", "Uzaklık", "Yerel Şiddet", "Hasar Seviyesi", "Öncelik", "Tahmini Kişi", "Ek Etki"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        JTable tblOnizleme = new JTable(onizlemeModel);
        Tema.tabloBicimlendir(tblOnizleme);
        tblOnizleme.setAutoCreateRowSorter(false);
        tblOnizleme.getColumnModel().getColumn(3).setCellRenderer(hasarRenderer());
        tblOnizleme.getColumnModel().getColumn(4).setCellRenderer(Tema.rozetRenderer());

        JPanel onizlemeKart = Tema.kartPanel(10);
        onizlemeKart.add(Tema.bolumBasligi("Tahmini Etki Önizlemesi (Merkez Üssünden Dışa Doğru)"), BorderLayout.NORTH);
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
        JButton btnBaslat = Tema.acilButon("Deprem Tatbikatını Başlat");
        btnVazgec.addActionListener(e -> dispose());
        btnBaslat.addActionListener(e -> baslat());

        alt.add(btnVazgec);
        alt.add(btnBaslat);
        add(alt, BorderLayout.SOUTH);

        // Canli dinleyiciler
        cmbMerkez.addActionListener(e -> onizlemeyiGuncelle());
        sldBuyukluk.addChangeListener(e -> onizlemeyiGuncelle());
        chkYolHasari.addActionListener(e -> onizlemeyiGuncelle());
        chkYangin.addActionListener(e -> onizlemeyiGuncelle());

        onizlemeyiGuncelle();
        setSize(760, 620);
        setMinimumSize(new Dimension(680, 560));
        setLocationRelativeTo(sahip);
    }

    private JPanel ayarKartiOlustur() {
        JPanel kart = Tema.kartPanel(12);

        // Hazir senaryo butonlari
        JPanel hazir = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        hazir.setOpaque(false);
        JLabel lHazir = new JLabel("Hazır Senaryo:");
        lHazir.setFont(Tema.KUCUK_KALIN);
        lHazir.setForeground(Tema.METIN_IKINCIL);
        hazir.add(lHazir);

        hazir.add(senaryoButon("Orta (Esenyurt Mw 5.8)", "Esenyurt", 58));
        hazir.add(senaryoButon("Marmara (Bakırköy Mw 6.8)", "Bakırköy", 68));
        hazir.add(senaryoButon("Büyük (Fatih Mw 7.4)", "Fatih", 74));
        hazir.add(senaryoButon("Anadolu (Kartal Mw 6.6)", "Kartal", 66));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(6, 4, 4, 8);
        g.anchor = GridBagConstraints.WEST;
        g.fill = GridBagConstraints.HORIZONTAL;

        // Satir 0: Merkez Ussu
        g.gridx = 0; g.gridy = 0; g.weightx = 0;
        JLabel lMerkez = new JLabel("Merkez Üssü (İlçe):");
        lMerkez.setFont(Tema.KALIN);
        form.add(lMerkez, g);

        cmbMerkez.setFont(Tema.NORMAL);
        g.gridx = 1; g.weightx = 1;
        form.add(cmbMerkez, g);

        // Satir 1: Buyukluk Slider + Canli Mw rozeti
        g.gridx = 0; g.gridy = 1; g.weightx = 0;
        JLabel lBuy = new JLabel("Deprem Büyüklüğü:");
        lBuy.setFont(Tema.KALIN);
        form.add(lBuy, g);

        sldBuyukluk.setOpaque(false);
        sldBuyukluk.setMajorTickSpacing(5);
        sldBuyukluk.setMinorTickSpacing(1);
        sldBuyukluk.setPaintTicks(true);

        lblBuyukluk.setFont(new Font("Segoe UI", Font.BOLD, 15));
        lblBuyukluk.setOpaque(true);
        lblBuyukluk.setHorizontalAlignment(SwingConstants.CENTER);
        lblBuyukluk.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));
        lblBuyukluk.setPreferredSize(new Dimension(190, 30));

        JPanel sliderSatir = new JPanel(new BorderLayout(10, 0));
        sliderSatir.setOpaque(false);
        sliderSatir.add(sldBuyukluk, BorderLayout.CENTER);
        sliderSatir.add(lblBuyukluk, BorderLayout.EAST);

        g.gridx = 1; g.weightx = 1;
        form.add(sliderSatir, g);

        // Satir 2-3: Secenekler
        chkYolHasari.setFont(Tema.NORMAL);
        chkYolHasari.setOpaque(false);
        chkYangin.setFont(Tema.NORMAL);
        chkYangin.setOpaque(false);
        chkTsunami.setFont(Tema.NORMAL);
        chkTsunami.setOpaque(false);

        g.gridx = 0; g.gridy = 2; g.gridwidth = 2;
        form.add(chkYolHasari, g);
        g.gridy = 3;
        form.add(chkYangin, g);
        g.gridy = 4;
        form.add(chkTsunami, g);

        kart.add(hazir, BorderLayout.NORTH);
        kart.add(form, BorderLayout.CENTER);
        return kart;
    }

    private JButton senaryoButon(String etiket, String ilceAdi, int buyukluk10) {
        JButton b = Tema.ikincilButon(etiket);
        b.setFont(Tema.KUCUK_KALIN);
        b.addActionListener(e -> {
            bolgeSec(ilceAdi);
            sldBuyukluk.setValue(buyukluk10);
            onizlemeyiGuncelle();
        });
        return b;
    }

    private void bolgeSec(String ad) {
        for (int i = 0; i < cmbMerkez.getItemCount(); i++) {
            if (cmbMerkez.getItemAt(i).getAd().equalsIgnoreCase(ad)) {
                cmbMerkez.setSelectedIndex(i);
                return;
            }
        }
    }

    private void onizlemeyiGuncelle() {
        Bolge merkez = (Bolge) cmbMerkez.getSelectedItem();
        if (merkez == null) return;
        double mw = sldBuyukluk.getValue() / 10.0;

        String siddetEtiket;
        Color fg, bg;
        if (mw >= 7.0) {
            siddetEtiket = "Çok Şiddetli";
            fg = Tema.KIRMIZI;
            bg = Tema.KIRMIZI_ACIK;
        } else if (mw >= 6.2) {
            siddetEtiket = "Şiddetli";
            fg = Tema.TURUNCU;
            bg = Tema.TURUNCU_ACIK;
        } else {
            siddetEtiket = "Orta";
            fg = Tema.SARI;
            bg = Tema.SARI_ACIK;
        }
        lblBuyukluk.setText(String.format("Mw %.1f — %s", mw, siddetEtiket));
        lblBuyukluk.setForeground(fg);
        lblBuyukluk.setBackground(bg);

        sonPlan = baglam.getDepremTatbikatiServisi().planHesapla(
                merkez, mw, chkYolHasari.isSelected(), chkYangin.isSelected());

        onizlemeModel.setRowCount(0);
        for (DepremTatbikatiServisi.IlceEtkisi e : sonPlan.etkilenenler()) {
            onizlemeModel.addRow(new Object[]{
                    e.bolge().equals(merkez) ? e.bolge().getAd() + " (Merkez Üssü)" : e.bolge().getAd(),
                    String.format("%.1f km", e.mesafeKm()),
                    String.format("%.2f", e.yerelSiddet()),
                    e.hasar(),
                    e.hasar().getOncelik(),
                    e.tahminiEtkilenen() + " kişi",
                    e.ikincilYangin() ? "+ Doğalgaz Yangını" : "-"
            });
        }

        String yolMetni = sonPlan.kapanacakYollar().isEmpty()
                ? "Yok"
                : sonPlan.kapanacakYollar().stream()
                        .map(BolgeBaglantisi::gorunenAd)
                        .collect(Collectors.joining(", "));
        String artciNot = mw >= 6.0
                ? " &nbsp;|&nbsp; <font color='#fb923c'>~18 sn sonra otomatik artçı sarsıntı + AFAD TIR/UMKE/Helikopter</font>"
                : "";
        lblOzet.setText(String.format(
                "<html>Etkilenen İlçe: <font color='#f87171'>%d</font> &nbsp;|&nbsp; "
              + "Oluşturulacak Olay: <font color='#38bdf8'>%d</font> &nbsp;|&nbsp; "
              + "Hasarlı Kapanacak Yol (%d): <font color='#fb923c'>%s</font>%s</html>",
                sonPlan.etkilenenler().size(), sonPlan.toplamOlaySayisi(),
                sonPlan.kapanacakYollar().size(), yolMetni, artciNot));
    }

    private void baslat() {
        if (sonPlan == null) return;
        baglam.getDepremTatbikatiServisi().tatbikatiBaslat(
                sonPlan, baglam.getKimlikServisi().getAktifKullanici(), chkTsunami.isSelected());
        baslatildi = true;
        dispose();
    }

    public boolean isBaslatildi() {
        return baslatildi;
    }

    private DefaultTableCellRenderer hasarRenderer() {
        return new DefaultTableCellRenderer() {
            private Color rozetFg = Tema.METIN;
            private Color rozetBg = Tema.GRI_ACIK;

            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, false, row, col);
                lbl.setHorizontalAlignment(SwingConstants.CENTER);
                lbl.setFont(Tema.KUCUK_KALIN);
                lbl.setOpaque(true);
                lbl.setBackground(isSelected
                        ? table.getSelectionBackground()
                        : (row % 2 == 0 ? Tema.KART_YUZEY : Tema.TABLO_ZEBRA));
                if (value instanceof DepremTatbikatiServisi.HasarSeviyesi h) {
                    switch (h) {
                        case AGIR -> { rozetFg = Tema.KIRMIZI; rozetBg = Tema.KIRMIZI_ACIK; }
                        case YUKSEK -> { rozetFg = Tema.TURUNCU; rozetBg = Tema.TURUNCU_ACIK; }
                        case HAFIF -> { rozetFg = Tema.SARI; rozetBg = Tema.SARI_ACIK; }
                        case YOK -> { rozetFg = Tema.METIN_IKINCIL; rozetBg = Tema.GRI_ACIK; }
                    }
                    lbl.setForeground(rozetFg);
                }
                return lbl;
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(rozetBg);
                g2.fillRoundRect(6, 5, Math.max(10, getWidth() - 12), Math.max(12, getHeight() - 10), 12, 12);
                g2.dispose();
                setOpaque(false);
                super.paintComponent(g);
                setOpaque(true);
            }
        };
    }
}
