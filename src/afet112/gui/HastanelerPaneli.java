package afet112.gui;

import afet112.exception.GecersizVeriException;
import afet112.model.Bolge;
import afet112.model.Hastane;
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

/** Hastane acil servis yatak kapasiteleri, canli doluluk barlari ve taburcu yonetim ekrani. */
public class HastanelerPaneli extends JPanel {

    private record DolulukVerisi(int dolu, int toplam, int yuzde) {
    }

    private final UygulamaBaglami baglam;

    private final JLabel lblHastaneSayisi = new JLabel("0");
    private final JLabel lblToplamYatak = new JLabel("0");
    private final JLabel lblDoluYatak = new JLabel("0");
    private final JLabel lblBosYatak = new JLabel("0");

    private final DefaultTableModel model;
    private final JTable tablo;
    private List<Hastane> hastaneler = List.of();

    public HastanelerPaneli(UygulamaBaglami baglam) {
        this.baglam = baglam;

        setLayout(new BorderLayout(10, 10));
        setBackground(Tema.ARKA_PLAN);
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        // KPI kartlari
        JPanel kpi = new JPanel(new GridLayout(1, 4, 12, 0));
        kpi.setOpaque(false);
        kpi.add(Tema.kpiKarti("TOPLAM HASTANE", lblHastaneSayisi, "Acil ağına bağlı merkez", Ikonlar.Tur.HASTANE, Tema.CAMGOBEGI));
        kpi.add(Tema.kpiKarti("TOPLAM ACİL YATAK", lblToplamYatak, "Toplam acil kapasite", Ikonlar.Tur.TAKIP, Tema.MAVI));
        kpi.add(Tema.kpiKarti("DOLU YATAK", lblDoluYatak, "Aktif tedavi gören hasta", Ikonlar.Tur.OLAY, Tema.TURUNCU));
        kpi.add(Tema.kpiKarti("MÜSAİT (BOŞ) YATAK", lblBosYatak, "Yeni nakle hazır yatak", Ikonlar.Tur.EKIP, Tema.TURKUAZ));
        add(kpi, BorderLayout.NORTH);

        // Tablo karti
        model = new DefaultTableModel(
                new String[]{"ID", "Hastane Adı", "Bölge", "Acil Servis Doluluğu", "Boş Yatak", "Telefon"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        tablo = new JTable(model);
        Tema.tabloBicimlendir(tablo);
        tablo.getColumnModel().getColumn(0).setPreferredWidth(40);
        tablo.getColumnModel().getColumn(1).setPreferredWidth(260);
        tablo.getColumnModel().getColumn(3).setPreferredWidth(210);
        tablo.getColumnModel().getColumn(3).setCellRenderer(new DolulukBarRenderer());

        JPanel ust = new JPanel(new BorderLayout());
        ust.setOpaque(false);
        ust.add(Tema.bolumBasligi("Hastaneler & Acil Servis Kapasitesi (Kısıtlı Dijkstra Nakli)"), BorderLayout.WEST);

        JPanel butonlar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        butonlar.setOpaque(false);
        JButton btnTaburcu = Tema.basariButon("Hasta Taburcu Et (-1)");
        JButton btnBosalt = Tema.ikincilButon("Tümünü Boşalt");
        JButton btnDuzenle = Tema.ikincilButon("Düzenle");
        JButton btnSil = Tema.acilButon("Sil");
        JButton btnEkle = Tema.birincilButon("+ Yeni Hastane");

        btnTaburcu.addActionListener(e -> taburcuEt());
        btnBosalt.addActionListener(e -> {
            if (Tema.onayIste(this, "Tüm hastanelerdeki dolu yataklar sıfırlansın mı?")) {
                baglam.getHastaneServisi().tumYataklariBosalt();
                verileriYenile();
            }
        });
        btnDuzenle.addActionListener(e -> {
            Hastane h = secili();
            if (h != null) formAc(h);
        });
        btnSil.addActionListener(e -> sil());
        btnEkle.addActionListener(e -> formAc(null));

        butonlar.add(btnTaburcu);
        butonlar.add(btnBosalt);
        butonlar.add(btnDuzenle);
        butonlar.add(btnSil);
        butonlar.add(btnEkle);
        ust.add(butonlar, BorderLayout.EAST);

        JPanel kart = Tema.kartPanel(10);
        kart.add(ust, BorderLayout.NORTH);
        kart.add(Tema.kaydirma(tablo), BorderLayout.CENTER);
        add(kart, BorderLayout.CENTER);

        verileriYenile();
    }

    public void verileriYenile() {
        hastaneler = baglam.getHastaneServisi().tumHastaneler();
        int toplam = 0, dolu = 0;

        model.setRowCount(0);
        for (Hastane h : hastaneler) {
            toplam += h.getToplamYatak();
            dolu += h.getDoluYatak();
            model.addRow(new Object[]{
                    h.getId(),
                    h.getAd(),
                    h.getBolge(),
                    new DolulukVerisi(h.getDoluYatak(), h.getToplamYatak(), h.dolulukYuzdesi()),
                    h.bosYatak() + " yatak",
                    h.getTelefon() == null ? "-" : h.getTelefon()
            });
        }

        lblHastaneSayisi.setText(String.valueOf(hastaneler.size()));
        lblToplamYatak.setText(String.valueOf(toplam));
        lblDoluYatak.setText(String.valueOf(dolu));
        lblBosYatak.setText(String.valueOf(Math.max(0, toplam - dolu)));
    }

    private Hastane secili() {
        int r = tablo.getSelectedRow();
        if (r < 0) {
            Tema.uyariGoster(this, "Lütfen bir hastane seçin.");
            return null;
        }
        int id = (Integer) model.getValueAt(tablo.convertRowIndexToModel(r), 0);
        return hastaneler.stream().filter(h -> h.getId() == id).findFirst().orElse(null);
    }

    private void taburcuEt() {
        Hastane h = secili();
        if (h == null) return;
        if (h.getDoluYatak() == 0) {
            Tema.bilgiGoster(this, h.getAd() + " acil servisinde taburcu edilecek hasta yok.");
            return;
        }
        baglam.getHastaneServisi().hastaTaburcuEt(h.getId(), 1);
        verileriYenile();
    }

    private void formAc(Hastane mevcut) {
        JTextField txtAd = new JTextField(mevcut == null ? "" : mevcut.getAd(), 22);
        JComboBox<Bolge> cmbBolge = new JComboBox<>();
        for (Bolge b : baglam.getBolgeDao().tumunuGetir()) cmbBolge.addItem(b);
        JSpinner spnToplam = new JSpinner(new SpinnerNumberModel(mevcut == null ? 25 : mevcut.getToplamYatak(), 1, 500, 1));
        JSpinner spnDolu = new JSpinner(new SpinnerNumberModel(mevcut == null ? 0 : mevcut.getDoluYatak(), 0, 500, 1));
        JTextField txtTel = new JTextField(mevcut == null || mevcut.getTelefon() == null ? "" : mevcut.getTelefon(), 18);

        if (mevcut != null) cmbBolge.setSelectedItem(mevcut.getBolge());

        JPanel form = new JPanel(new GridLayout(5, 2, 8, 8));
        form.add(new JLabel("Hastane Adı *:"));   form.add(txtAd);
        form.add(new JLabel("Bölge (İlçe) *:"));  form.add(cmbBolge);
        form.add(new JLabel("Toplam Yatak *:"));  form.add(spnToplam);
        form.add(new JLabel("Dolu Yatak:"));      form.add(spnDolu);
        form.add(new JLabel("Telefon:"));         form.add(txtTel);

        String baslik = mevcut == null ? "Yeni Hastane Ekle" : "Hastane Düzenle";
        if (JOptionPane.showConfirmDialog(this, form, baslik,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                if (mevcut == null) {
                    baglam.getHastaneServisi().hastaneEkle(txtAd.getText(), (Bolge) cmbBolge.getSelectedItem(),
                            (Integer) spnToplam.getValue(), (Integer) spnDolu.getValue(), txtTel.getText());
                } else {
                    mevcut.setAd(txtAd.getText());
                    mevcut.setBolge((Bolge) cmbBolge.getSelectedItem());
                    mevcut.setToplamYatak((Integer) spnToplam.getValue());
                    mevcut.setDoluYatak((Integer) spnDolu.getValue());
                    mevcut.setTelefon(txtTel.getText());
                    baglam.getHastaneServisi().hastaneGuncelle(mevcut);
                }
                verileriYenile();
            } catch (GecersizVeriException ex) {
                Tema.uyariGoster(this, ex.getMessage());
            } catch (RuntimeException ex) {
                Tema.hataGoster(this, ex.getMessage());
            }
        }
    }

    private void sil() {
        Hastane h = secili();
        if (h == null) return;
        if (!Tema.onayIste(this, "'" + h.getAd() + "' silinsin mi?")) return;
        baglam.getHastaneServisi().hastaneSil(h.getId());
        verileriYenile();
    }

    /** Hastane doluluk oranini yesil/sari/kirmizi cubuk olarak cizer. */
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

            Color renk = veri.yuzde() >= 85 ? Tema.KIRMIZI : (veri.yuzde() >= 60 ? Tema.TURUNCU : Tema.YESIL);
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
