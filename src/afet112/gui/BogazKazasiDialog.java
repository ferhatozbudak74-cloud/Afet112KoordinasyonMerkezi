package afet112.gui;

import afet112.model.Kullanici;
import afet112.service.DepremTatbikatiServisi;
import afet112.service.DepremTatbikatiServisi.BogazKazaNoktasi;
import afet112.service.DepremTatbikatiServisi.KbrnMaddesi;
import afet112.service.UygulamaBaglami;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/**
 * Istanbul Bogazi tanker carpismasi ve KBRN (kimyasal/petrol) deniz kazasi baslatma penceresi.
 */
public class BogazKazasiDialog extends JDialog {

    private final UygulamaBaglami baglam;
    private final JComboBox<BogazKazaNoktasi> cmbNokta = new JComboBox<>(BogazKazaNoktasi.values());
    private final JComboBox<KbrnMaddesi> cmbMadde = new JComboBox<>(KbrnMaddesi.values());
    private final JSpinner spnKisi = new JSpinner(new SpinnerNumberModel(14, 4, 40, 1));
    private final JTextArea txtOzet = new JTextArea(4, 34);
    private boolean baslatildi = false;

    public BogazKazasiDialog(JFrame sahip, UygulamaBaglami baglam) {
        super(sahip, "İstanbul Boğazı Gemi Kazası & KBRN Alarmı", true);
        this.baglam = baglam;

        setSize(520, 410);
        setLocationRelativeTo(sahip);
        setLayout(new BorderLayout(10, 10));
        getContentPane().setBackground(Tema.ARKA_PLAN);

        JPanel ust = new JPanel(new java.awt.GridLayout(2, 1, 0, 2));
        ust.setBackground(Tema.LACIVERT_KOYU);
        ust.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.KENARLIK),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));
        JLabel lUst = new JLabel("Boğaz Gemi Kazası & KBRN Müdahalesi");
        lUst.setFont(Tema.ALT_BASLIK);
        lUst.setForeground(Tema.ASIT_SARI);
        JLabel lAlt = new JLabel("Boğaz trafiğini durdurur, deniz bariyeri kurar ve KBRN + Sahil Güvenlik sevk eder");
        lAlt.setFont(Tema.KUCUK);
        lAlt.setForeground(Tema.METIN_IKINCIL);
        ust.add(lUst);
        ust.add(lAlt);
        add(ust, BorderLayout.NORTH);

        JPanel kart = Tema.kartPanel(14);
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(6, 6, 6, 6);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;

        satir(form, g, 0, "Çarpışma Noktası", cmbNokta);
        satir(form, g, 1, "KBRN Madde Türü", cmbMadde);
        satir(form, g, 2, "Etkilenen Mürettebat / Yolcu", spnKisi);

        txtOzet.setEditable(false);
        txtOzet.setLineWrap(true);
        txtOzet.setWrapStyleWord(true);
        txtOzet.setBackground(Tema.KART_YUZEY);
        txtOzet.setForeground(Tema.METIN);
        txtOzet.setFont(Tema.KUCUK);
        txtOzet.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        g.gridx = 0; g.gridy = 3; g.gridwidth = 2; g.weighty = 1; g.fill = GridBagConstraints.BOTH;
        form.add(txtOzet, g);
        kart.add(form, BorderLayout.CENTER);

        JPanel merkez = new JPanel(new BorderLayout());
        merkez.setOpaque(false);
        merkez.setBorder(BorderFactory.createEmptyBorder(10, 14, 0, 14));
        merkez.add(kart, BorderLayout.CENTER);
        add(merkez, BorderLayout.CENTER);

        JPanel alt = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        alt.setOpaque(false);
        JButton btnIptal = Tema.ikincilButon("Vazgeç");
        JButton btnBaslat = Tema.buton("KBRN Alarmını Başlat", Tema.KIRMIZI, java.awt.Color.WHITE);
        btnBaslat.setIcon(Ikonlar.olustur(Ikonlar.Tur.KBRN, 15, java.awt.Color.WHITE));
        btnIptal.addActionListener(e -> dispose());
        btnBaslat.addActionListener(e -> baslat());
        alt.add(btnIptal);
        alt.add(btnBaslat);
        add(alt, BorderLayout.SOUTH);

        cmbNokta.addActionListener(e -> ozetGuncelle());
        cmbMadde.addActionListener(e -> ozetGuncelle());
        ozetGuncelle();
    }

    private void satir(JPanel p, GridBagConstraints g, int y, String etiket, java.awt.Component bilesen) {
        g.gridwidth = 1; g.gridy = y; g.gridx = 0; g.weightx = 0;
        JLabel l = new JLabel(etiket);
        l.setFont(Tema.KALIN);
        l.setForeground(Tema.METIN);
        p.add(l, g);
        g.gridx = 1; g.weightx = 1;
        bilesen.setFont(Tema.NORMAL);
        p.add(bilesen, g);
    }

    private void ozetGuncelle() {
        BogazKazaNoktasi nokta = (BogazKazaNoktasi) cmbNokta.getSelectedItem();
        KbrnMaddesi madde = (KbrnMaddesi) cmbMadde.getSelectedItem();
        if (nokta == null || madde == null) return;
        txtOzet.setText(String.format(
                "• Konum: %s%n• Tehlike: %s — %s%n• Sevk Edilecekler: KBRN Hazmat, Sahil Güvenlik Botu, Su Altı / Dalgıç, İtfaiye, Ambulans, Keşif İHA ve Polis.",
                nokta.getAd(), madde.getEtiket(), madde.getRiskNotu()));
    }

    private void baslat() {
        BogazKazaNoktasi nokta = (BogazKazaNoktasi) cmbNokta.getSelectedItem();
        KbrnMaddesi madde = (KbrnMaddesi) cmbMadde.getSelectedItem();
        int kisi = (Integer) spnKisi.getValue();
        Kullanici k = baglam.getKimlikServisi() != null ? baglam.getKimlikServisi().getAktifKullanici() : null;
        baglam.getDepremTatbikatiServisi().bogazKazasiBaslat(nokta, madde, kisi, k);
        baslatildi = true;
        dispose();
    }

    public boolean isBaslatildi() {
        return baslatildi;
    }
}
