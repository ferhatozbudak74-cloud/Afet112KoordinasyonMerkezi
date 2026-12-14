package afet112.gui;

import afet112.exception.GecersizVeriException;
import afet112.exception.MusaitEkipYokException;
import afet112.model.Bolge;
import afet112.model.OlayTuru;
import afet112.model.OncelikSeviyesi;
import afet112.model.YanginSebebi;
import afet112.model.olay.Olay;
import afet112.model.olay.OlayFabrikasi;
import afet112.model.olay.OrmanYanginiOlayi;
import afet112.service.UygulamaBaglami;
import afet112.service.YonlendirmeServisi;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.stream.Collectors;

/**
 * Yeni 112 acil ihbar kayit penceresi.
 * Olay turu / oncelik / etkilenen kisi degistiginde polimorfik onizleme
 * (gerekliEkipler ve getGuvenlikTalimati) aninda guncellenir.
 */
public class YeniIhbarDialog extends JDialog {

    private final UygulamaBaglami baglam;
    private final JComboBox<OlayTuru> cmbTur = new JComboBox<>(OlayTuru.values());
    private final JLabel lblYanginSebebi = new JLabel("Yangın Çıkış Sebebi *");
    private final JComboBox<YanginSebebi> cmbYanginSebebi = new JComboBox<>(YanginSebebi.values());
    private final JComboBox<OncelikSeviyesi> cmbOncelik = new JComboBox<>(OncelikSeviyesi.values());
    private final JComboBox<Bolge> cmbBolge = new JComboBox<>();
    private final JSpinner spnEtkilenen = new JSpinner(new SpinnerNumberModel(1, 0, 500, 1));
    private final JTextField txtIhbarEden = new JTextField(20);
    private final JTextField txtTelefon = new JTextField(20);
    private final JTextArea txtAciklama = new JTextArea(4, 24);
    private final JCheckBox chkOtoYonlendir = new JCheckBox("Kaydedince en yakın ekipleri otomatik yönlendir (Dijkstra)", true);

    private final JLabel lblGerekliEkipler = new JLabel();
    private final JTextArea txtTalimat = new JTextArea(4, 30);

    private boolean kaydedildi;

    public YeniIhbarDialog(Frame sahip, UygulamaBaglami baglam) {
        this(sahip, baglam, null);
    }

    public YeniIhbarDialog(Frame sahip, UygulamaBaglami baglam, Bolge varsayilanBolge) {
        super(sahip, "Yeni 112 Acil İhbar Kaydı", true);
        this.baglam = baglam;

        for (Bolge b : baglam.getBolgeDao().tumunuGetir()) {
            cmbBolge.addItem(b);
        }
        if (varsayilanBolge != null) {
            cmbBolge.setSelectedItem(varsayilanBolge);
        }
        cmbOncelik.setSelectedItem(OncelikSeviyesi.YUKSEK);

        setLayout(new BorderLayout(10, 10));
        getContentPane().setBackground(Tema.ARKA_PLAN);

        // Ust baslik (koyu lacivert, solda kirmizi acil vurgu cizgisi)
        JPanel ust = new JPanel(new BorderLayout());
        ust.setBackground(Tema.LACIVERT_KOYU);
        ust.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 4, 1, 0, Tema.KIRMIZI),
                BorderFactory.createEmptyBorder(12, 16, 12, 18)));
        JLabel baslik = new JLabel("112 ACİL İHBAR FORMU");
        baslik.setFont(Tema.BASLIK);
        baslik.setForeground(Color.WHITE);
        ust.add(baslik, BorderLayout.WEST);
        add(ust, BorderLayout.NORTH);

        // Orta icerik: ustte tek-tik hizli sablonlar + form + polimorfik onizleme
        JPanel orta = new JPanel(new BorderLayout(10, 10));
        orta.setOpaque(false);
        orta.setBorder(BorderFactory.createEmptyBorder(6, 16, 6, 16));

        orta.add(hizliSablonlarOlustur(), BorderLayout.NORTH);
        orta.add(formOlustur(), BorderLayout.CENTER);
        orta.add(onizlemeOlustur(), BorderLayout.SOUTH);
        add(orta, BorderLayout.CENTER);

        // Alt butonlar
        JPanel alt = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        alt.setBackground(Tema.KART);
        alt.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Tema.KENARLIK));
        JButton btnIptal = Tema.ikincilButon("Vazgeç");
        JButton btnKaydet = Tema.acilButon("İhbarı Kaydet ve Yönlendir");
        btnIptal.addActionListener(e -> dispose());
        btnKaydet.addActionListener(e -> kaydet());
        alt.add(btnIptal);
        alt.add(btnKaydet);
        add(alt, BorderLayout.SOUTH);

        // Polimorfik onizleme dinleyicileri
        cmbTur.addActionListener(e -> onizlemeGuncelle());
        cmbYanginSebebi.addActionListener(e -> {
            if (cmbYanginSebebi.getSelectedItem() == YanginSebebi.KUNDAKLAMA) {
                cmbOncelik.setSelectedItem(OncelikSeviyesi.KRITIK);
            }
            onizlemeGuncelle();
        });
        cmbOncelik.addActionListener(e -> onizlemeGuncelle());
        spnEtkilenen.addChangeListener(e -> onizlemeGuncelle());
        onizlemeGuncelle();

        pack();
        setMinimumSize(new java.awt.Dimension(650, 700));
        setLocationRelativeTo(sahip);
    }

    /** Sunum ve hizli operator girisi icin tek tikla form dolduran sablon butonlari. */
    private JPanel hizliSablonlarOlustur() {
        JPanel bar = Tema.kartPanel(8);
        JPanel satir = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        satir.setOpaque(false);

        JLabel l = new JLabel("Hızlı Şablon:");
        l.setFont(Tema.KUCUK_KALIN);
        l.setForeground(Tema.METIN_IKINCIL);
        satir.add(l);

        satir.add(sablonButon("Kritik Deprem", OlayTuru.DEPREM, OncelikSeviyesi.KRITIK, 12,
                "Şiddetli sarsıntı sonrası binada kısmi çökme ve mahsur kalanlar bildirildi."));
        satir.add(sablonButon("Apartman Yangını", OlayTuru.YANGIN, OncelikSeviyesi.YUKSEK, 4,
                "Apartman 3. katta yangın çıktı, yoğun duman nedeniyle tahliye gerekiyor."));
        satir.add(sablonButon("Trafik Kazası", OlayTuru.TRAFIK_KAZASI, OncelikSeviyesi.ORTA, 3,
                "Ana caddede 3 araçlı zincirleme trafik kazası, yaralılar mevcut."));
        satir.add(sablonButon("Tsunami Alarmı", OlayTuru.TSUNAMI, OncelikSeviyesi.KRITIK, 14,
                "Marmara kıyısında ani deniz çekilmesi ve 3.5m tsunami dalgası, sahilde mahsur kalanlar var."));
        satir.add(sablonButon("Orman Yangını", OlayTuru.ORMAN_YANGINI, OncelikSeviyesi.KRITIK, 4,
                "[Sebep: Kundaklama (Sabotaj Şüphesi)] Belgrad Ormanı kenarında duman ve kundaklama şüphesi bildirildi."));
        satir.add(sablonButon("Kalp Krizi", OlayTuru.SAGLIK, OncelikSeviyesi.KRITIK, 1,
                "62 yaşında hastada şiddetli göğüs ağrısı ve nefes darlığı şikayeti."));
        bar.add(satir, BorderLayout.CENTER);
        return bar;
    }

    private JButton sablonButon(String ad, OlayTuru tur, OncelikSeviyesi oncelik, int kisi, String aciklama) {
        JButton b = Tema.ikincilButon(ad);
        b.setFont(Tema.KUCUK_KALIN);
        b.addActionListener(e -> {
            cmbTur.setSelectedItem(tur);
            cmbOncelik.setSelectedItem(oncelik);
            spnEtkilenen.setValue(kisi);
            txtAciklama.setText(aciklama);
            if (txtIhbarEden.getText().isBlank()) txtIhbarEden.setText("Vatandaş İhbarı");
            if (txtTelefon.getText().isBlank()) txtTelefon.setText("05320000112");
            onizlemeGuncelle();
        });
        return b;
    }

    private JPanel formOlustur() {
        JPanel kart = Tema.kartPanel(14);
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);

        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(5, 6, 5, 6);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;

        satirEkle(p, g, 0, "Olay Türü *", cmbTur);

        g.gridwidth = 1;
        g.gridx = 0; g.gridy = 1; g.weightx = 0;
        lblYanginSebebi.setFont(Tema.KALIN);
        p.add(lblYanginSebebi, g);
        cmbYanginSebebi.setFont(Tema.NORMAL);
        g.gridx = 1; g.weightx = 1;
        p.add(cmbYanginSebebi, g);

        satirEkle(p, g, 2, "Öncelik Seviyesi *", cmbOncelik);
        satirEkle(p, g, 3, "Bölge (İlçe) *", cmbBolge);
        satirEkle(p, g, 4, "Etkilenen Kişi Sayısı", spnEtkilenen);
        satirEkle(p, g, 5, "İhbar Eden Ad Soyad", txtIhbarEden);
        satirEkle(p, g, 6, "İletişim Telefonu", txtTelefon);

        txtAciklama.setFont(Tema.NORMAL);
        txtAciklama.setLineWrap(true);
        txtAciklama.setWrapStyleWord(true);
        txtAciklama.setBackground(Tema.KART_YUZEY);
        txtAciklama.setForeground(Tema.METIN);
        txtAciklama.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        g.gridx = 0; g.gridy = 7; g.weightx = 0; g.anchor = GridBagConstraints.NORTHWEST;
        JLabel lAcik = new JLabel("Olay Açıklaması *");
        lAcik.setFont(Tema.KALIN);
        p.add(lAcik, g);
        g.gridx = 1; g.weightx = 1; g.fill = GridBagConstraints.BOTH; g.weighty = 1;
        p.add(Tema.kaydirma(txtAciklama), g);

        chkOtoYonlendir.setFont(Tema.KALIN);
        chkOtoYonlendir.setOpaque(false);
        g.gridx = 0; g.gridy = 8; g.gridwidth = 2; g.weighty = 0; g.fill = GridBagConstraints.HORIZONTAL;
        p.add(chkOtoYonlendir, g);

        kart.add(p, BorderLayout.CENTER);
        return kart;
    }

    private void satirEkle(JPanel p, GridBagConstraints g, int satir, String etiket, java.awt.Component bilesen) {
        g.gridwidth = 1;
        g.gridx = 0; g.gridy = satir; g.weightx = 0;
        JLabel l = new JLabel(etiket);
        l.setFont(Tema.KALIN);
        p.add(l, g);

        bilesen.setFont(Tema.NORMAL);
        g.gridx = 1; g.weightx = 1;
        p.add(bilesen, g);
    }

    private JPanel onizlemeOlustur() {
        JPanel p = new JPanel(new BorderLayout(6, 6));
        p.setBackground(Tema.KIRMIZI_ACIK);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(159, 18, 57), 1),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));

        lblGerekliEkipler.setFont(Tema.KALIN);
        lblGerekliEkipler.setForeground(Tema.KIRMIZI);

        txtTalimat.setEditable(false);
        txtTalimat.setOpaque(false);
        txtTalimat.setFont(Tema.KUCUK);
        txtTalimat.setForeground(Tema.METIN);
        txtTalimat.setLineWrap(true);
        txtTalimat.setWrapStyleWord(true);

        p.add(lblGerekliEkipler, BorderLayout.NORTH);
        p.add(txtTalimat, BorderLayout.CENTER);
        return p;
    }

    private void onizlemeGuncelle() {
        OlayTuru tur = (OlayTuru) cmbTur.getSelectedItem();
        OncelikSeviyesi oncelik = (OncelikSeviyesi) cmbOncelik.getSelectedItem();
        if (tur == null || oncelik == null) return;

        boolean ormanMi = (tur == OlayTuru.ORMAN_YANGINI);
        lblYanginSebebi.setVisible(ormanMi);
        cmbYanginSebebi.setVisible(ormanMi);

        // Polimorfik ornek uzerinden anlik hesaplama
        Olay ornek = OlayFabrikasi.olustur(tur);
        ornek.setOncelik(oncelik);
        ornek.setEtkilenenKisi((Integer) spnEtkilenen.getValue());
        if (ornek instanceof OrmanYanginiOlayi oy) {
            oy.setSebep((YanginSebebi) cmbYanginSebebi.getSelectedItem());
        }

        String ekipler = ornek.gerekliEkipler().stream()
                .map(t -> t.getEtiket())
                .collect(Collectors.joining(", "));
        lblGerekliEkipler.setText("Gerekli Ekipler: " + ekipler + "  (Tahmini müdahale: " + ornek.mudahaleSuresiSn() + " sn)");
        txtTalimat.setText("Operatör Güvenlik Talimatı:\n" + ornek.getGuvenlikTalimati());
    }

    private void kaydet() {
        try {
            OlayTuru seciliTur = (OlayTuru) cmbTur.getSelectedItem();
            String aciklama = txtAciklama.getText() == null ? "" : txtAciklama.getText().trim();
            if (seciliTur == OlayTuru.ORMAN_YANGINI) {
                YanginSebebi sebep = (YanginSebebi) cmbYanginSebebi.getSelectedItem();
                if (sebep != null && !aciklama.toLowerCase().contains("sebep:")) {
                    aciklama = "[Sebep: " + sebep.getEtiket() + "] " + aciklama;
                }
            }
            Olay olay = baglam.getOlayServisi().ihbarKaydet(
                    seciliTur,
                    (OncelikSeviyesi) cmbOncelik.getSelectedItem(),
                    (Bolge) cmbBolge.getSelectedItem(),
                    aciklama,
                    txtIhbarEden.getText(),
                    txtTelefon.getText(),
                    (Integer) spnEtkilenen.getValue(),
                    baglam.getKimlikServisi().getAktifKullanici());
            kaydedildi = true;

            if (chkOtoYonlendir.isSelected()) {
                try {
                    YonlendirmeServisi.YonlendirmeSonucu sonuc = baglam.getYonlendirmeServisi().yonlendir(olay);
                    StringBuilder bilgi = new StringBuilder("İhbar #" + olay.getId() + " kaydedildi ve yönlendirildi:\n\n");
                    for (YonlendirmeServisi.Atama a : sonuc.atamalar()) {
                        bilgi.append("• ").append(a.ekip().getKod()).append(" → ").append(a.rota()).append('\n');
                    }
                    if (!sonuc.eksikler().isEmpty()) {
                        bilgi.append("\nEksik ekipler (müsait olunca atanacak): ").append(sonuc.eksikler());
                    }
                    Tema.bilgiGoster(this, bilgi.toString());
                } catch (MusaitEkipYokException ex) {
                    Tema.uyariGoster(this,
                            "İhbar #" + olay.getId() + " kaydedildi ancak şu an müsait ekip yok.\n"
                          + "Olay öncelik kuyruğuna alındı; ilk müsait ekip otomatik yönlendirilecek.");
                }
            }
            dispose();
        } catch (GecersizVeriException ex) {
            Tema.uyariGoster(this, ex.getMessage());
        } catch (RuntimeException ex) {
            Tema.hataGoster(this, ex.getMessage());
        }
    }

    public boolean isKaydedildi() {
        return kaydedildi;
    }
}
