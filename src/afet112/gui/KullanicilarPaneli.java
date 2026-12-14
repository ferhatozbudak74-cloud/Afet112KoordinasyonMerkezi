package afet112.gui;

import afet112.exception.GecersizVeriException;
import afet112.model.Kullanici;
import afet112.model.KullaniciRol;
import afet112.service.UygulamaBaglami;
import afet112.util.ZamanUtil;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.List;

/** Sadece YONETICI rolune acik kullanici yonetim ekrani. */
public class KullanicilarPaneli extends JPanel {

    private final UygulamaBaglami baglam;
    private final DefaultTableModel model;
    private final JTable tablo;
    private List<Kullanici> kullanicilar = List.of();

    public KullanicilarPaneli(UygulamaBaglami baglam) {
        this.baglam = baglam;

        setLayout(new BorderLayout(10, 10));
        setBackground(Tema.ARKA_PLAN);
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        JPanel kart = Tema.kartPanel(10);

        JPanel ust = new JPanel(new BorderLayout());
        ust.setOpaque(false);
        ust.add(Tema.bolumBasligi("Sistem Kullanıcıları (Yönetici Yetkisi)"), BorderLayout.WEST);

        JPanel butonlar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        butonlar.setOpaque(false);
        JButton btnEkle = Tema.birincilButon("+ Yeni Kullanıcı");
        JButton btnDuzenle = Tema.ikincilButon("Düzenle / Şifre Değiştir");
        JButton btnSil = Tema.acilButon("Sil");

        btnEkle.addActionListener(e -> formAc(null));
        btnDuzenle.addActionListener(e -> {
            Kullanici sec = secili();
            if (sec != null) formAc(sec);
        });
        btnSil.addActionListener(e -> sil());

        butonlar.add(btnDuzenle);
        butonlar.add(btnSil);
        butonlar.add(btnEkle);
        ust.add(butonlar, BorderLayout.EAST);

        model = new DefaultTableModel(
                new String[]{"ID", "Kullanıcı Adı", "Ad Soyad", "Rol", "Oluşturma Tarihi"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        tablo = new JTable(model);
        Tema.tabloBicimlendir(tablo);
        tablo.getColumnModel().getColumn(0).setPreferredWidth(45);

        kart.add(ust, BorderLayout.NORTH);
        kart.add(Tema.kaydirma(tablo), BorderLayout.CENTER);
        add(kart, BorderLayout.CENTER);

        verileriYenile();
    }

    public void verileriYenile() {
        kullanicilar = baglam.getKimlikServisi().tumKullanicilar();
        model.setRowCount(0);
        for (Kullanici k : kullanicilar) {
            model.addRow(new Object[]{
                    k.getId(), k.getKullaniciAdi(), k.getAdSoyad(),
                    k.getRol(), ZamanUtil.tarihSaat(k.getOlusturmaZamani())
            });
        }
    }

    private Kullanici secili() {
        int r = tablo.getSelectedRow();
        if (r < 0) {
            Tema.uyariGoster(this, "Lütfen bir kullanıcı seçin.");
            return null;
        }
        int id = (Integer) model.getValueAt(tablo.convertRowIndexToModel(r), 0);
        return kullanicilar.stream().filter(k -> k.getId() == id).findFirst().orElse(null);
    }

    private void formAc(Kullanici mevcut) {
        JTextField txtKa = new JTextField(mevcut == null ? "" : mevcut.getKullaniciAdi(), 16);
        JTextField txtAd = new JTextField(mevcut == null ? "" : mevcut.getAdSoyad(), 16);
        JPasswordField txtSifre = new JPasswordField(16);
        JComboBox<KullaniciRol> cmbRol = new JComboBox<>(KullaniciRol.values());
        if (mevcut != null) cmbRol.setSelectedItem(mevcut.getRol());

        JPanel form = new JPanel(new GridLayout(4, 2, 8, 8));
        form.add(new JLabel("Kullanıcı Adı *:"));
        form.add(txtKa);
        form.add(new JLabel("Ad Soyad *:"));
        form.add(txtAd);
        form.add(new JLabel(mevcut == null ? "Şifre *:" : "Yeni Şifre (boş=değişmez):"));
        form.add(txtSifre);
        form.add(new JLabel("Rol:"));
        form.add(cmbRol);

        String baslik = mevcut == null ? "Yeni Kullanıcı" : "Kullanıcı Düzenle";
        if (JOptionPane.showConfirmDialog(this, form, baslik,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                String sifre = new String(txtSifre.getPassword());
                if (mevcut == null) {
                    baglam.getKimlikServisi().kullaniciEkle(txtKa.getText(), sifre,
                            txtAd.getText(), (KullaniciRol) cmbRol.getSelectedItem());
                } else {
                    mevcut.setKullaniciAdi(txtKa.getText());
                    mevcut.setAdSoyad(txtAd.getText());
                    mevcut.setRol((KullaniciRol) cmbRol.getSelectedItem());
                    baglam.getKimlikServisi().kullaniciGuncelle(mevcut, sifre);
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
        Kullanici sec = secili();
        if (sec == null) return;
        if (!Tema.onayIste(this, "'" + sec.getKullaniciAdi() + "' kullanıcısı silinsin mi?")) return;
        try {
            baglam.getKimlikServisi().kullaniciSil(sec.getId());
            verileriYenile();
        } catch (GecersizVeriException ex) {
            Tema.uyariGoster(this, ex.getMessage());
        }
    }
}
