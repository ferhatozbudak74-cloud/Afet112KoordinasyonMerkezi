package afet112.gui;

import afet112.dao.OlayLogDao;
import afet112.service.UygulamaBaglami;
import afet112.util.ZamanUtil;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

/**
 * MySQL trg_olay_eklendi ve trg_olay_durum_log trigger'larinin olay_loglari tablosuna
 * yazdigi tum durum gecislerini tek ekranda gosteren denetim penceresi.
 */
public class TriggerLogDialog extends JDialog {

    private final UygulamaBaglami baglam;
    private final DefaultTableModel model;
    private final JTable tablo;
    private final Frame sahip;

    public TriggerLogDialog(Frame sahip, UygulamaBaglami baglam) {
        super(sahip, "MySQL Trigger Canlı Denetim İzleyici (olay_loglari)", false);
        this.sahip = sahip;
        this.baglam = baglam;

        setLayout(new BorderLayout(10, 10));
        getContentPane().setBackground(Tema.ARKA_PLAN);

        JPanel ust = new JPanel(new BorderLayout(0, 4));
        ust.setBackground(Tema.LACIVERT_KOYU);
        ust.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        JLabel lBaslik = new JLabel("MYSQL TRIGGER DENETİM İZLERİ — trg_olay_eklendi & trg_olay_durum_log");
        lBaslik.setFont(Tema.ALT_BASLIK);
        lBaslik.setForeground(Tema.YESIL);
        JLabel lAlt = new JLabel("Bu satırlar Java kodu tarafından değil, doğrudan MySQL AFTER INSERT / AFTER UPDATE Trigger'ları ile otomatik üretilmiştir. (Çift tıklayıp olay timeline'ını açın)");
        lAlt.setFont(Tema.KUCUK);
        lAlt.setForeground(Tema.METIN_IKINCIL);
        ust.add(lBaslik, BorderLayout.NORTH);
        ust.add(lAlt, BorderLayout.SOUTH);
        add(ust, BorderLayout.NORTH);

        model = new DefaultTableModel(
                new String[]{"Log #", "Olay #", "Tür", "İlçe", "Eski Durum", "Yeni Durum", "Zaman", "Trigger Notu"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        tablo = Tema.bosMesajliTablo(model, "Henüz olay_loglari tablosunda trigger kaydı bulunmuyor.");
        tablo.getColumnModel().getColumn(0).setPreferredWidth(54);
        tablo.getColumnModel().getColumn(1).setPreferredWidth(58);
        tablo.getColumnModel().getColumn(2).setPreferredWidth(92);
        tablo.getColumnModel().getColumn(3).setPreferredWidth(88);
        tablo.getColumnModel().getColumn(4).setPreferredWidth(110);
        tablo.getColumnModel().getColumn(5).setPreferredWidth(120);
        tablo.getColumnModel().getColumn(6).setPreferredWidth(130);
        tablo.getColumnModel().getColumn(7).setPreferredWidth(230);
        tablo.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) seciliOlayiAc();
            }
        });

        JPanel orta = Tema.kartPanel(10);
        orta.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        orta.add(Tema.kaydirma(tablo), BorderLayout.CENTER);
        add(orta, BorderLayout.CENTER);

        JPanel alt = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        alt.setBackground(Tema.KART);
        alt.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Tema.KENARLIK));
        JButton btnYenile = Tema.ikincilButon("Yenile");
        JButton btnAc = Tema.birincilButon("Seçili Olay Timeline'ını Aç");
        JButton btnKapat = Tema.ikincilButon("Kapat");
        btnYenile.addActionListener(e -> verileriYukle());
        btnAc.addActionListener(e -> seciliOlayiAc());
        btnKapat.addActionListener(e -> dispose());
        alt.add(btnYenile);
        alt.add(btnAc);
        alt.add(btnKapat);
        add(alt, BorderLayout.SOUTH);

        verileriYukle();
        setSize(980, 520);
        setLocationRelativeTo(sahip);
    }

    public final void verileriYukle() {
        model.setRowCount(0);
        if (baglam.getOlayLogDao() == null) return;
        List<OlayLogDao.OlayLogOzet> liste = baglam.getOlayLogDao().sonLoglariGetir(60);
        for (OlayLogDao.OlayLogOzet l : liste) {
            model.addRow(new Object[]{
                    l.id(),
                    l.olayId(),
                    l.olayTuru(),
                    l.bolgeAdi(),
                    l.eskiDurum() == null ? "-" : l.eskiDurum(),
                    l.yeniDurum(),
                    ZamanUtil.tarihSaat(l.degisimZamani()),
                    l.notMetni()
            });
        }
    }

    private void seciliOlayiAc() {
        int r = tablo.getSelectedRow();
        if (r < 0) {
            Tema.uyariGoster(this, "Lütfen listeden bir log satırı seçin.");
            return;
        }
        int olayId = (Integer) model.getValueAt(tablo.convertRowIndexToModel(r), 1);
        new OlayDetayDialog(sahip, baglam, olayId, true).setVisible(true);
    }
}
