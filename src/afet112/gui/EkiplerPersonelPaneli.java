package afet112.gui;

import afet112.exception.GecersizVeriException;
import afet112.model.Bolge;
import afet112.model.EkipTuru;
import afet112.model.Personel;
import afet112.model.ekip.Ekip;
import afet112.service.UygulamaBaglami;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.List;

/** Ekip ve personel CRUD yonetim ekrani. */
public class EkiplerPersonelPaneli extends JPanel {

    private final UygulamaBaglami baglam;

    private final DefaultTableModel ekipModel;
    private final JTable tblEkip;
    private List<Ekip> ekipler = List.of();

    private final DefaultTableModel personelModel;
    private final JTable tblPersonel;
    private List<Personel> personeller = List.of();

    public EkiplerPersonelPaneli(UygulamaBaglami baglam) {
        this.baglam = baglam;

        setLayout(new BorderLayout(0, 10));
        setBackground(Tema.ARKA_PLAN);
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        // 1) Ekipler sekmesi
        ekipModel = new DefaultTableModel(
                new String[]{"ID", "Kod", "Tür", "Merkez Bölge", "Anlık Konum", "Durum", "Personel", "Ekipman"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        tblEkip = new JTable(ekipModel);
        Tema.tabloBicimlendir(tblEkip);
        tblEkip.getColumnModel().getColumn(0).setPreferredWidth(40);
        tblEkip.getColumnModel().getColumn(2).setCellRenderer(Tema.rozetRenderer());
        tblEkip.getColumnModel().getColumn(5).setCellRenderer(Tema.rozetRenderer());
        tblEkip.getColumnModel().getColumn(7).setPreferredWidth(250);

        JPanel ekipPanel = Tema.kartPanel(10);
        ekipPanel.add(ekipButonCubugu(), BorderLayout.NORTH);
        ekipPanel.add(Tema.kaydirma(tblEkip), BorderLayout.CENTER);

        // 2) Personel sekmesi
        personelModel = new DefaultTableModel(
                new String[]{"ID", "Ad Soyad", "Ünvan", "Telefon", "Atandığı Ekip"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        tblPersonel = new JTable(personelModel);
        Tema.tabloBicimlendir(tblPersonel);
        tblPersonel.getColumnModel().getColumn(0).setPreferredWidth(40);

        JPanel personelPanel = Tema.kartPanel(10);
        personelPanel.add(personelButonCubugu(), BorderLayout.NORTH);
        personelPanel.add(Tema.kaydirma(tblPersonel), BorderLayout.CENTER);

        // Klasik JTabbedPane yerine modern segment gecis butonlari
        CardLayout kart = new CardLayout();
        JPanel icerik = new JPanel(kart);
        icerik.setOpaque(false);
        icerik.add(ekipPanel, "EKIP");
        icerik.add(personelPanel, "PERSONEL");

        JPanel segmentBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        segmentBar.setOpaque(false);
        JButton btnSekmeEkip = Tema.birincilButon("Müdahale Ekipleri");
        JButton btnSekmePers = Tema.ikincilButon("Saha Personeli");

        btnSekmeEkip.addActionListener(e -> {
            kart.show(icerik, "EKIP");
            segmentGuncelle(btnSekmeEkip, btnSekmePers);
        });
        btnSekmePers.addActionListener(e -> {
            kart.show(icerik, "PERSONEL");
            segmentGuncelle(btnSekmePers, btnSekmeEkip);
        });

        segmentBar.add(btnSekmeEkip);
        segmentBar.add(btnSekmePers);
        add(segmentBar, BorderLayout.NORTH);
        add(icerik, BorderLayout.CENTER);

        verileriYenile();
    }

    private void segmentGuncelle(JButton aktif, JButton pasif) {
        Tema.segmentDurumAyarla(aktif, true);
        Tema.segmentDurumAyarla(pasif, false);
    }

    private JPanel ekipButonCubugu() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        bar.add(Tema.bolumBasligi("Müdahale Ekipleri Yönetimi"), BorderLayout.WEST);

        JPanel butonlar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        butonlar.setOpaque(false);

        JButton btnEkle = Tema.birincilButon("+ Yeni Ekip");
        JButton btnDuzenle = Tema.ikincilButon("Düzenle");
        JButton btnBakim = Tema.ikincilButon("Bakıma Al / Çıkar");
        JButton btnRapor = Tema.ikincilButon("Ekip Raporu");
        JButton btnSil = Tema.acilButon("Sil");

        btnEkle.addActionListener(e -> ekipFormuAc(null));
        btnDuzenle.addActionListener(e -> {
            Ekip sec = seciliEkip();
            if (sec != null) ekipFormuAc(sec);
        });
        btnBakim.addActionListener(e -> bakimDegistir());
        btnRapor.addActionListener(e -> ekipRaporuGoster());
        btnSil.addActionListener(e -> ekipSil());

        butonlar.add(btnRapor);
        butonlar.add(btnBakim);
        butonlar.add(btnDuzenle);
        butonlar.add(btnSil);
        butonlar.add(btnEkle);
        bar.add(butonlar, BorderLayout.EAST);
        return bar;
    }

    private JPanel personelButonCubugu() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        bar.add(Tema.bolumBasligi("112 Saha Personeli"), BorderLayout.WEST);

        JPanel butonlar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        butonlar.setOpaque(false);

        JButton btnEkle = Tema.birincilButon("+ Yeni Personel");
        JButton btnDuzenle = Tema.ikincilButon("Düzenle");
        JButton btnSil = Tema.acilButon("Sil");

        btnEkle.addActionListener(e -> personelFormuAc(null));
        btnDuzenle.addActionListener(e -> {
            Personel sec = seciliPersonel();
            if (sec != null) personelFormuAc(sec);
        });
        btnSil.addActionListener(e -> personelSil());

        butonlar.add(btnDuzenle);
        butonlar.add(btnSil);
        butonlar.add(btnEkle);
        bar.add(butonlar, BorderLayout.EAST);
        return bar;
    }

    public void verileriYenile() {
        ekipler = baglam.getEkipServisi().tumEkipler();
        ekipModel.setRowCount(0);
        for (Ekip e : ekipler) {
            ekipModel.addRow(new Object[]{
                    e.getId(), e.getKod(), e.getTur(), e.getMerkezBolge(),
                    e.getKonumBolge(), e.getDurum(), e.getPersonelSayisi() + " kişi",
                    e.getEkipmanBilgisi()
            });
        }

        personeller = baglam.getEkipServisi().tumPersonel();
        personelModel.setRowCount(0);
        for (Personel p : personeller) {
            personelModel.addRow(new Object[]{
                    p.getId(), p.getAdSoyad(), p.getUnvan(),
                    p.getTelefon() == null ? "-" : p.getTelefon(),
                    p.getEkipKodu() == null ? "(Atanmamış)" : p.getEkipKodu()
            });
        }
    }

    // ------------------------------------------------------------------
    //  Ekip islemleri
    // ------------------------------------------------------------------

    private Ekip seciliEkip() {
        int r = tblEkip.getSelectedRow();
        if (r < 0) {
            Tema.uyariGoster(this, "Lütfen bir ekip seçin.");
            return null;
        }
        int id = (Integer) ekipModel.getValueAt(tblEkip.convertRowIndexToModel(r), 0);
        return ekipler.stream().filter(e -> e.getId() == id).findFirst().orElse(null);
    }

    private void ekipFormuAc(Ekip mevcut) {
        JTextField txtKod = new JTextField(mevcut == null ? "" : mevcut.getKod(), 14);
        JComboBox<EkipTuru> cmbTur = new JComboBox<>(EkipTuru.values());
        JComboBox<Bolge> cmbBolge = new JComboBox<>();
        for (Bolge b : baglam.getBolgeDao().tumunuGetir()) cmbBolge.addItem(b);

        if (mevcut != null) {
            cmbTur.setSelectedItem(mevcut.getTur());
            cmbBolge.setSelectedItem(mevcut.getMerkezBolge());
        }

        JPanel form = new JPanel(new GridLayout(3, 2, 8, 8));
        form.add(new JLabel("Ekip Kodu (ör: AMB-08):"));
        form.add(txtKod);
        form.add(new JLabel("Ekip Türü:"));
        form.add(cmbTur);
        form.add(new JLabel("Merkez Bölge:"));
        form.add(cmbBolge);

        String baslik = mevcut == null ? "Yeni Ekip Ekle" : "Ekip Düzenle (" + mevcut.getKod() + ")";
        if (JOptionPane.showConfirmDialog(this, form, baslik,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                if (mevcut == null) {
                    baglam.getEkipServisi().ekipEkle(txtKod.getText(),
                            (EkipTuru) cmbTur.getSelectedItem(), (Bolge) cmbBolge.getSelectedItem());
                } else {
                    baglam.getEkipServisi().ekipGuncelle(mevcut.getId(), txtKod.getText(),
                            (EkipTuru) cmbTur.getSelectedItem(), (Bolge) cmbBolge.getSelectedItem());
                }
                verileriYenile();
            } catch (GecersizVeriException ex) {
                Tema.uyariGoster(this, ex.getMessage());
            } catch (RuntimeException ex) {
                Tema.hataGoster(this, ex.getMessage());
            }
        }
    }

    private void bakimDegistir() {
        Ekip sec = seciliEkip();
        if (sec == null) return;
        try {
            baglam.getEkipServisi().bakimDurumuDegistir(sec.getId());
            verileriYenile();
        } catch (GecersizVeriException ex) {
            Tema.uyariGoster(this, ex.getMessage());
        }
    }

    private void ekipRaporuGoster() {
        Ekip sec = seciliEkip();
        if (sec == null) return;
        StringBuilder sb = new StringBuilder(sec.raporOlustur());
        sb.append("\n--- GÖREVLİ PERSONEL ---\n");
        List<Personel> kadro = baglam.getEkipServisi().ekipPersoneli(sec.getId());
        if (kadro.isEmpty()) {
            sb.append("Bu ekibe atanmış personel yok.\n");
        } else {
            for (Personel p : kadro) {
                sb.append("• ").append(p.getAdSoyad()).append(" (").append(p.getUnvan()).append(")  ")
                  .append(p.getTelefon() == null ? "" : p.getTelefon()).append('\n');
            }
        }
        JTextArea ta = new JTextArea(sb.toString());
        ta.setEditable(false);
        ta.setFont(Tema.MONO);
        ta.setBackground(Tema.KART_YUZEY);
        ta.setForeground(Tema.METIN);
        ta.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        JScrollPane sp = Tema.kaydirma(ta);
        sp.setPreferredSize(new Dimension(460, 290));
        JOptionPane.showMessageDialog(this, sp, "Ekip Raporu - " + sec.getKod(), JOptionPane.INFORMATION_MESSAGE);
    }

    private void ekipSil() {
        Ekip sec = seciliEkip();
        if (sec == null) return;
        if (!Tema.onayIste(this, sec.getKod() + " ekibi devre dışı bırakılsın mı?\n(Personel boşa çıkarılır, geçmiş görev kayıtları korunur.)")) {
            return;
        }
        try {
            baglam.getEkipServisi().ekipSil(sec.getId());
            verileriYenile();
        } catch (GecersizVeriException ex) {
            Tema.uyariGoster(this, ex.getMessage());
        }
    }

    // ------------------------------------------------------------------
    //  Personel islemleri
    // ------------------------------------------------------------------

    private Personel seciliPersonel() {
        int r = tblPersonel.getSelectedRow();
        if (r < 0) {
            Tema.uyariGoster(this, "Lütfen bir personel seçin.");
            return null;
        }
        int id = (Integer) personelModel.getValueAt(tblPersonel.convertRowIndexToModel(r), 0);
        return personeller.stream().filter(p -> p.getId() == id).findFirst().orElse(null);
    }

    private void personelFormuAc(Personel mevcut) {
        JTextField txtAd = new JTextField(mevcut == null ? "" : mevcut.getAdSoyad(), 18);
        JTextField txtUnvan = new JTextField(mevcut == null ? "" : mevcut.getUnvan(), 18);
        JTextField txtTel = new JTextField(mevcut == null || mevcut.getTelefon() == null ? "" : mevcut.getTelefon(), 18);

        JComboBox<Object> cmbEkip = new JComboBox<>();
        cmbEkip.addItem("(Atanmamış)");
        for (Ekip e : ekipler) {
            cmbEkip.addItem(e);
            if (mevcut != null && mevcut.getEkipId() != null && mevcut.getEkipId() == e.getId()) {
                cmbEkip.setSelectedItem(e);
            }
        }

        JPanel form = new JPanel(new GridLayout(4, 2, 8, 8));
        form.add(new JLabel("Ad Soyad *:"));
        form.add(txtAd);
        form.add(new JLabel("Ünvan *:"));
        form.add(txtUnvan);
        form.add(new JLabel("Telefon:"));
        form.add(txtTel);
        form.add(new JLabel("Bağlı Ekip:"));
        form.add(cmbEkip);

        String baslik = mevcut == null ? "Yeni Personel Ekle" : "Personel Düzenle";
        if (JOptionPane.showConfirmDialog(this, form, baslik,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            Integer ekipId = (cmbEkip.getSelectedItem() instanceof Ekip e) ? e.getId() : null;
            try {
                if (mevcut == null) {
                    baglam.getEkipServisi().personelEkle(txtAd.getText(), txtUnvan.getText(), txtTel.getText(), ekipId);
                } else {
                    mevcut.setAdSoyad(txtAd.getText());
                    mevcut.setUnvan(txtUnvan.getText());
                    mevcut.setTelefon(txtTel.getText());
                    mevcut.setEkipId(ekipId);
                    baglam.getEkipServisi().personelGuncelle(mevcut);
                }
                verileriYenile();
            } catch (GecersizVeriException ex) {
                Tema.uyariGoster(this, ex.getMessage());
            }
        }
    }

    private void personelSil() {
        Personel sec = seciliPersonel();
        if (sec == null) return;
        if (!Tema.onayIste(this, sec.getAdSoyad() + " silinsin mi?")) return;
        baglam.getEkipServisi().personelSil(sec.getId());
        verileriYenile();
    }
}
