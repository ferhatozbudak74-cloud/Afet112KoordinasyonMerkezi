package afet112.gui;

import afet112.exception.GecersizVeriException;
import afet112.model.Bolge;
import afet112.model.ToplanmaAlani;
import afet112.service.UygulamaBaglami;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.util.List;
import java.util.function.Consumer;

/** Acil toplanma alanlari, vatandas tahliye dolulugu ve AFAD cadir kapasite yonetim ekrani. */
public class ToplanmaAlanlariPaneli extends JPanel {

    private record DolulukVerisi(int dolu, int toplam, int yuzde) {
    }

    private final UygulamaBaglami baglam;
    private final Consumer<ToplanmaAlani> haritadaOdaklan;

    private final JLabel lblAlanSayisi = new JLabel("0");
    private final JLabel lblToplamKapasite = new JLabel("0");
    private final JLabel lblYerlesen = new JLabel("0");
    private final JLabel lblCadir = new JLabel("0");

    private final DefaultTableModel model;
    private final JTable tablo;
    private List<ToplanmaAlani> alanlar = List.of();

    public ToplanmaAlanlariPaneli(UygulamaBaglami baglam, Consumer<ToplanmaAlani> haritadaOdaklan) {
        this.baglam = baglam;
        this.haritadaOdaklan = haritadaOdaklan;

        setLayout(new BorderLayout(10, 10));
        setBackground(Tema.ARKA_PLAN);
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        JPanel kpi = new JPanel(new GridLayout(1, 4, 12, 0));
        kpi.setOpaque(false);
        kpi.add(Tema.kpiKarti("TOPLAM ALAN", lblAlanSayisi, "Aktif toplanma merkezi", Ikonlar.Tur.TOPLANMA, Tema.YESIL));
        kpi.add(Tema.kpiKarti("TOPLAM KAPASİTE", lblToplamKapasite, "Barınma kişi kapasitesi", Ikonlar.Tur.TAKIP, Tema.CAMGOBEGI));
        kpi.add(Tema.kpiKarti("YERLEŞTİRİLEN VATANDAŞ", lblYerlesen, "Tahliye sonrası barınan", Ikonlar.Tur.KULLANICI, Tema.TURUNCU));
        kpi.add(Tema.kpiKarti("KURULU ÇADIR", lblCadir, "AFAD çadır envanteri", Ikonlar.Tur.BINA, Tema.MOR));
        add(kpi, BorderLayout.NORTH);

        model = new DefaultTableModel(
                new String[]{"ID", "Toplanma Alanı", "İlçe", "Doluluk Durumu", "Boş Kapasite", "Kurulu Çadır"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        tablo = new JTable(model);
        Tema.tabloBicimlendir(tablo);
        tablo.getColumnModel().getColumn(0).setPreferredWidth(42);
        tablo.getColumnModel().getColumn(1).setPreferredWidth(250);
        tablo.getColumnModel().getColumn(3).setPreferredWidth(210);
        tablo.getColumnModel().getColumn(3).setCellRenderer(new DolulukBarRenderer());

        JPanel ust = new JPanel(new BorderLayout());
        ust.setOpaque(false);
        ust.add(Tema.bolumBasligi("İstanbul Acil Toplanma Alanları & Vatandaş Tahliye Yönetimi"), BorderLayout.WEST);

        JPanel butonlar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        butonlar.setOpaque(false);
        JButton btnHarita = Tema.birincilButon("Haritada Göster");
        JButton btnCadir = Tema.basariButon("+50 Çadır Kur (AFAD)");
        JButton btnSifirla = Tema.ikincilButon("Dolulukları Sıfırla");
        JButton btnEkle = Tema.ikincilButon("+ Yeni Alan");

        btnHarita.addActionListener(e -> {
            ToplanmaAlani a = secili();
            if (a != null && haritadaOdaklan != null) haritadaOdaklan.accept(a);
        });
        btnCadir.addActionListener(e -> cadirKur());
        btnSifirla.addActionListener(e -> {
            if (baglam.getToplanmaAlaniServisi() != null
                    && Tema.onayIste(this, "Tüm toplanma alanlarındaki doluluklar sıfırlansın mı?")) {
                baglam.getToplanmaAlaniServisi().tumAlanlariSifirla();
                verileriYenile();
            }
        });
        btnEkle.addActionListener(e -> yeniAlanFormuAc());

        butonlar.add(btnHarita);
        butonlar.add(btnCadir);
        butonlar.add(btnSifirla);
        butonlar.add(btnEkle);
        ust.add(butonlar, BorderLayout.EAST);

        JPanel kart = Tema.kartPanel(10);
        kart.add(ust, BorderLayout.NORTH);
        kart.add(Tema.kaydirma(tablo), BorderLayout.CENTER);
        add(kart, BorderLayout.CENTER);

        verileriYenile();
    }

    public final void verileriYenile() {
        if (baglam.getToplanmaAlaniServisi() == null) return;
        alanlar = baglam.getToplanmaAlaniServisi().tumAlanlar();
        int toplamKap = 0, yerlesen = 0, cadir = 0;

        model.setRowCount(0);
        for (ToplanmaAlani a : alanlar) {
            toplamKap += a.getKapasite();
            yerlesen += a.getDoluKisi();
            cadir += a.getCadirSayisi();
            model.addRow(new Object[]{
                    a.getId(),
                    a.getAd(),
                    a.getBolge(),
                    new DolulukVerisi(a.getDoluKisi(), a.getKapasite(), a.dolulukYuzdesi()),
                    a.bosKapasite() + " kişi",
                    a.getCadirSayisi() + " çadır"
            });
        }

        lblAlanSayisi.setText(String.valueOf(alanlar.size()));
        lblToplamKapasite.setText(String.valueOf(toplamKap));
        lblYerlesen.setText(String.valueOf(yerlesen));
        lblCadir.setText(String.valueOf(cadir));
    }

    private ToplanmaAlani secili() {
        int r = tablo.getSelectedRow();
        if (r < 0) {
            Tema.uyariGoster(this, "Lütfen listeden bir toplanma alanı seçin.");
            return null;
        }
        int id = (Integer) model.getValueAt(tablo.convertRowIndexToModel(r), 0);
        return alanlar.stream().filter(a -> a.getId() == id).findFirst().orElse(null);
    }

    private void cadirKur() {
        ToplanmaAlani a = secili();
        if (a == null || baglam.getToplanmaAlaniServisi() == null) return;
        try {
            baglam.getToplanmaAlaniServisi().manuelCadirKur(a.getId(), 50);
            verileriYenile();
        } catch (GecersizVeriException ex) {
            Tema.uyariGoster(this, ex.getMessage());
        }
    }

    private void yeniAlanFormuAc() {
        if (baglam.getToplanmaAlaniServisi() == null) return;
        JTextField txtAd = new JTextField(20);
        JComboBox<Bolge> cmbBolge = new JComboBox<>();
        for (Bolge b : baglam.getBolgeDao().tumunuGetir()) cmbBolge.addItem(b);
        JSpinner spnKap = new JSpinner(new SpinnerNumberModel(350, 50, 5000, 50));
        JSpinner spnCadir = new JSpinner(new SpinnerNumberModel(15, 0, 500, 5));

        JPanel form = new JPanel(new GridLayout(4, 2, 8, 8));
        form.add(new JLabel("Alan Adı *:"));      form.add(txtAd);
        form.add(new JLabel("İlçe *:"));          form.add(cmbBolge);
        form.add(new JLabel("Kapasite (kişi):")); form.add(spnKap);
        form.add(new JLabel("Başlangıç Çadır:")); form.add(spnCadir);

        if (JOptionPane.showConfirmDialog(this, form, "Yeni Toplanma Alanı Ekle",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                baglam.getToplanmaAlaniServisi().yeniAlanEkle(
                        txtAd.getText(), (Bolge) cmbBolge.getSelectedItem(),
                        (Integer) spnKap.getValue(), (Integer) spnCadir.getValue());
                verileriYenile();
            } catch (GecersizVeriException ex) {
                Tema.uyariGoster(this, ex.getMessage());
            } catch (RuntimeException ex) {
                Tema.hataGoster(this, ex.getMessage());
            }
        }
    }

    private static class DolulukBarRenderer extends JPanel implements TableCellRenderer {
        private DolulukVerisi veri = new DolulukVerisi(0, 1, 0);

        DolulukBarRenderer() {
            setOpaque(true);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus, int row, int col) {
            setBackground(isSelected
                    ? table.getSelectionBackground()
                    : (row % 2 == 0 ? Tema.KART_YUZEY : Tema.TABLO_ZEBRA));
            if (value instanceof DolulukVerisi v) {
                this.veri = v;
            }
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int px = 8, py = 6;
            int w = Math.max(10, getWidth() - px * 2);
            int h = Math.max(12, getHeight() - py * 2);

            g2.setColor(new Color(30, 41, 59));
            g2.fillRoundRect(px, py, w, h, 8, 8);

            Color renk = veri.yuzde() >= 85 ? Tema.KIRMIZI : (veri.yuzde() >= 55 ? Tema.TURUNCU : Tema.YESIL);
            int dw = (int) Math.round(w * (veri.yuzde() / 100.0));
            if (dw > 0) {
                g2.setColor(renk);
                g2.fillRoundRect(px, py, Math.max(8, dw), h, 8, 8);
            }

            String metin = veri.dolu() + " / " + veri.toplam() + " (%" + veri.yuzde() + ")";
            g2.setFont(Tema.KUCUK_KALIN);
            FontMetrics fm = g2.getFontMetrics();
            int tx = px + (w - fm.stringWidth(metin)) / 2;
            int ty = py + (h + fm.getAscent() - fm.getDescent()) / 2;
            g2.setColor(Color.WHITE);
            g2.drawString(metin, tx, ty);
            g2.dispose();
        }
    }
}
