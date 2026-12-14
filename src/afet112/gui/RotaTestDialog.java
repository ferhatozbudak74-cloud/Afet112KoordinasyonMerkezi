package afet112.gui;

import afet112.model.Bolge;
import afet112.model.EkipTuru;
import afet112.model.ekip.Ekip;
import afet112.model.ekip.EkipFabrikasi;
import afet112.service.Rota;
import afet112.service.RotaHesaplayici;
import afet112.service.UygulamaBaglami;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;

/**
 * Interaktif Dijkstra Rota Test Araci (Non-modal).
 * Acikken arkadaki haritada kopruleri/yollari kapatip "Yeniden Hesapla"ya basarak
 * Dijkstra'nin alternatif en kisa yolu nasil sectigini canli gosterebilirsiniz.
 */
public class RotaTestDialog extends JDialog {

    private final UygulamaBaglami baglam;
    private final HaritaPaneli harita;

    private final JComboBox<Bolge> cmbBaslangic = new JComboBox<>();
    private final JComboBox<Bolge> cmbHedef = new JComboBox<>();
    private final JLabel lblSonuc = new JLabel(" ");
    private final DefaultTableModel sureModel;

    public RotaTestDialog(Frame sahip, UygulamaBaglami baglam, HaritaPaneli harita) {
        super(sahip, "Dijkstra En Kısa Yol Test Aracı", false); // non-modal: haritaya ayni anda tiklanabilir!
        this.baglam = baglam;
        this.harita = harita;

        List<Bolge> bolgeler = baglam.getBolgeDao().tumunuGetir();
        for (Bolge b : bolgeler) {
            cmbBaslangic.addItem(b);
            cmbHedef.addItem(b);
        }
        // Varsayilan: Besiktas -> Kadikoy (kopru kapatma demosu icin ideal!)
        bolgeSec(cmbBaslangic, "Beşiktaş");
        bolgeSec(cmbHedef, "Kadıköy");

        setLayout(new BorderLayout(10, 10));
        getContentPane().setBackground(Tema.ARKA_PLAN);

        JPanel ust = new JPanel(new BorderLayout());
        ust.setBackground(Tema.LACIVERT_KOYU);
        ust.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        JLabel baslik = new JLabel("DİJKSTRA ROTA & VARIŞ SÜRESİ SİMÜLATÖRÜ");
        baslik.setFont(Tema.ALT_BASLIK);
        baslik.setForeground(Color.WHITE);
        ust.add(baslik, BorderLayout.WEST);
        add(ust, BorderLayout.NORTH);

        JPanel orta = new JPanel(new BorderLayout(10, 10));
        orta.setOpaque(false);
        orta.setBorder(BorderFactory.createEmptyBorder(6, 14, 6, 14));

        // Secim kutulari
        JPanel secim = Tema.kartPanel(10);
        JPanel grid = new JPanel(new GridLayout(2, 2, 8, 8));
        grid.setOpaque(false);
        JLabel l1 = new JLabel("Başlangıç İlçesi (A):"); l1.setFont(Tema.KALIN);
        JLabel l2 = new JLabel("Hedef İlçesi (B):");     l2.setFont(Tema.KALIN);
        cmbBaslangic.setFont(Tema.NORMAL);
        cmbHedef.setFont(Tema.NORMAL);
        grid.add(l1); grid.add(cmbBaslangic);
        grid.add(l2); grid.add(cmbHedef);

        JLabel ipucu = new JLabel("<html><i>İpucu: Bu pencere açıkken haritadaki köprülere tıklayıp kapatabilir, ardından 'Hesapla'ya basıp yeni rotayı izleyebilirsiniz.</i></html>");
        ipucu.setFont(Tema.KUCUK);
        ipucu.setForeground(Tema.METIN_IKINCIL);

        secim.add(grid, BorderLayout.CENTER);
        secim.add(ipucu, BorderLayout.SOUTH);

        // Sonuc + arac hiz tablosu
        JPanel sonucKart = Tema.kartPanel(10);
        lblSonuc.setFont(Tema.KALIN);
        sonucKart.add(lblSonuc, BorderLayout.NORTH);

        sureModel = new DefaultTableModel(new String[]{"Ekip Türü", "Hız Katsayısı", "Tahmini Varış"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tblSure = new JTable(sureModel);
        Tema.tabloBicimlendir(tblSure);
        tblSure.setAutoCreateRowSorter(false);
        sonucKart.add(Tema.kaydirma(tblSure), BorderLayout.CENTER);

        orta.add(secim, BorderLayout.NORTH);
        orta.add(sonucKart, BorderLayout.CENTER);
        add(orta, BorderLayout.CENTER);

        // Alt butonlar
        JPanel alt = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        alt.setBackground(Tema.KART);
        alt.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Tema.KENARLIK));

        JButton btnHesapla = Tema.birincilButon("Hesapla / Yenile");
        JButton btnKapat = Tema.ikincilButon("Kapat");
        btnHesapla.addActionListener(e -> hesapla());
        btnKapat.addActionListener(e -> pencereyiKapat());

        cmbBaslangic.addActionListener(e -> hesapla());
        cmbHedef.addActionListener(e -> hesapla());

        alt.add(btnHesapla);
        alt.add(btnKapat);
        add(alt, BorderLayout.SOUTH);

        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { pencereyiKapat(); }
        });

        setSize(560, 540);
        setLocationRelativeTo(sahip);
        hesapla();
    }

    private void bolgeSec(JComboBox<Bolge> cmb, String ad) {
        for (int i = 0; i < cmb.getItemCount(); i++) {
            if (cmb.getItemAt(i).getAd().equalsIgnoreCase(ad)) {
                cmb.setSelectedIndex(i);
                return;
            }
        }
    }

    public void hesapla() {
        Bolge a = (Bolge) cmbBaslangic.getSelectedItem();
        Bolge b = (Bolge) cmbHedef.getSelectedItem();
        if (a == null || b == null) return;

        RotaHesaplayici rh = baglam.getRotaHesaplayici();
        RotaHesaplayici.DijkstraSonucu ds = rh.dijkstra(a);
        sureModel.setRowCount(0);

        boolean karaAcik = ds.ulasilabilirMi(b);
        Rota karaRota = karaAcik ? ds.rota(b) : null;
        double havaKm = rh.havaMesafesiKm(a, b);

        if (!karaAcik) {
            harita.setTestRotasi(rh.havaRotasi(a, b));
            lblSonuc.setForeground(Tema.TURUNCU);
            lblSonuc.setText("<html>Kapalı yollar nedeniyle kara rotası yok — Hava/Deniz koridoru aktif (" + havaKm + " km)!</html>");
        } else {
            harita.setTestRotasi(karaRota);
            lblSonuc.setForeground(Tema.YESIL);
            lblSonuc.setText("<html>En Kısa Kara Rotası: " + karaRota + "</html>");
        }

        for (EkipTuru tur : EkipTuru.values()) {
            Ekip ornek = EkipFabrikasi.olustur(tur, 0, "TEST", a);
            String varisMetin;
            if (ornek.havaAraciMi()) {
                int sureSn = (int) Math.ceil(havaKm / ornek.getHizKatsayisi());
                varisMetin = sureSn + " sn (hava yolu: " + String.format("%.1f km", havaKm) + ")";
            } else if (ornek.denizAraciMi()) {
                int sureSn = (int) Math.ceil(havaKm / ornek.getHizKatsayisi());
                varisMetin = sureSn + " sn (deniz yolu: " + String.format("%.1f km", havaKm) + ")";
            } else if (karaAcik) {
                int sureSn = (int) Math.ceil(karaRota.mesafeKm() / ornek.getHizKatsayisi());
                varisMetin = sureSn + " sn (kara yolu)";
            } else {
                varisMetin = "Ulaşılamıyor (yol kapalı)";
            }
            sureModel.addRow(new Object[]{
                    tur.getEtiket(),
                    String.format("%.1fx", ornek.getHizKatsayisi()),
                    varisMetin
            });
        }
    }

    private void pencereyiKapat() {
        harita.setTestRotasi(null);
        dispose();
    }
}
