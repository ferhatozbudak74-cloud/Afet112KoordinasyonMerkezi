package afet112.gui;

import afet112.exception.KimlikDogrulamaException;
import afet112.model.Kullanici;
import afet112.service.UygulamaBaglami;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;

/** Modern koyu komuta merkezi giris ekrani. */
public class GirisEkrani extends JFrame {

    private final UygulamaBaglami baglam;
    private final JTextField txtKullanici = new JTextField(18);
    private final JPasswordField txtSifre = new JPasswordField(18);
    private final JLabel lblHata = new JLabel(" ");

    public GirisEkrani(UygulamaBaglami baglam) {
        super("112 Afet Kriz Koordinasyon Merkezi — Giriş");
        this.baglam = baglam;

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setResizable(false);
        setLayout(new BorderLayout());
        getContentPane().setBackground(Tema.ARKA_PLAN);

        JPanel disSarma = new JPanel(new BorderLayout(0, 14));
        disSarma.setBackground(Tema.ARKA_PLAN);
        disSarma.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        // 1) Ust marka karti (taktik radar cizgili karbon afis)
        JPanel ust = new JPanel(new BorderLayout(14, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Tema.SIDEBAR);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
                g2.setColor(new Color(20, 184, 166, 22));
                for (int x = 16; x < getWidth(); x += 26) {
                    g2.drawLine(x, 2, x - 18, getHeight() - 3);
                }
                g2.setColor(Tema.TEAL);
                g2.fillRoundRect(16, 1, Math.max(40, getWidth() - 33), 2, 2, 2);
                g2.setColor(Tema.KENARLIK);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
                g2.dispose();
            }
        };
        ust.setOpaque(false);
        ust.setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        JLabel rozet = new JLabel("112", SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(220, 38, 38));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        rozet.setOpaque(false);
        rozet.setForeground(Color.WHITE);
        rozet.setFont(new Font("Segoe UI", Font.BOLD, 22));
        rozet.setPreferredSize(new Dimension(62, 46));

        JPanel baslikMetin = new JPanel(new GridLayout(3, 1, 0, 1));
        baslikMetin.setOpaque(false);
        JLabel l1 = new JLabel("AFET KRİZ KOORDİNASYON");
        l1.setFont(new Font("Segoe UI", Font.BOLD, 16));
        l1.setForeground(Color.WHITE);
        JLabel l2 = new JLabel("Acil Çağrı & Ekip Yönlendirme Merkezi");
        l2.setFont(Tema.KUCUK);
        l2.setForeground(new Color(148, 163, 184));

        JPanel canliSatir = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        canliSatir.setOpaque(false);
        JPanel nokta = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Tema.YESIL);
                g2.fillOval(0, 2, 8, 8);
                g2.dispose();
            }
        };
        nokta.setOpaque(false);
        nokta.setPreferredSize(new Dimension(9, 12));
        JLabel lCanli = new JLabel("CANLI SİSTEM • MySQL Bağlı");
        lCanli.setFont(new Font("Segoe UI", Font.BOLD, 10));
        lCanli.setForeground(Tema.CAMGOBEGI);
        canliSatir.add(nokta);
        canliSatir.add(lCanli);

        baslikMetin.add(l1);
        baslikMetin.add(l2);
        baslikMetin.add(canliSatir);

        ust.add(rozet, BorderLayout.WEST);
        ust.add(baslikMetin, BorderLayout.CENTER);
        disSarma.add(ust, BorderLayout.NORTH);

        // 2) Form karti
        JPanel form = Tema.kartPanel(22);
        JPanel formIc = new JPanel();
        formIc.setLayout(new BoxLayout(formIc, BoxLayout.Y_AXIS));
        formIc.setOpaque(false);

        txtKullanici.setFont(Tema.NORMAL);
        txtSifre.setFont(Tema.NORMAL);
        txtKullanici.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        txtSifre.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        txtKullanici.setAlignmentX(LEFT_ALIGNMENT);
        txtSifre.setAlignmentX(LEFT_ALIGNMENT);

        formIc.add(etiket("Kullanıcı Adı"));
        formIc.add(Box.createVerticalStrut(5));
        formIc.add(txtKullanici);
        formIc.add(Box.createVerticalStrut(14));
        formIc.add(etiket("Şifre"));
        formIc.add(Box.createVerticalStrut(5));
        formIc.add(txtSifre);
        formIc.add(Box.createVerticalStrut(8));

        lblHata.setFont(Tema.KUCUK_KALIN);
        lblHata.setForeground(Tema.KIRMIZI);
        lblHata.setAlignmentX(LEFT_ALIGNMENT);
        formIc.add(lblHata);
        formIc.add(Box.createVerticalStrut(10));

        JButton btnGiris = Tema.acilButon("Komuta Merkezine Giriş Yap");
        btnGiris.setAlignmentX(LEFT_ALIGNMENT);
        btnGiris.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        btnGiris.addActionListener(e -> girisDenemesi());
        formIc.add(btnGiris);
        formIc.add(Box.createVerticalStrut(16));

        // Hazir hesaplar
        JPanel demo = new JPanel(new BorderLayout(6, 8));
        demo.setBackground(Tema.TABLO_BASLIK);
        demo.setBorder(Tema.kartKenarlik(10));
        demo.setAlignmentX(LEFT_ALIGNMENT);
        demo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));

        JLabel lblDemo = new JLabel("<html><b>Hazır Hesaplar:</b> admin / admin123 &nbsp;•&nbsp; operator / 112112</html>");
        lblDemo.setFont(Tema.KUCUK);
        lblDemo.setForeground(Tema.METIN_IKINCIL);

        JPanel hizli = new JPanel(new GridLayout(1, 2, 8, 0));
        hizli.setOpaque(false);
        JButton bAdmin = Tema.ikincilButon("Yönetici Doldur");
        JButton bOp = Tema.ikincilButon("Operatör Doldur");
        bAdmin.setFont(Tema.KUCUK_KALIN);
        bOp.setFont(Tema.KUCUK_KALIN);
        bAdmin.addActionListener(e -> {
            txtKullanici.setText("admin");
            txtSifre.setText("admin123");
            lblHata.setText(" ");
        });
        bOp.addActionListener(e -> {
            txtKullanici.setText("operator");
            txtSifre.setText("112112");
            lblHata.setText(" ");
        });
        hizli.add(bAdmin);
        hizli.add(bOp);

        demo.add(lblDemo, BorderLayout.NORTH);
        demo.add(hizli, BorderLayout.CENTER);
        formIc.add(demo);

        form.add(formIc, BorderLayout.CENTER);
        disSarma.add(form, BorderLayout.CENTER);
        add(disSarma, BorderLayout.CENTER);

        getRootPane().setDefaultButton(btnGiris);
        setSize(460, 550);
        setLocationRelativeTo(null);
    }

    private JLabel etiket(String metin) {
        JLabel l = new JLabel(metin);
        l.setFont(Tema.KALIN);
        l.setForeground(Tema.METIN);
        l.setAlignmentX(LEFT_ALIGNMENT);
        return l;
    }

    private void girisDenemesi() {
        try {
            Kullanici kullanici = baglam.getKimlikServisi()
                    .girisYap(txtKullanici.getText(), new String(txtSifre.getPassword()));
            AnaPencere pencere = new AnaPencere(baglam, kullanici);
            pencere.setVisible(true);
            dispose();
        } catch (KimlikDogrulamaException ex) {
            lblHata.setText(ex.getMessage());
            txtSifre.setText("");
            txtSifre.requestFocusInWindow();
        } catch (RuntimeException ex) {
            Tema.hataGoster(this, ex.getMessage());
        }
    }
}
