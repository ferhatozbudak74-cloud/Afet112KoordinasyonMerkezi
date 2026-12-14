package afet112.gui;

import afet112.exception.GecersizVeriException;
import afet112.exception.MusaitEkipYokException;
import afet112.model.EkipTuru;
import afet112.model.Gorevlendirme;
import afet112.model.OlayLog;
import afet112.model.olay.Olay;
import afet112.service.UygulamaBaglami;
import afet112.service.YonlendirmeServisi;
import afet112.util.ZamanUtil;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Secilen bir olayin tam raporunu, gorevlendirilen ekipleri ve MySQL Trigger zaman cizelgesini gosterir. */
public class OlayDetayDialog extends JDialog {

    private record TimelineAdim(LocalDateTime zaman, String baslik, String kaynak, String aciklama, Color renk) {
    }

    private final UygulamaBaglami baglam;
    private final int olayId;
    private Olay olay;

    private final JTextArea txtRapor = new JTextArea();
    private final JTextArea txtTalimat = new JTextArea();
    private final JLabel lblEksik = new JLabel();
    private final DefaultTableModel gorevModel;
    private final DefaultTableModel logModel;
    private final ZamanCizelgesiPaneli timelinePanel = new ZamanCizelgesiPaneli();
    private final JComboBox<YonlendirmeServisi.EkipSecenegi> cmbManuelEkip = new JComboBox<>();

    private final JButton btnOtoAta = Tema.birincilButon("Eksik Ekipleri Otomatik Ata (Dijkstra)");
    private final JButton btnManuelAta = Tema.basariButon("Seçili Ekibi Gönder");
    private final JButton btnTamamla = Tema.ikincilButon("Tamamlandı İşaretle");
    private final JButton btnIptal = Tema.ikincilButon("Olayı İptal Et");

    public OlayDetayDialog(Frame sahip, UygulamaBaglami baglam, int olayId) {
        this(sahip, baglam, olayId, false);
    }

    public OlayDetayDialog(Frame sahip, UygulamaBaglami baglam, int olayId, boolean triggerSekmesiAc) {
        super(sahip, "Olay #" + olayId + " Detay & Yönlendirme", true);
        this.baglam = baglam;
        this.olayId = olayId;

        setLayout(new BorderLayout(10, 10));
        getContentPane().setBackground(Tema.ARKA_PLAN);

        // Sol: rapor ve talimat
        txtRapor.setEditable(false);
        txtRapor.setFont(Tema.MONO);
        txtRapor.setBackground(Tema.KART_YUZEY);
        txtRapor.setForeground(Tema.METIN);
        txtRapor.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        txtTalimat.setEditable(false);
        txtTalimat.setFont(Tema.NORMAL);
        txtTalimat.setLineWrap(true);
        txtTalimat.setWrapStyleWord(true);
        txtTalimat.setBackground(Tema.SARI_ACIK);
        txtTalimat.setForeground(Tema.METIN);
        txtTalimat.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

        JPanel sol = new JPanel(new BorderLayout(8, 8));
        sol.setOpaque(false);
        JPanel raporKart = Tema.kartPanel(10);
        raporKart.add(Tema.bolumBasligi("Olay Raporu"), BorderLayout.NORTH);
        raporKart.add(Tema.kaydirma(txtRapor), BorderLayout.CENTER);

        JPanel talimatKart = Tema.kartPanel(10);
        talimatKart.add(Tema.bolumBasligi("Operatör Güvenlik Talimatı"), BorderLayout.NORTH);
        talimatKart.add(Tema.kaydirma(txtTalimat), BorderLayout.CENTER);
        talimatKart.setPreferredSize(new Dimension(340, 145));

        sol.add(raporKart, BorderLayout.CENTER);
        sol.add(talimatKart, BorderLayout.SOUTH);

        // Sag: gorevlendirmeler ve manuel atama
        gorevModel = new DefaultTableModel(
                new String[]{"Ekip", "Tür", "Mesafe", "Atama", "Varış", "Bitiş", "Nakil Hastanesi"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        JTable tblGorev = new JTable(gorevModel);
        Tema.tabloBicimlendir(tblGorev);

        JPanel sag = Tema.kartPanel(10);
        JPanel sagUst = new JPanel(new BorderLayout(4, 4));
        sagUst.setOpaque(false);
        sagUst.add(Tema.bolumBasligi("Görevlendirilen Ekipler"), BorderLayout.NORTH);
        lblEksik.setFont(Tema.KUCUK_KALIN);
        sagUst.add(lblEksik, BorderLayout.SOUTH);

        JPanel manuelPanel = new JPanel(new BorderLayout(8, 6));
        manuelPanel.setBackground(Tema.KART_YUZEY);
        manuelPanel.setBorder(Tema.kartKenarlik(10));
        JLabel lblManuel = new JLabel("Manuel Ekip Yönlendirme (Dijkstra mesafesine göre sıralı):");
        lblManuel.setFont(Tema.KUCUK_KALIN);
        cmbManuelEkip.setFont(Tema.MONO);
        manuelPanel.add(lblManuel, BorderLayout.NORTH);
        manuelPanel.add(cmbManuelEkip, BorderLayout.CENTER);
        manuelPanel.add(btnManuelAta, BorderLayout.EAST);

        sag.add(sagUst, BorderLayout.NORTH);
        sag.add(Tema.kaydirma(tblGorev), BorderLayout.CENTER);
        sag.add(manuelPanel, BorderLayout.SOUTH);

        // Sag 2. sekme: MySQL Trigger tarafindan doldurulan gorsel zaman cizelgesi + ham tablo
        logModel = new DefaultTableModel(
                new String[]{"Log #", "Zaman", "Eski Durum", "Yeni Durum", "Trigger Açıklaması"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        JTable tblLog = new JTable(logModel);
        Tema.tabloBicimlendir(tblLog);
        tblLog.setAutoCreateRowSorter(false);
        tblLog.getColumnModel().getColumn(0).setPreferredWidth(52);
        tblLog.getColumnModel().getColumn(1).setPreferredWidth(125);

        JPanel triggerBilgi = new JPanel(new BorderLayout(8, 0));
        triggerBilgi.setBackground(new Color(14, 54, 42));
        triggerBilgi.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Tema.YESIL, 1),
                BorderFactory.createEmptyBorder(7, 10, 7, 10)));
        JLabel lTrig = new JLabel("MySQL Trigger Canlı Kanıtı: trg_olay_eklendi & trg_olay_durum_log (olay_loglari)");
        lTrig.setFont(Tema.KUCUK_KALIN);
        lTrig.setForeground(Tema.YESIL);
        triggerBilgi.add(lTrig, BorderLayout.WEST);

        JSplitPane logBol = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                Tema.kaydirma(timelinePanel), Tema.kaydirma(tblLog));
        logBol.setResizeWeight(0.62);
        Tema.splitDuzenle(logBol);

        JPanel logPanel = Tema.kartPanel(10);
        JPanel logUst = new JPanel(new BorderLayout(0, 6));
        logUst.setOpaque(false);
        logUst.add(Tema.bolumBasligi("Olay Zaman Çizelgesi & MySQL Trigger Geçmişi"), BorderLayout.NORTH);
        logUst.add(triggerBilgi, BorderLayout.SOUTH);
        logPanel.add(logUst, BorderLayout.NORTH);
        logPanel.add(logBol, BorderLayout.CENTER);

        CardLayout sagKart = new CardLayout();
        JPanel sagIcerik = new JPanel(sagKart);
        sagIcerik.setOpaque(false);
        sagIcerik.add(sag, "EKIPLER");
        sagIcerik.add(logPanel, "LOG");

        JPanel sagKapsayici = new JPanel(new BorderLayout(0, 8));
        sagKapsayici.setOpaque(false);
        JPanel segBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        segBar.setOpaque(false);
        JButton bEkip = Tema.birincilButon("Ekipler & Yönlendirme");
        JButton bLog = Tema.ikincilButon("Zaman Çizelgesi (MySQL Trigger)");
        bEkip.addActionListener(e -> {
            sagKart.show(sagIcerik, "EKIPLER");
            Tema.segmentDurumAyarla(bEkip, true);
            Tema.segmentDurumAyarla(bLog, false);
        });
        bLog.addActionListener(e -> {
            sagKart.show(sagIcerik, "LOG");
            Tema.segmentDurumAyarla(bLog, true);
            Tema.segmentDurumAyarla(bEkip, false);
        });
        if (triggerSekmesiAc) {
            sagKart.show(sagIcerik, "LOG");
            Tema.segmentDurumAyarla(bLog, true);
            Tema.segmentDurumAyarla(bEkip, false);
        }
        segBar.add(bEkip);
        segBar.add(bLog);
        sagKapsayici.add(segBar, BorderLayout.NORTH);
        sagKapsayici.add(sagIcerik, BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, sol, sagKapsayici);
        split.setResizeWeight(0.42);
        Tema.splitDuzenle(split);
        split.setBorder(BorderFactory.createEmptyBorder(12, 12, 6, 12));
        add(split, BorderLayout.CENTER);

        // Alt aksiyon cubugu
        JPanel alt = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        alt.setBackground(Tema.KART);
        alt.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Tema.KENARLIK));

        JButton btnTxt = Tema.ikincilButon("Raporu .TXT Kaydet");
        JButton btnKapat = Tema.ikincilButon("Pencereyi Kapat");

        btnOtoAta.addActionListener(e -> otoAta());
        btnManuelAta.addActionListener(e -> manuelAta());
        btnTamamla.addActionListener(e -> tamamla());
        btnIptal.addActionListener(e -> iptalEt());
        btnTxt.addActionListener(e -> txtKaydet());
        btnKapat.addActionListener(e -> dispose());

        alt.add(btnOtoAta);
        alt.add(btnTamamla);
        alt.add(btnIptal);
        alt.add(btnTxt);
        alt.add(btnKapat);
        add(alt, BorderLayout.SOUTH);

        verileriYukle();
        setSize(980, 580);
        setLocationRelativeTo(sahip);
    }

    private void verileriYukle() {
        olay = baglam.getOlayServisi().idIleGetir(olayId).orElse(null);
        if (olay == null) {
            dispose();
            return;
        }
        txtRapor.setText(olay.raporOlustur());
        txtRapor.setCaretPosition(0);
        txtTalimat.setText(olay.getGuvenlikTalimati());
        txtTalimat.setCaretPosition(0);

        gorevModel.setRowCount(0);
        List<Gorevlendirme> gorevList = baglam.getOlayServisi().gorevlendirmeler(olayId);
        for (Gorevlendirme g : gorevList) {
            gorevModel.addRow(new Object[]{
                    g.getEkipKodu(),
                    g.getEkipTuru(),
                    String.format("%.1f km", g.getMesafeKm()),
                    ZamanUtil.saat(g.getAtamaZamani()),
                    ZamanUtil.saat(g.getVarisZamani()),
                    ZamanUtil.saat(g.getTamamlanmaZamani()),
                    g.getHastaneAdi() == null ? "-" : g.getHastaneAdi()
            });
        }

        logModel.setRowCount(0);
        List<OlayLog> logList = baglam.getOlayServisi().olayLoglari(olayId);
        List<TimelineAdim> adimlar = new ArrayList<>();
        for (OlayLog log : logList) {
            logModel.addRow(new Object[]{
                    "#" + log.id(),
                    ZamanUtil.tarihSaat(log.degisimZamani()),
                    log.eskiDurum() == null ? "-" : log.eskiDurum(),
                    log.yeniDurum(),
                    log.notMetni()
            });
            String baslik = log.eskiDurum() == null
                    ? "İhbar Kaydı: " + log.yeniDurum()
                    : log.eskiDurum() + " → " + log.yeniDurum();
            Color r = switch (log.yeniDurum()) {
                case "TAMAMLANDI" -> Tema.YESIL;
                case "MUDAHALE_EDILIYOR" -> Tema.TURUNCU;
                case "YONLENDIRILDI" -> Tema.CAMGOBEGI;
                case "IPTAL" -> Tema.KIRMIZI;
                default -> Tema.INDIGO;
            };
            adimlar.add(new TimelineAdim(log.degisimZamani(), baslik, "MySQL TRIGGER", log.notMetni(), r));
        }
        for (Gorevlendirme g : gorevList) {
            if (g.getVarisZamani() != null) {
                adimlar.add(new TimelineAdim(g.getVarisZamani(),
                        g.getEkipKodu() + " Olay Yerine Vardı", "SAHA",
                        String.format("%s (%.1f km)", g.getEkipTuru(), g.getMesafeKm()), Tema.TEAL));
            }
            if (g.getHastaneAdi() != null && g.getTamamlanmaZamani() != null) {
                adimlar.add(new TimelineAdim(g.getTamamlanmaZamani(),
                        g.getEkipKodu() + " Hastane Nakli", "HASTANE",
                        g.getHastaneAdi(), Tema.TURKUAZ));
            }
        }
        adimlar.sort(Comparator.comparing(a -> a.zaman() == null ? LocalDateTime.MIN : a.zaman()));
        timelinePanel.setAdimlar(adimlar);

        List<EkipTuru> eksikler = baglam.getYonlendirmeServisi().eksikEkipTurleri(olay);
        if (eksikler.isEmpty()) {
            lblEksik.setText("Tüm gerekli ekip türleri atanmış.");
            lblEksik.setForeground(Tema.YESIL);
        } else {
            lblEksik.setText("Eksik ekip türleri: " + eksikler);
            lblEksik.setForeground(Tema.KIRMIZI);
        }

        boolean aktif = olay.getDurum().aktifMi();
        btnOtoAta.setEnabled(aktif && !eksikler.isEmpty());
        btnTamamla.setEnabled(aktif);
        btnIptal.setEnabled(aktif);

        cmbManuelEkip.removeAllItems();
        if (aktif) {
            for (YonlendirmeServisi.EkipSecenegi s : baglam.getYonlendirmeServisi().musaitEkiplerMesafeyeGore(olay)) {
                cmbManuelEkip.addItem(s);
            }
        }
        btnManuelAta.setEnabled(aktif && cmbManuelEkip.getItemCount() > 0);
        cmbManuelEkip.setEnabled(aktif && cmbManuelEkip.getItemCount() > 0);
    }

    private void otoAta() {
        try {
            YonlendirmeServisi.YonlendirmeSonucu s = baglam.getYonlendirmeServisi().yonlendir(olay);
            Tema.bilgiGoster(this, s.atamalar().size() + " ekip otomatik yönlendirildi.");
            verileriYukle();
        } catch (MusaitEkipYokException ex) {
            Tema.uyariGoster(this, ex.getMessage());
        } catch (RuntimeException ex) {
            Tema.hataGoster(this, ex.getMessage());
        }
    }

    private void manuelAta() {
        YonlendirmeServisi.EkipSecenegi secim = (YonlendirmeServisi.EkipSecenegi) cmbManuelEkip.getSelectedItem();
        if (secim == null) return;
        try {
            YonlendirmeServisi.Atama atama = baglam.getYonlendirmeServisi().manuelAta(olay, secim.ekip());
            Tema.bilgiGoster(this, atama.ekip().getKod() + " yönlendirildi.\nRota: " + atama.rota());
            verileriYukle();
        } catch (GecersizVeriException ex) {
            Tema.uyariGoster(this, ex.getMessage());
            verileriYukle();
        } catch (RuntimeException ex) {
            Tema.hataGoster(this, ex.getMessage());
        }
    }

    private void tamamla() {
        if (!Tema.onayIste(this, "Olay #" + olayId + " tamamlandı olarak işaretlensin mi?")) return;
        try {
            baglam.getOlayServisi().olayTamamla(olayId);
            verileriYukle();
        } catch (GecersizVeriException ex) {
            Tema.uyariGoster(this, ex.getMessage());
        }
    }

    private void iptalEt() {
        if (!Tema.onayIste(this, "Olay #" + olayId + " iptal edilsin mi?")) return;
        try {
            baglam.getOlayServisi().olayIptalEt(olayId);
            verileriYukle();
        } catch (GecersizVeriException ex) {
            Tema.uyariGoster(this, ex.getMessage());
        }
    }

    private void txtKaydet() {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("olay_" + olayId + "_raporu.txt"));
        fc.setFileFilter(new FileNameExtensionFilter("Metin Dosyası (*.txt)", "txt"));
        if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                baglam.getRaporServisi().tekOlayRaporuYaz(olay, fc.getSelectedFile().toPath());
                Tema.bilgiGoster(this, "Rapor kaydedildi:\n" + fc.getSelectedFile().getAbsolutePath());
            } catch (IOException ex) {
                Tema.hataGoster(this, "Dosya yazılamadı: " + ex.getMessage());
            }
        }
    }

    /** MySQL Trigger ve saha kilometre taslarini dikey zaman cizelgesi olarak cizen ozel bilesen. */
    private static class ZamanCizelgesiPaneli extends JPanel {
        private List<TimelineAdim> adimlar = List.of();

        ZamanCizelgesiPaneli() {
            setBackground(Tema.KART_YUZEY);
        }

        void setAdimlar(List<TimelineAdim> adimlar) {
            this.adimlar = adimlar == null ? List.of() : List.copyOf(adimlar);
            int h = Math.max(160, this.adimlar.size() * 62 + 24);
            setPreferredSize(new Dimension(420, h));
            revalidate();
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            if (adimlar.isEmpty()) {
                g2.setFont(Tema.NORMAL);
                g2.setColor(Tema.METIN_IKINCIL);
                g2.drawString("Bu olay için henüz durum veya trigger kaydı bulunmuyor.", 20, 40);
                g2.dispose();
                return;
            }

            int xLine = 28;
            int y = 24;
            int step = 60;
            g2.setColor(Tema.KENARLIK);
            g2.setStroke(new BasicStroke(2f));
            if (adimlar.size() > 1) {
                g2.drawLine(xLine, y + 8, xLine, y + (adimlar.size() - 1) * step + 8);
            }

            int cardW = Math.max(220, getWidth() - 62);
            for (TimelineAdim a : adimlar) {
                Color r = a.renk();
                g2.setColor(new Color(r.getRed(), r.getGreen(), r.getBlue(), 60));
                g2.fillOval(xLine - 11, y - 3, 22, 22);
                g2.setColor(r);
                g2.fillOval(xLine - 6, y + 2, 12, 12);
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(1.4f));
                g2.drawOval(xLine - 6, y + 2, 12, 12);

                int cx = 50;
                int cy = y - 6;
                g2.setColor(Tema.KART);
                g2.fillRoundRect(cx, cy, cardW, 48, 8, 8);
                g2.setColor(Tema.KENARLIK);
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(cx, cy, cardW, 48, 8, 8);

                g2.setFont(Tema.KUCUK_KALIN);
                g2.setColor(r);
                g2.drawString(a.baslik(), cx + 10, cy + 17);

                // Kaynak rozeti
                String badge = a.kaynak();
                g2.setFont(new Font("Segoe UI", Font.BOLD, 9));
                int bw = g2.getFontMetrics().stringWidth(badge) + 12;
                int bx = cx + cardW - bw - 10;
                boolean trig = badge.contains("TRIGGER");
                g2.setColor(trig ? new Color(14, 54, 42) : new Color(22, 46, 82));
                g2.fillRoundRect(bx, cy + 6, bw, 15, 6, 6);
                g2.setColor(trig ? Tema.YESIL : Tema.CAMGOBEGI);
                g2.drawString(badge, bx + 6, cy + 17);

                String saat = a.zaman() != null ? ZamanUtil.saat(a.zaman()) : "--:--:--";
                String alt = saat + "  •  " + (a.aciklama() == null ? "-" : a.aciklama());
                g2.setFont(Tema.KUCUK);
                g2.setColor(Tema.METIN_IKINCIL);
                g2.drawString(alt, cx + 10, cy + 36);

                y += step;
            }
            g2.dispose();
        }
    }
}
