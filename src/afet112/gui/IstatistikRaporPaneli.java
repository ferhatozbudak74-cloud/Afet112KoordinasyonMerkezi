package afet112.gui;

import afet112.dao.IstatistikDao;
import afet112.model.Bolge;
import afet112.service.UygulamaBaglami;
import afet112.util.ZamanUtil;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * SQL GROUP BY / JOIN / AVG istatistikleri, ozel cizimli cubuk grafikler ve TXT/CSV rapor disari aktarimi.
 */
public class IstatistikRaporPaneli extends JPanel {

    private final UygulamaBaglami baglam;

    private final JLabel lblToplam = new JLabel("0");
    private final JLabel lblTamam = new JLabel("0");
    private final JLabel lblBugun = new JLabel("0");
    private final JLabel lblOrtSure = new JLabel("0 dk");

    private final CubukGrafikPaneli grafikTur = new CubukGrafikPaneli("Olay Türüne Göre Dağılım", Tema.KIRMIZI);
    private final CubukGrafikPaneli grafikOncelik = new CubukGrafikPaneli("Öncelik Seviyeleri", Tema.TURUNCU);
    private final CubukGrafikPaneli grafikBolge = new CubukGrafikPaneli("En Çok Olay Yaşanan Bölgeler", Tema.MAVI);

    private final DefaultTableModel turPerfModel;
    private final DefaultTableModel enAktifModel;
    private final JComboBox<Bolge> cmbBolge = new JComboBox<>();
    private final JLabel lblBolgeOzet = new JLabel(" ");

    public IstatistikRaporPaneli(UygulamaBaglami baglam) {
        this.baglam = baglam;

        setLayout(new BorderLayout(10, 10));
        setBackground(Tema.ARKA_PLAN);
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        // Ust: baslik + rapor disari aktar butonlari + KPI kartlari
        JPanel ust = new JPanel(new BorderLayout(10, 10));
        ust.setOpaque(false);

        JPanel arac = new JPanel(new BorderLayout());
        arac.setOpaque(false);
        arac.add(Tema.bolumBasligi("İstatistikler & SQL Analiz Raporları"), BorderLayout.WEST);

        JPanel butonlar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        butonlar.setOpaque(false);
        JButton btnYenile = Tema.ikincilButon("Yenile");
        JButton btnHtml = Tema.buton("Görsel Rapor (HTML/PDF)", Tema.MOR, Color.WHITE);
        JButton btnTxt = Tema.birincilButon("Gün Sonu (.TXT)");
        JButton btnCsv = Tema.basariButon("Dışa Aktar (.CSV)");

        btnYenile.addActionListener(e -> verileriYenile());
        btnHtml.addActionListener(e -> htmlRaporAc());
        btnTxt.addActionListener(e -> txtRaporKaydet());
        btnCsv.addActionListener(e -> csvKaydet());

        butonlar.add(btnYenile);
        butonlar.add(btnHtml);
        butonlar.add(btnTxt);
        butonlar.add(btnCsv);
        arac.add(butonlar, BorderLayout.EAST);

        JPanel kpi = new JPanel(new GridLayout(1, 4, 12, 0));
        kpi.setOpaque(false);
        kpi.add(Tema.kpiKarti("TOPLAM OLAY", lblToplam, "Kayıtlı tüm olaylar", Ikonlar.Tur.OLAY, Tema.CAMGOBEGI));
        kpi.add(Tema.kpiKarti("TAMAMLANAN OLAY", lblTamam, "Başarıyla sonuçlanan", Ikonlar.Tur.EKIP, Tema.YESIL));
        kpi.add(Tema.kpiKarti("BUGÜNKÜ OLAYLAR", lblBugun, "Son 24 saat içi kayıt", Ikonlar.Tur.RADAR, Tema.MAVI));
        kpi.add(Tema.kpiKarti("ORT. KAPANIŞ SÜRESİ", lblOrtSure, "Ortalama müdahale süresi", Ikonlar.Tur.KUYRUK, Tema.MOR));

        ust.add(arac, BorderLayout.NORTH);
        ust.add(kpi, BorderLayout.CENTER);
        add(ust, BorderLayout.NORTH);

        // Orta: 3 grafik karti (ust) + 2 performans tablosu (alt)
        JPanel grafikSatir = new JPanel(new GridLayout(1, 3, 12, 0));
        grafikSatir.setOpaque(false);
        grafikSatir.add(grafikTur);
        grafikSatir.add(grafikOncelik);
        grafikSatir.add(grafikBolge);

        turPerfModel = new DefaultTableModel(
                new String[]{"Ekip Türü", "Toplam Görev", "Ort. Varış (dk)", "Ort. Mesafe (km)"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        JTable tblTurPerf = new JTable(turPerfModel);
        Tema.tabloBicimlendir(tblTurPerf);

        enAktifModel = new DefaultTableModel(
                new String[]{"Ekip Kodu", "Tür", "Görev Sayısı", "Toplam Yol (km)"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        JTable tblEnAktif = new JTable(enAktifModel);
        Tema.tabloBicimlendir(tblEnAktif);

        JPanel solTablo = Tema.kartPanel(10);
        solTablo.add(Tema.bolumBasligi("Ekip Türüne Göre Performans (JOIN + AVG)"), BorderLayout.NORTH);
        solTablo.add(Tema.kaydirma(tblTurPerf), BorderLayout.CENTER);

        JPanel sagTablo = Tema.kartPanel(10);
        sagTablo.add(Tema.bolumBasligi("En Aktif Ekipler (GROUP BY + SUM)"), BorderLayout.NORTH);
        sagTablo.add(Tema.kaydirma(tblEnAktif), BorderLayout.CENTER);

        JPanel tabloSatir = new JPanel(new GridLayout(1, 2, 12, 0));
        tabloSatir.setOpaque(false);
        tabloSatir.add(solTablo);
        tabloSatir.add(sagTablo);

        JPanel govde = new JPanel(new GridLayout(2, 1, 0, 12));
        govde.setOpaque(false);
        govde.add(grafikSatir);
        govde.add(tabloSatir);
        add(govde, BorderLayout.CENTER);

        // Alt: Stored Procedure (CallableStatement) ile canli ilce ozeti cubugu
        for (Bolge b : baglam.getBolgeDao().tumunuGetir()) {
            cmbBolge.addItem(b);
        }
        cmbBolge.setFont(Tema.KALIN);
        cmbBolge.addActionListener(e -> bolgeOzetiniYenile());

        lblBolgeOzet.setFont(Tema.NORMAL);
        lblBolgeOzet.setForeground(Tema.METIN);

        JPanel spBar = Tema.kartPanel(10);
        JPanel spSol = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        spSol.setOpaque(false);
        JLabel spEtiket = new JLabel("İlçe Analizi (Stored Procedure):");
        spEtiket.setFont(Tema.KALIN);
        spEtiket.setForeground(Tema.CAMGOBEGI);
        spSol.add(spEtiket);
        spSol.add(cmbBolge);
        spBar.add(spSol, BorderLayout.WEST);
        spBar.add(lblBolgeOzet, BorderLayout.CENTER);
        add(spBar, BorderLayout.SOUTH);

        verileriYenile();
    }

    private void bolgeOzetiniYenile() {
        Bolge sec = (Bolge) cmbBolge.getSelectedItem();
        if (sec == null) return;
        try {
            IstatistikDao.BolgeOzeti o = baglam.getIstatistikDao().bolgeOzetiGetir(sec.getId());
            lblBolgeOzet.setText(String.format(
                    "  Nüfus: %,d   |   Toplam Olay: %d (Aktif: %d, Tamamlanan: %d)   |   Etkilenen: %d kişi   |   Ort. Süre: %.1f dk   |   Merkez Ekip: %d",
                    o.nufus(), o.toplamOlay(), o.aktifOlay(), o.tamamlananOlay(),
                    o.toplamEtkilenen(), o.ortSureDk(), o.merkezEkipSayisi()));
        } catch (RuntimeException ex) {
            lblBolgeOzet.setText("  Stored Procedure bilgisi alınamadı: " + ex.getMessage());
        }
    }

    public void verileriYenile() {
        IstatistikDao dao = baglam.getIstatistikDao();
        IstatistikDao.GenelOzet ozet = dao.genelOzet();

        lblToplam.setText(String.valueOf(ozet.toplamOlay()));
        lblTamam.setText(String.valueOf(ozet.tamamlanan()));
        lblBugun.setText(String.valueOf(ozet.bugunkuOlay()));
        lblOrtSure.setText(String.format("%.1f dk", ozet.ortKapanisDk()));

        grafikTur.veriyiAyarla(dao.olayTuruDagilimi());
        grafikOncelik.veriyiAyarla(dao.oncelikDagilimi());
        grafikBolge.veriyiAyarla(dao.bolgeDagilimi(6));

        turPerfModel.setRowCount(0);
        for (IstatistikDao.EkipTuruPerformansi p : dao.ekipTuruPerformansi()) {
            turPerfModel.addRow(new Object[]{
                    p.tur(), p.gorevSayisi(),
                    String.format("%.1f", p.ortVarisDk()),
                    String.format("%.1f", p.ortMesafeKm())
            });
        }

        enAktifModel.setRowCount(0);
        for (IstatistikDao.EkipPerformansi p : dao.enAktifEkipler(10)) {
            enAktifModel.addRow(new Object[]{
                    p.kod(), p.tur(), p.gorevSayisi(), String.format("%.1f", p.toplamKm())
            });
        }
        bolgeOzetiniYenile();
    }

    private void htmlRaporAc() {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("afet112_kriz_raporu_" + LocalDateTime.now().format(ZamanUtil.DOSYA) + ".html"));
        fc.setFileFilter(new FileNameExtensionFilter("HTML Rapor Dosyası (*.html)", "html"));
        if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File dosya = fc.getSelectedFile();
            try {
                baglam.getRaporServisi().htmlRaporYaz(dosya.toPath());
                if (Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().browse(dosya.toURI());
                } else {
                    Tema.bilgiGoster(this, "HTML raporu kaydedildi:\n" + dosya.getAbsolutePath());
                }
            } catch (IOException ex) {
                Tema.hataGoster(this, "HTML raporu oluşturulamadı: " + ex.getMessage());
            }
        }
    }

    private void txtRaporKaydet() {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("afet112_gun_sonu_" + LocalDateTime.now().format(ZamanUtil.DOSYA) + ".txt"));
        fc.setFileFilter(new FileNameExtensionFilter("Metin Dosyası (*.txt)", "txt"));
        if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                baglam.getRaporServisi().gunSonuRaporuYaz(fc.getSelectedFile().toPath());
                Tema.bilgiGoster(this, "Gün sonu raporu kaydedildi:\n" + fc.getSelectedFile().getAbsolutePath());
            } catch (IOException ex) {
                Tema.hataGoster(this, "Rapor yazılamadı: " + ex.getMessage());
            }
        }
    }

    private void csvKaydet() {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("afet112_olaylar_" + LocalDateTime.now().format(ZamanUtil.DOSYA) + ".csv"));
        fc.setFileFilter(new FileNameExtensionFilter("CSV Dosyası (*.csv)", "csv"));
        if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                baglam.getRaporServisi().olaylariCsvYaz(fc.getSelectedFile().toPath());
                Tema.bilgiGoster(this, "CSV dosyası kaydedildi:\n" + fc.getSelectedFile().getAbsolutePath());
            } catch (IOException ex) {
                Tema.hataGoster(this, "CSV yazılamadı: " + ex.getMessage());
            }
        }
    }

    /** Harici kutuphane gerektirmeden yatay cubuk grafik cizen ozel Swing bileseni. */
    private static class CubukGrafikPaneli extends JPanel {
        private final String baslik;
        private final Color cubukRengi;
        private Map<String, Integer> veri = new LinkedHashMap<>();

        CubukGrafikPaneli(String baslik, Color cubukRengi) {
            this.baslik = baslik;
            this.cubukRengi = cubukRengi;
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
            setPreferredSize(new Dimension(280, 220));
        }

        void veriyiAyarla(Map<String, Integer> veri) {
            this.veri = new LinkedHashMap<>(veri);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            // Yuvarlak koyu kart arka plani
            g2.setColor(Tema.KART);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
            g2.setColor(Tema.KENARLIK);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);

            g2.setFont(Tema.ALT_BASLIK);
            g2.setColor(Tema.METIN);
            g2.drawString(baslik, 14, 24);

            if (veri.isEmpty()) {
                g2.setFont(Tema.NORMAL);
                g2.setColor(Tema.METIN_IKINCIL);
                g2.drawString("Henüz veri yok.", 14, 60);
                g2.dispose();
                return;
            }

            int max = veri.values().stream().mapToInt(Integer::intValue).max().orElse(1);
            if (max == 0) max = 1;

            int y = 44;
            int etiketGenislik = 114;
            int sagBosluk = 36;
            int barAlani = Math.max(40, getWidth() - etiketGenislik - sagBosluk - 20);
            int satirYukseklik = Math.min(32, Math.max(20, (getHeight() - 56) / Math.max(1, veri.size())));

            g2.setFont(new Font("Segoe UI", Font.PLAIN, 11));
            for (Map.Entry<String, Integer> e : veri.entrySet()) {
                int deger = e.getValue();
                int barW = (int) Math.round((deger / (double) max) * barAlani);

                g2.setColor(Tema.METIN);
                String ad = e.getKey().length() > 16 ? e.getKey().substring(0, 15) + "…" : e.getKey();
                g2.drawString(ad, 14, y + 13);

                // Koyu obsidian arka iz
                g2.setColor(new Color(26, 36, 54));
                g2.fillRoundRect(etiketGenislik, y + 2, barAlani, 14, 7, 7);

                // Degrade parlak cubuk
                if (barW > 0) {
                    int gw = Math.max(6, barW);
                    g2.setPaint(new GradientPaint(etiketGenislik, y, cubukRengi, etiketGenislik + gw, y, cubukRengi.brighter()));
                    g2.fillRoundRect(etiketGenislik, y + 2, gw, 14, 7, 7);
                }

                // Sayisal deger
                g2.setFont(Tema.KUCUK_KALIN);
                g2.setColor(Tema.METIN);
                g2.drawString(String.valueOf(deger), etiketGenislik + barAlani + 8, y + 13);
                g2.setFont(new Font("Segoe UI", Font.PLAIN, 11));

                y += satirYukseklik;
            }
            g2.dispose();
        }
    }
}
