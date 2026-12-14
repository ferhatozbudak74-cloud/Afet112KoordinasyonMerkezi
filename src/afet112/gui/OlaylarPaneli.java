package afet112.gui;

import afet112.exception.GecersizVeriException;
import afet112.model.OlayDurumu;
import afet112.model.OlayTuru;
import afet112.model.OncelikSeviyesi;
import afet112.model.olay.Olay;
import afet112.service.UygulamaBaglami;
import afet112.util.ZamanUtil;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

/** Tum aktif ve gecmis olaylarin arama/filtreleme ve disari aktarma ekrani. */
public class OlaylarPaneli extends JPanel {

    private final Frame anaPencere;
    private final UygulamaBaglami baglam;

    private final JTextField txtAra = new JTextField(16);
    private final JComboBox<Object> cmbTur = new JComboBox<>();
    private final JComboBox<Object> cmbOncelik = new JComboBox<>();
    private final JComboBox<Object> cmbDurum = new JComboBox<>();

    private final DefaultTableModel model;
    private final JTable tablo;
    private List<Olay> tumOlaylar = List.of();

    public OlaylarPaneli(Frame anaPencere, UygulamaBaglami baglam) {
        this.anaPencere = anaPencere;
        this.baglam = baglam;

        setLayout(new BorderLayout(10, 10));
        setBackground(Tema.ARKA_PLAN);
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        // Filtre cubugu
        JPanel ust = Tema.kartPanel(10);
        JPanel filtre = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filtre.setOpaque(false);

        cmbTur.addItem("Tüm Türler");
        for (OlayTuru t : OlayTuru.values()) cmbTur.addItem(t);
        cmbOncelik.addItem("Tüm Öncelikler");
        for (OncelikSeviyesi o : OncelikSeviyesi.values()) cmbOncelik.addItem(o);
        cmbDurum.addItem("Tüm Durumlar");
        for (OlayDurumu d : OlayDurumu.values()) cmbDurum.addItem(d);

        filtre.add(new JLabel("Ara:"));
        filtre.add(txtAra);
        filtre.add(new JLabel("Tür:"));
        filtre.add(cmbTur);
        filtre.add(new JLabel("Öncelik:"));
        filtre.add(cmbOncelik);
        filtre.add(new JLabel("Durum:"));
        filtre.add(cmbDurum);

        JButton btnTemizle = Tema.ikincilButon("Filtreyi Sıfırla");
        btnTemizle.addActionListener(e -> {
            txtAra.setText("");
            cmbTur.setSelectedIndex(0);
            cmbOncelik.setSelectedIndex(0);
            cmbDurum.setSelectedIndex(0);
            tabloyuFiltrele();
        });
        filtre.add(btnTemizle);

        ust.add(filtre, BorderLayout.CENTER);
        add(ust, BorderLayout.NORTH);

        // Tablo
        model = new DefaultTableModel(
                new String[]{"#", "Tür", "Öncelik", "Bölge", "Durum", "Etkilenen", "İhbar Eden", "Tarih", "Açıklama"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        tablo = Tema.bosMesajliTablo(model, "Seçilen filtrelere uyan olay kaydı bulunamadı.");
        tablo.getColumnModel().getColumn(0).setPreferredWidth(42);
        tablo.getColumnModel().getColumn(2).setCellRenderer(Tema.rozetRenderer());
        tablo.getColumnModel().getColumn(4).setCellRenderer(Tema.rozetRenderer());
        tablo.getColumnModel().getColumn(8).setPreferredWidth(260);
        tablo.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) seciliDetayAc();
            }
        });

        JPanel orta = Tema.kartPanel(10);
        orta.add(Tema.kaydirma(tablo), BorderLayout.CENTER);
        add(orta, BorderLayout.CENTER);

        // Alt aksiyonlar
        JPanel alt = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        alt.setOpaque(false);

        JButton btnYeni = Tema.acilButon("+ Yeni İhbar");
        JButton btnDetay = Tema.birincilButon("Detay & Ekip Yönlendir");
        JButton btnIptal = Tema.ikincilButon("İptal Et");
        JButton btnCsv = Tema.ikincilButon("CSV Dışa Aktar");

        btnYeni.addActionListener(e -> {
            YeniIhbarDialog d = new YeniIhbarDialog(anaPencere, baglam);
            d.setVisible(true);
            if (d.isKaydedildi()) verileriYenile();
        });
        btnDetay.addActionListener(e -> seciliDetayAc());
        btnIptal.addActionListener(e -> seciliIptalEt());
        btnCsv.addActionListener(e -> csvAktar());

        alt.add(btnCsv);
        alt.add(btnIptal);
        alt.add(btnDetay);
        alt.add(btnYeni);
        add(alt, BorderLayout.SOUTH);

        // Filtre dinleyicileri
        cmbTur.addActionListener(e -> tabloyuFiltrele());
        cmbOncelik.addActionListener(e -> tabloyuFiltrele());
        cmbDurum.addActionListener(e -> tabloyuFiltrele());
        txtAra.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { tabloyuFiltrele(); }
            @Override public void removeUpdate(DocumentEvent e) { tabloyuFiltrele(); }
            @Override public void changedUpdate(DocumentEvent e) { tabloyuFiltrele(); }
        });

        verileriYenile();
    }

    public void verileriYenile() {
        tumOlaylar = baglam.getOlayServisi().tumOlaylar();
        tabloyuFiltrele();
    }

    private void tabloyuFiltrele() {
        String ara = txtAra.getText().trim().toLowerCase();
        Object tur = cmbTur.getSelectedItem();
        Object oncelik = cmbOncelik.getSelectedItem();
        Object durum = cmbDurum.getSelectedItem();

        model.setRowCount(0);
        for (Olay o : tumOlaylar) {
            if (tur instanceof OlayTuru t && o.getTur() != t) continue;
            if (oncelik instanceof OncelikSeviyesi oc && o.getOncelik() != oc) continue;
            if (durum instanceof OlayDurumu d && o.getDurum() != d) continue;
            if (!ara.isEmpty()) {
                String metin = (o.getId() + " " + o.getBolge() + " " + o.getAciklama() + " " + o.getIhbarEden()).toLowerCase();
                if (!metin.contains(ara)) continue;
            }
            model.addRow(new Object[]{
                    o.getId(), o.getTur(), o.getOncelik(), o.getBolge(), o.getDurum(),
                    o.getEtkilenenKisi(), o.getIhbarEden(),
                    ZamanUtil.tarihSaat(o.getOlusturmaZamani()), o.getAciklama()
            });
        }
    }

    private Integer seciliOlayId() {
        int row = tablo.getSelectedRow();
        if (row < 0) return null;
        return (Integer) model.getValueAt(tablo.convertRowIndexToModel(row), 0);
    }

    private void seciliDetayAc() {
        Integer id = seciliOlayId();
        if (id == null) {
            Tema.uyariGoster(this, "Lütfen bir olay seçin.");
            return;
        }
        new OlayDetayDialog(anaPencere, baglam, id).setVisible(true);
        verileriYenile();
    }

    private void seciliIptalEt() {
        Integer id = seciliOlayId();
        if (id == null) {
            Tema.uyariGoster(this, "Lütfen bir olay seçin.");
            return;
        }
        if (!Tema.onayIste(this, "Olay #" + id + " iptal edilsin mi?")) return;
        try {
            baglam.getOlayServisi().olayIptalEt(id);
            verileriYenile();
        } catch (GecersizVeriException ex) {
            Tema.uyariGoster(this, ex.getMessage());
        }
    }

    private void csvAktar() {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("afet112_olaylar_" + LocalDateTime.now().format(ZamanUtil.DOSYA) + ".csv"));
        fc.setFileFilter(new FileNameExtensionFilter("CSV Dosyası (*.csv)", "csv"));
        if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                baglam.getRaporServisi().olaylariCsvYaz(fc.getSelectedFile().toPath());
                Tema.bilgiGoster(this, "CSV dosyası kaydedildi:\n" + fc.getSelectedFile().getAbsolutePath());
            } catch (IOException ex) {
                Tema.hataGoster(this, "Dosya yazılamadı: " + ex.getMessage());
            }
        }
    }
}
