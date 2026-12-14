package afet112.gui;

import afet112.exception.GecersizVeriException;
import afet112.model.BinaHasarDurumu;
import afet112.model.Bolge;
import afet112.model.HasarliBina;
import afet112.service.UygulamaBaglami;
import afet112.util.ZamanUtil;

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
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.Consumer;

/**
 * Deprem sonrasi ilcelerdeki yikik ve hasarli binalarin tam liste, filtreleme,
 * manuel kayit, tahliye/kurtarma guncelleme ve uydu haritasina odaklanma ekrani.
 */
public class HasarliBinalarPaneli extends JPanel {

    private final Frame anaPencere;
    private final UygulamaBaglami baglam;
    private final Consumer<HasarliBina> haritadaGoster;

    private final JLabel lblYikik = new JLabel("0");
    private final JLabel lblAgir = new JLabel("0");
    private final JLabel lblOrta = new JLabel("0");
    private final JLabel lblTahliye = new JLabel("0");
    private final JLabel lblMahsur = new JLabel("0");

    private final JComboBox<Object> cmbIlce = new JComboBox<>();
    private final JComboBox<Object> cmbDurum = new JComboBox<>();
    private final JTextField txtAra = new JTextField(16);

    private final DefaultTableModel model;
    private final JTable tablo;
    private List<HasarliBina> binalar = List.of();

    public HasarliBinalarPaneli(Frame anaPencere, UygulamaBaglami baglam, Consumer<HasarliBina> haritadaGoster) {
        this.anaPencere = anaPencere;
        this.baglam = baglam;
        this.haritadaGoster = haritadaGoster;

        setLayout(new BorderLayout(10, 10));
        setBackground(Tema.ARKA_PLAN);
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        // 1) Ust 5'li enkaz & bina KPI seridi
        JPanel kpi = new JPanel(new GridLayout(1, 5, 10, 0));
        kpi.setOpaque(false);
        kpi.add(Tema.kpiKarti("YIKIK (ENKAZ)", lblYikik, "Acil arama-kurtarma", Ikonlar.Tur.OLAY, Tema.KIRMIZI));
        kpi.add(Tema.kpiKarti("AĞIR HASARLI", lblAgir, "Tahliye & güçlendirme", Ikonlar.Tur.BINA, Tema.TURUNCU));
        kpi.add(Tema.kpiKarti("ORTA HASARLI", lblOrta, "Hasar tespit kontrolü", Ikonlar.Tur.BINA, Tema.SARI));
        kpi.add(Tema.kpiKarti("TAHLİYE EDİLDİ", lblTahliye, "Kurtarma tamamlanan", Ikonlar.Tur.EKIP, Tema.YESIL));
        kpi.add(Tema.kpiKarti("TOPLAM MAHSUR", lblMahsur, "Kurtarılmayı bekleyen kişi", Ikonlar.Tur.KULLANICI, Tema.TEAL));
        add(kpi, BorderLayout.NORTH);

        // 2) Orta tablo karti + filtre/aksiyon cubugu
        JPanel kart = Tema.kartPanel(10);

        JPanel ustBar = new JPanel(new BorderLayout(8, 8));
        ustBar.setOpaque(false);

        JPanel filtreler = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        filtreler.setOpaque(false);
        cmbIlce.addItem("Tüm İlçeler");
        for (Bolge b : baglam.getBolgeDao().tumunuGetir()) {
            cmbIlce.addItem(b);
        }
        cmbDurum.addItem("Tüm Durumlar");
        for (BinaHasarDurumu d : BinaHasarDurumu.values()) {
            cmbDurum.addItem(d);
        }
        txtAra.setToolTipText("Bina adı ile ara...");

        filtreler.add(new JLabel("İlçe:"));
        filtreler.add(cmbIlce);
        filtreler.add(new JLabel("Durum:"));
        filtreler.add(cmbDurum);
        filtreler.add(new JLabel("Ara:"));
        filtreler.add(txtAra);

        JPanel aksiyonlar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        aksiyonlar.setOpaque(false);
        JButton btnHarita = Tema.birincilButon("Uydu Haritada Göster");
        JButton btnOlay = Tema.ikincilButon("Bağlı Olayı Aç");
        JButton btnTahliye = Tema.basariButon("Tahliye Edildi");
        JButton btnEkle = Tema.ikincilButon("+ Bina Ekle");
        JButton btnSil = Tema.acilButon("Sil");
        JButton btnTemizle = Tema.ikincilButon("Tümünü Temizle");

        btnHarita.addActionListener(e -> haritadaGosterSecili());
        btnOlay.addActionListener(e -> bagliOlayAc());
        btnTahliye.addActionListener(e -> tahliyeEt());
        btnEkle.addActionListener(e -> yeniBinaDialoguAc());
        btnSil.addActionListener(e -> binaSil());
        btnTemizle.addActionListener(e -> tumBinalariTemizle());

        aksiyonlar.add(btnHarita);
        aksiyonlar.add(btnOlay);
        aksiyonlar.add(btnTahliye);
        aksiyonlar.add(btnEkle);
        aksiyonlar.add(btnSil);
        aksiyonlar.add(btnTemizle);

        ustBar.add(filtreler, BorderLayout.WEST);
        ustBar.add(aksiyonlar, BorderLayout.EAST);

        model = new DefaultTableModel(
                new String[]{"ID", "Bina Adı", "İlçe", "Kat", "Hasar Durumu", "Mahsur Kişi", "Bağlı Olay", "Kayıt Zamanı"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        tablo = Tema.bosMesajliTablo(model,
                "Şu an kayıtlı hasarlı veya yıkık bina yok.\nYukarıdan 'Deprem Tatbikatı' başlatın veya '+ Bina Ekle' ile manuel ekleyin.");
        tablo.getColumnModel().getColumn(0).setPreferredWidth(45);
        tablo.getColumnModel().getColumn(1).setPreferredWidth(180);
        tablo.getColumnModel().getColumn(3).setPreferredWidth(45);
        tablo.getColumnModel().getColumn(4).setCellRenderer(Tema.rozetRenderer());
        tablo.getColumnModel().getColumn(4).setPreferredWidth(145);

        tablo.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) haritadaGosterSecili();
            }
        });

        kart.add(ustBar, BorderLayout.NORTH);
        kart.add(Tema.kaydirma(tablo), BorderLayout.CENTER);
        add(kart, BorderLayout.CENTER);

        cmbIlce.addActionListener(e -> tabloyuDoldur());
        cmbDurum.addActionListener(e -> tabloyuDoldur());
        txtAra.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { tabloyuDoldur(); }
            @Override public void removeUpdate(DocumentEvent e) { tabloyuDoldur(); }
            @Override public void changedUpdate(DocumentEvent e) { tabloyuDoldur(); }
        });

        verileriYenile();
    }

    public void filtreBolgeSec(Bolge bolge) {
        if (bolge == null) {
            cmbIlce.setSelectedIndex(0);
        } else {
            cmbIlce.setSelectedItem(bolge);
        }
        verileriYenile();
    }

    public void verileriYenile() {
        binalar = baglam.getDepremTatbikatiServisi().tumHasarliBinalar();

        long yikik = binalar.stream().filter(b -> b.getDurum() == BinaHasarDurumu.YIKIK).count();
        long agir = binalar.stream().filter(b -> b.getDurum() == BinaHasarDurumu.AGIR_HASARLI).count();
        long orta = binalar.stream().filter(b -> b.getDurum() == BinaHasarDurumu.ORTA_HASARLI).count();
        long tahliye = binalar.stream().filter(b -> b.getDurum() == BinaHasarDurumu.TAHLIYE_EDILDI).count();
        int mahsur = binalar.stream()
                .filter(b -> b.getDurum().aktifHasarMi())
                .mapToInt(HasarliBina::getMahsurKisi)
                .sum();

        lblYikik.setText(String.valueOf(yikik));
        lblAgir.setText(String.valueOf(agir));
        lblOrta.setText(String.valueOf(orta));
        lblTahliye.setText(String.valueOf(tahliye));
        lblMahsur.setText(mahsur + " kişi");

        tabloyuDoldur();
    }

    private void tabloyuDoldur() {
        Object secIlce = cmbIlce.getSelectedItem();
        Object secDurum = cmbDurum.getSelectedItem();
        String ara = txtAra.getText().trim().toLowerCase();

        model.setRowCount(0);
        for (HasarliBina b : binalar) {
            if (secIlce instanceof Bolge bol && (b.getBolge() == null || !b.getBolge().equals(bol))) continue;
            if (secDurum instanceof BinaHasarDurumu d && b.getDurum() != d) continue;
            if (!ara.isEmpty() && !b.getBinaAdi().toLowerCase().contains(ara)) continue;

            model.addRow(new Object[]{
                    b.getId(),
                    b.getBinaAdi(),
                    b.getBolge() != null ? b.getBolge().getAd() : "-",
                    b.getKatSayisi(),
                    b.getDurum(),
                    b.getMahsurKisi() > 0 ? b.getMahsurKisi() + " kişi" : "-",
                    b.getOlayId() != null ? "#" + b.getOlayId() : "(Manuel)",
                    ZamanUtil.saat(b.getKayitZamani())
            });
        }
    }

    private HasarliBina seciliBina() {
        int r = tablo.getSelectedRow();
        if (r < 0) {
            Tema.uyariGoster(this, "Lütfen listeden bir bina seçin.");
            return null;
        }
        int id = (Integer) model.getValueAt(tablo.convertRowIndexToModel(r), 0);
        return binalar.stream().filter(b -> b.getId() == id).findFirst().orElse(null);
    }

    private void haritadaGosterSecili() {
        HasarliBina b = seciliBina();
        if (b != null && haritadaGoster != null) {
            haritadaGoster.accept(b);
        }
    }

    private void bagliOlayAc() {
        HasarliBina b = seciliBina();
        if (b == null) return;
        if (b.getOlayId() == null) {
            Tema.bilgiGoster(this, "Bu bina manuel eklenmiştir; bağlı bir olay kaydı bulunmamaktadır.");
            return;
        }
        new OlayDetayDialog(anaPencere, baglam, b.getOlayId()).setVisible(true);
        verileriYenile();
    }

    private void tahliyeEt() {
        HasarliBina b = seciliBina();
        if (b == null) return;
        if (!b.getDurum().aktifHasarMi()) {
            Tema.bilgiGoster(this, "Bu bina zaten tahliye edildi olarak işaretlenmiş.");
            return;
        }
        baglam.getDepremTatbikatiServisi().binaTahliyeEt(b.getId());
        verileriYenile();
    }

    private void binaSil() {
        HasarliBina b = seciliBina();
        if (b == null) return;
        if (!Tema.onayIste(this, b.getBinaAdi() + " kaydı silinsin mi?")) return;
        baglam.getDepremTatbikatiServisi().binaSil(b.getId());
        verileriYenile();
    }

    private void tumBinalariTemizle() {
        if (binalar.isEmpty()) {
            Tema.bilgiGoster(this, "Temizlenecek bina kaydı bulunmuyor.");
            return;
        }
        if (!Tema.onayIste(this, "Listedeki tüm hasarlı ve tahliye edilmiş bina kayıtları temizlensin mi?")) return;
        baglam.getDepremTatbikatiServisi().hasarliBinalariTemizle();
        verileriYenile();
    }

    private void yeniBinaDialoguAc() {
        JComboBox<Bolge> cmbBolge = new JComboBox<>();
        for (Bolge b : baglam.getBolgeDao().tumunuGetir()) cmbBolge.addItem(b);
        JTextField txtAd = new JTextField(16);
        JSpinner spnKat = new JSpinner(new SpinnerNumberModel(5, 1, 40, 1));
        JComboBox<BinaHasarDurumu> cmbHasar = new JComboBox<>(new BinaHasarDurumu[]{
                BinaHasarDurumu.YIKIK, BinaHasarDurumu.AGIR_HASARLI, BinaHasarDurumu.ORTA_HASARLI
        });
        JSpinner spnMahsur = new JSpinner(new SpinnerNumberModel(4, 0, 100, 1));

        JPanel form = new JPanel(new GridLayout(5, 2, 8, 8));
        form.add(new JLabel("İlçe:")); form.add(cmbBolge);
        form.add(new JLabel("Bina Adı *:")); form.add(txtAd);
        form.add(new JLabel("Kat Sayısı:")); form.add(spnKat);
        form.add(new JLabel("Hasar Durumu:")); form.add(cmbHasar);
        form.add(new JLabel("Tahmini Mahsur Kişi:")); form.add(spnMahsur);

        if (JOptionPane.showConfirmDialog(this, form, "Hasarlı / Yıkık Bina Kaydı Ekle",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                baglam.getDepremTatbikatiServisi().manuelBinaHasariEkle(
                        (Bolge) cmbBolge.getSelectedItem(),
                        txtAd.getText(),
                        (Integer) spnKat.getValue(),
                        (BinaHasarDurumu) cmbHasar.getSelectedItem(),
                        (Integer) spnMahsur.getValue());
                verileriYenile();
            } catch (GecersizVeriException ex) {
                Tema.uyariGoster(this, ex.getMessage());
            }
        }
    }
}
