package afet112.gui;

import afet112.dao.IstatistikDao;
import afet112.model.Bolge;
import afet112.model.Kullanici;
import afet112.service.DepremTatbikatiServisi;
import afet112.service.SimulasyonDinleyici;
import afet112.service.UygulamaBaglami;
import afet112.util.SesUtil;
import afet112.util.ZamanUtil;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Koyu Lacivert Komuta Merkezi Penceresi:
 * - Solda 224px tam komuta kenar cubugu (OPERASYON + HIZLI AKSIYON + profil/cikis).
 * - Sagda ortak ust baslik seridi (dinamik sayfa basligi + Demo/Test, Ses, Yardim, Canli Saat).
 * - Ortada secili sayfa icerigi (Canli Operasyon panosu veya yonetim ekranlari).
 */
public class AnaPencere extends JFrame implements SimulasyonDinleyici {

    private static final String SAYFA_CANLI = "CANLI";
    private static final String SAYFA_BINALAR = "BINALAR";
    private static final String SAYFA_TOPLANMA = "TOPLANMA";
    private static final String SAYFA_OLAYLAR = "OLAYLAR";
    private static final String SAYFA_EKIPLER = "EKIPLER";
    private static final String SAYFA_HASTANELER = "HASTANELER";
    private static final String SAYFA_ISTATISTIK = "ISTATISTIK";
    private static final String SAYFA_KULLANICILAR = "KULLANICILAR";

    private record SayfaBaslikBilgisi(String baslik, String altBaslik) {
    }

    private final UygulamaBaglami baglam;
    private final Kullanici kullanici;

    private final CardLayout kartDuzeni = new CardLayout();
    private final JPanel icerikAlani = new JPanel(kartDuzeni);
    private final Map<String, SidebarNavButon> navButonlar = new LinkedHashMap<>();
    private final Map<String, SayfaBaslikBilgisi> sayfaBasliklari = new LinkedHashMap<>();

    private final JLabel lblSayfaBaslik = new JLabel();
    private final JLabel lblSayfaAltBaslik = new JLabel();
    private final JLabel lblUstSaat = new JLabel("--.--.---- --:--");

    private final CanliOperasyonPaneli canliPanel;
    private final HasarliBinalarPaneli binalarPanel;
    private final ToplanmaAlanlariPaneli toplanmaPanel;
    private final OlaylarPaneli olaylarPanel;
    private final EkiplerPersonelPaneli ekipPanel;
    private final HastanelerPaneli hastanelerPanel;
    private final IstatistikRaporPaneli istatistikPanel;
    private final KullanicilarPaneli kullanicilarPanel;

    private SunumModuDialog sunumDialog;
    private TriggerLogDialog triggerDialog;
    private final Timer saatTimer;

    public AnaPencere(UygulamaBaglami baglam, Kullanici kullanici) {
        super("112 Afet Kriz Koordinasyon & Ekip Yönlendirme Merkezi");
        this.baglam = baglam;
        this.kullanici = kullanici;

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setLayout(new BorderLayout());
        getContentPane().setBackground(Tema.ARKA_PLAN);

        baglam.getSimulasyonServisi().baslangicKurtarmasi();
        canliPanel = new CanliOperasyonPaneli(
                this,
                baglam,
                this::bolgeBinalariniAc,
                this::yeniIhbarAc,
                this::depremTatbikatiAc,
                this::tsunamiTatbikatiAc,
                this::aracMenusuAc);
        binalarPanel = new HasarliBinalarPaneli(this, baglam, b -> {
            sayfaSec(SAYFA_CANLI);
            canliPanel.binayaOdaklan(b);
        });
        toplanmaPanel = new ToplanmaAlanlariPaneli(baglam, a -> {
            sayfaSec(SAYFA_CANLI);
            canliPanel.alanaOdaklan(a);
        });
        canliPanel.getHaritaPaneli().setToplanmaEkraniIstendiginde(() -> sayfaSec(SAYFA_TOPLANMA));
        olaylarPanel = new OlaylarPaneli(this, baglam);
        ekipPanel = new EkiplerPersonelPaneli(baglam);
        hastanelerPanel = new HastanelerPaneli(baglam);
        istatistikPanel = new IstatistikRaporPaneli(baglam);
        kullanicilarPanel = kullanici.yoneticiMi() ? new KullanicilarPaneli(baglam) : null;

        baglam.getSimulasyonServisi().dinleyiciEkle(this);
        baglam.getDepremTatbikatiServisi().setKarneDinleyici(karne ->
                SwingUtilities.invokeLater(() -> {
                    if (isShowing() && karne != null) {
                        karneGoster(karne);
                    }
                }));
        if (baglam.getKrizKararServisi() != null) {
            baglam.getKrizKararServisi().setKararDinleyici(karar ->
                    SwingUtilities.invokeLater(() -> {
                        if (isShowing() && karar != null) {
                            new KrizKararDialog(this, baglam, karar).setVisible(true);
                            tumPanelleriYenile();
                        }
                    }));
        }
        if (baglam.getVatandasSunucuServisi() != null) {
            try {
                baglam.getVatandasSunucuServisi().setIhbarDinleyici(() -> SwingUtilities.invokeLater(this::tumPanelleriYenile));
                baglam.getVatandasSunucuServisi().baslat(afet112.service.VatandasSunucuServisi.VARSAYILAN_PORT);
            } catch (RuntimeException ex) {
                baglam.getSimulasyonServisi().gunluk("[UYARI] Vatandaş 112 Web Sunucusu başlatılamadı: " + ex.getMessage());
            }
        }
        baglam.getSimulasyonServisi().baslat();

        sayfaBasliklari.put(SAYFA_CANLI, new SayfaBaslikBilgisi(
                "Canlı Operasyon & Kriz Haritası",
                "Anlık saha durumu, dinamik Dijkstra yönlendirmesi, uydu bina takibi ve canlı telsiz akışı"));
        sayfaBasliklari.put(SAYFA_BINALAR, new SayfaBaslikBilgisi(
                "Hasarlı & Yıkık Binalar",
                "Deprem sonrası enkaz, mahsur kişi durumu ve tahliye takibi"));
        sayfaBasliklari.put(SAYFA_TOPLANMA, new SayfaBaslikBilgisi(
                "Acil Toplanma Alanları & Çadır Kentler",
                "Tahliye edilen vatandaşların barınma dolulukları ve AFAD çadır kapasitesi"));
        sayfaBasliklari.put(SAYFA_OLAYLAR, new SayfaBaslikBilgisi(
                "Tüm Olaylar & İhbar Geçmişi",
                "Aktif ve kapanan tüm 112 acil çağrı kayıtları ve dışa aktarım"));
        sayfaBasliklari.put(SAYFA_EKIPLER, new SayfaBaslikBilgisi(
                "Ekipler & Personel Kadrosu",
                "15 uzman ekip türü (İHA, KBRN, Altyapı dahil) ve 67 saha birimi yönetimi"));
        sayfaBasliklari.put(SAYFA_HASTANELER, new SayfaBaslikBilgisi(
                "Hastaneler & Acil Kapasiteler",
                "Boş yatak durumu, canlı doluluk barları ve taburcu işlemleri"));
        sayfaBasliklari.put(SAYFA_ISTATISTIK, new SayfaBaslikBilgisi(
                "İstatistik & SQL Raporları",
                "İlçe yoğunluk grafikleri ve yazdırılabilir HTML operasyon raporu"));
        sayfaBasliklari.put(SAYFA_KULLANICILAR, new SayfaBaslikBilgisi(
                "Sistem Kullanıcıları",
                "Operatör ve yönetici erişim hesapları"));

        icerikAlani.setBackground(Tema.ARKA_PLAN);
        icerikAlani.add(canliPanel, SAYFA_CANLI);
        icerikAlani.add(arkaPanelaSar(binalarPanel), SAYFA_BINALAR);
        icerikAlani.add(arkaPanelaSar(toplanmaPanel), SAYFA_TOPLANMA);
        icerikAlani.add(arkaPanelaSar(olaylarPanel), SAYFA_OLAYLAR);
        icerikAlani.add(arkaPanelaSar(ekipPanel), SAYFA_EKIPLER);
        icerikAlani.add(arkaPanelaSar(hastanelerPanel), SAYFA_HASTANELER);
        icerikAlani.add(arkaPanelaSar(istatistikPanel), SAYFA_ISTATISTIK);
        if (kullanicilarPanel != null) {
            icerikAlani.add(arkaPanelaSar(kullanicilarPanel), SAYFA_KULLANICILAR);
        }

        JPanel sagAnaAlan = new JPanel(new BorderLayout());
        sagAnaAlan.setBackground(Tema.ARKA_PLAN);
        sagAnaAlan.add(ustBaslikCubuguOlustur(), BorderLayout.NORTH);
        sagAnaAlan.add(icerikAlani, BorderLayout.CENTER);

        add(solSidebarOlustur(), BorderLayout.WEST);
        add(sagAnaAlan, BorderLayout.CENTER);

        sayfaSec(SAYFA_CANLI);
        sayacRozetleriniGuncelle();

        saatGuncelle();
        saatTimer = new Timer(1000, e -> saatGuncelle());
        saatTimer.start();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                kapat();
            }
        });

        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_N, InputEvent.CTRL_DOWN_MASK), "yeniIhbar");
        getRootPane().getActionMap().put("yeniIhbar", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                yeniIhbarAc();
            }
        });

        setSize(1420, 860);
        setMinimumSize(new Dimension(1180, 740));
        setLocationRelativeTo(null);

        baglam.getYonlendirmeServisi().bekleyenleriYonlendir();
    }

    // ------------------------------------------------------------------
    //  Sol 224px Tam Komuta Kenar Cubugu (Command Sidebar)
    // ------------------------------------------------------------------

    private JPanel solSidebarOlustur() {
        JPanel sidebar = new JPanel(new BorderLayout(0, 8));
        sidebar.setBackground(Tema.SIDEBAR);
        sidebar.setPreferredSize(new Dimension(224, 0));
        sidebar.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, Tema.KENARLIK));

        // 1) Ust 112 Marka Blogu
        JPanel ustMarka = new JPanel(new BorderLayout(10, 0));
        ustMarka.setOpaque(false);
        ustMarka.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.KENARLIK),
                BorderFactory.createEmptyBorder(14, 14, 14, 14)));

        JLabel rozet = new JLabel("112", SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(225, 29, 72));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        rozet.setOpaque(false);
        rozet.setForeground(Color.WHITE);
        rozet.setFont(new Font("Segoe UI", Font.BOLD, 16));
        rozet.setPreferredSize(new Dimension(42, 42));

        JPanel markaMetin = new JPanel(new GridLayout(2, 1, 0, 1));
        markaMetin.setOpaque(false);
        JLabel lMarkaUst = new JLabel("AFET KRİZ");
        lMarkaUst.setFont(new Font("Segoe UI", Font.BOLD, 15));
        lMarkaUst.setForeground(Color.WHITE);
        JLabel lMarkaAlt = new JLabel("Komuta Merkezi");
        lMarkaAlt.setFont(Tema.KUCUK);
        lMarkaAlt.setForeground(Tema.METIN_IKINCIL);
        markaMetin.add(lMarkaUst);
        markaMetin.add(lMarkaAlt);

        ustMarka.add(rozet, BorderLayout.WEST);
        ustMarka.add(markaMetin, BorderLayout.CENTER);
        sidebar.add(ustMarka, BorderLayout.NORTH);

        // 2) Orta navigasyon ve hizli aksiyonlar
        JPanel orta = new JPanel();
        orta.setOpaque(false);
        orta.setLayout(new BoxLayout(orta, BoxLayout.Y_AXIS));
        orta.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        orta.add(bolumEtiketi("OPERASYON"));
        orta.add(Box.createVerticalStrut(5));
        navButonEkle(orta, SAYFA_CANLI, "Canlı Operasyon", Ikonlar.Tur.RADAR);
        navButonEkle(orta, SAYFA_BINALAR, "Hasarlı Binalar", Ikonlar.Tur.BINA);
        navButonEkle(orta, SAYFA_TOPLANMA, "Toplanma Alanları", Ikonlar.Tur.TOPLANMA);
        navButonEkle(orta, SAYFA_OLAYLAR, "Tüm Olaylar", Ikonlar.Tur.OLAY);
        navButonEkle(orta, SAYFA_EKIPLER, "Ekipler & Personel", Ikonlar.Tur.EKIP);
        navButonEkle(orta, SAYFA_HASTANELER, "Hastaneler", Ikonlar.Tur.HASTANE);
        navButonEkle(orta, SAYFA_ISTATISTIK, "İstatistik & Rapor", Ikonlar.Tur.ISTATISTIK);
        if (kullanicilarPanel != null) {
            navButonEkle(orta, SAYFA_KULLANICILAR, "Kullanıcılar", Ikonlar.Tur.KULLANICI);
        }

        orta.add(Box.createVerticalStrut(10));
        orta.add(bolumEtiketi("HIZLI AKSİYON"));
        orta.add(Box.createVerticalStrut(5));

        JButton btnYeniIhbar = hizliAksiyonButon(
                "+ Yeni İhbar (Ctrl+N)",
                Ikonlar.olustur(Ikonlar.Tur.ARTI, 15, Color.WHITE),
                new Color(225, 29, 72));
        btnYeniIhbar.addActionListener(e -> yeniIhbarAc());

        JButton btnDeprem = hizliAksiyonButon(
                "Deprem Tatbikatı",
                Ikonlar.olustur(Ikonlar.Tur.DEPREM, 15, Color.WHITE),
                new Color(217, 119, 6));
        btnDeprem.addActionListener(e -> depremTatbikatiAc());

        JButton btnTsunami = hizliAksiyonButon(
                "Tsunami Tatbikatı",
                Ikonlar.olustur(Ikonlar.Tur.TSUNAMI, 15, Color.WHITE),
                new Color(2, 132, 199));
        btnTsunami.addActionListener(e -> tsunamiTatbikatiAc());

        JButton btnOrman = hizliAksiyonButon(
                "Orman Yangını",
                Ikonlar.olustur(Ikonlar.Tur.ORMAN_YANGINI, 15, Color.WHITE),
                new Color(21, 128, 61));
        btnOrman.addActionListener(e -> ormanYanginiAc());

        JButton btnBogaz = hizliAksiyonButon(
                "Boğaz / KBRN",
                Ikonlar.olustur(Ikonlar.Tur.KBRN, 15, Color.WHITE),
                new Color(180, 83, 9));
        btnBogaz.addActionListener(e -> bogazKazasiAc());

        orta.add(btnYeniIhbar);
        orta.add(Box.createVerticalStrut(5));
        orta.add(btnDeprem);
        orta.add(Box.createVerticalStrut(5));
        orta.add(btnTsunami);
        orta.add(Box.createVerticalStrut(5));
        orta.add(btnOrman);
        orta.add(Box.createVerticalStrut(5));
        orta.add(btnBogaz);
        orta.add(Box.createVerticalGlue());

        sidebar.add(orta, BorderLayout.CENTER);

        // 3) Alt Profil & Oturumu Kapat Blogu
        JPanel alt = new JPanel(new BorderLayout(0, 10));
        alt.setOpaque(false);
        alt.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Tema.KENARLIK),
                BorderFactory.createEmptyBorder(12, 12, 12, 12)));

        JPanel profilSatir = new JPanel(new BorderLayout(10, 0));
        profilSatir.setOpaque(false);

        String initials = basHarfler(kullanici.getAdSoyad());
        JLabel avatar = new JLabel(initials, SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Tema.INDIGO);
                g2.fillOval(0, 0, 33, 33);
                g2.setColor(new Color(165, 180, 252, 180));
                g2.drawOval(0, 0, 33, 33);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        avatar.setFont(new Font("Segoe UI", Font.BOLD, 12));
        avatar.setForeground(Color.WHITE);
        avatar.setPreferredSize(new Dimension(34, 34));

        JPanel kimlikMetin = new JPanel(new GridLayout(2, 1, 0, 1));
        kimlikMetin.setOpaque(false);
        JLabel lAd = new JLabel(kullanici.getAdSoyad());
        lAd.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lAd.setForeground(Color.WHITE);
        JLabel lRol = new JLabel(kullanici.getRol().getEtiket());
        lRol.setFont(Tema.KUCUK);
        lRol.setForeground(Tema.METIN_IKINCIL);
        kimlikMetin.add(lAd);
        kimlikMetin.add(lRol);

        profilSatir.add(avatar, BorderLayout.WEST);
        profilSatir.add(kimlikMetin, BorderLayout.CENTER);

        JButton btnCikis = Tema.ustBarButon("Oturumu Kapat",
                Ikonlar.olustur(Ikonlar.Tur.CIKIS, 14, Tema.METIN_IKINCIL));
        btnCikis.setHorizontalAlignment(SwingConstants.LEFT);
        btnCikis.setBorder(BorderFactory.createEmptyBorder(7, 12, 7, 12));
        btnCikis.addActionListener(e -> oturumuKapat());

        alt.add(profilSatir, BorderLayout.NORTH);
        alt.add(btnCikis, BorderLayout.SOUTH);
        sidebar.add(alt, BorderLayout.SOUTH);

        return sidebar;
    }

    private JPanel bolumEtiketi(String metin) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 18));
        p.setAlignmentX(LEFT_ALIGNMENT);
        JLabel l = new JLabel(metin);
        l.setFont(new Font("Segoe UI", Font.BOLD, 10));
        l.setForeground(new Color(100, 116, 139));
        l.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 0));
        p.add(l, BorderLayout.WEST);
        return p;
    }

    private void navButonEkle(JPanel konteyner, String anahtar, String etiket, Ikonlar.Tur ikon) {
        SidebarNavButon b = new SidebarNavButon(etiket, ikon);
        b.addActionListener(e -> sayfaSec(anahtar));
        navButonlar.put(anahtar, b);
        konteyner.add(b);
        konteyner.add(Box.createVerticalStrut(2));
    }

    private JButton hizliAksiyonButon(String metin, javax.swing.Icon ikon, Color arkaPlan) {
        JButton b = Tema.buton(metin, ikon, arkaPlan, Color.WHITE);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setIconTextGap(9);
        b.setAlignmentX(LEFT_ALIGNMENT);
        b.setFont(new Font("Segoe UI", Font.BOLD, 12));
        b.setBorder(BorderFactory.createEmptyBorder(7, 12, 7, 10));
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        b.setPreferredSize(new Dimension(204, 32));
        return b;
    }

    // ------------------------------------------------------------------
    //  Sag Ortak Ust Baslik Seridi
    // ------------------------------------------------------------------

    private JPanel ustBaslikCubuguOlustur() {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setBackground(Tema.KART_YUZEY);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.KENARLIK),
                BorderFactory.createEmptyBorder(9, 16, 9, 16)));

        JPanel sol = new JPanel(new GridLayout(2, 1, 0, 1));
        sol.setOpaque(false);
        lblSayfaBaslik.setFont(new Font("Segoe UI", Font.BOLD, 15));
        lblSayfaBaslik.setForeground(Tema.METIN);
        lblSayfaAltBaslik.setFont(Tema.KUCUK);
        lblSayfaAltBaslik.setForeground(Tema.METIN_IKINCIL);
        sol.add(lblSayfaBaslik);
        sol.add(lblSayfaAltBaslik);

        JPanel sag = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        sag.setOpaque(false);

        JButton btnVatandas = Tema.buton("Vatandaş 112",
                Ikonlar.olustur(Ikonlar.Tur.TELEFON, 12, Color.WHITE),
                new Color(13, 148, 136), Color.WHITE);
        btnVatandas.setFont(Tema.KUCUK_KALIN);
        btnVatandas.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        btnVatandas.setToolTipText("Gömülü HTTP/REST Vatandaş 112 Telefon Simülatörü & Web Portalını aç");
        btnVatandas.addActionListener(e -> vatandasPortalAc());

        JButton btnSunum = Tema.buton("5 Dk Sunum",
                Ikonlar.olustur(Ikonlar.Tur.SUNUM, 12, Color.WHITE),
                new Color(109, 40, 217), Color.WHITE);
        btnSunum.setFont(Tema.KUCUK_KALIN);
        btnSunum.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        btnSunum.setToolTipText("5 dakikalık canlı sunum sihirbazını ve zamanlayıcıyı aç");
        btnSunum.addActionListener(e -> sunumModuAc());

        JButton btnDemo = Tema.buton("+ Demo / Test",
                Ikonlar.olustur(Ikonlar.Tur.ARTI, 12, Color.WHITE),
                new Color(37, 99, 235), Color.WHITE);
        btnDemo.setFont(Tema.KUCUK_KALIN);
        btnDemo.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        btnDemo.setToolTipText("Rastgele ihbar, tatbikatlar, rota testi ve hızlı simülasyon araçları");
        btnDemo.addActionListener(e -> aracMenusuAc(btnDemo));

        JButton btnSes = Tema.ustBarButon(
                SesUtil.isAcik() ? "Ses: Açık" : "Ses: Kapalı",
                Ikonlar.olustur(SesUtil.isAcik() ? Ikonlar.Tur.SES_ACIK : Ikonlar.Tur.SES_KAPALI, 14, Tema.METIN));
        btnSes.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        btnSes.addActionListener(e -> {
            boolean yeni = !SesUtil.isAcik();
            SesUtil.setAcik(yeni);
            btnSes.setText(yeni ? "Ses: Açık" : "Ses: Kapalı");
            btnSes.setIcon(Ikonlar.olustur(yeni ? Ikonlar.Tur.SES_ACIK : Ikonlar.Tur.SES_KAPALI, 14, Tema.METIN));
            if (yeni) SesUtil.bildirimSesiCal();
        });

        JButton btnYardim = Tema.ustBarButon("Yardım",
                Ikonlar.olustur(Ikonlar.Tur.YARDIM, 14, Tema.METIN));
        btnYardim.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        btnYardim.addActionListener(e -> new YardimDialog(this).setVisible(true));

        JPanel saatKapsul = new JPanel(new BorderLayout());
        saatKapsul.setBackground(Tema.SIDEBAR);
        saatKapsul.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Tema.KENARLIK, 1),
                BorderFactory.createEmptyBorder(5, 10, 5, 10)));
        lblUstSaat.setFont(Tema.MONO);
        lblUstSaat.setForeground(Tema.METIN);
        saatKapsul.add(lblUstSaat, BorderLayout.CENTER);

        sag.add(btnVatandas);
        sag.add(btnSunum);
        sag.add(btnDemo);
        sag.add(btnSes);
        sag.add(btnYardim);
        sag.add(saatKapsul);

        bar.add(sol, BorderLayout.WEST);
        bar.add(sag, BorderLayout.EAST);
        return bar;
    }

    private JPanel arkaPanelaSar(JComponent icerik) {
        JPanel kap = new JPanel(new BorderLayout());
        kap.setBackground(Tema.ARKA_PLAN);
        kap.setBorder(BorderFactory.createEmptyBorder(10, 12, 12, 12));
        kap.add(icerik, BorderLayout.CENTER);
        return kap;
    }

    private void sayfaSec(String anahtar) {
        kartDuzeni.show(icerikAlani, anahtar);
        for (Map.Entry<String, SidebarNavButon> e : navButonlar.entrySet()) {
            e.getValue().setSecili(e.getKey().equals(anahtar));
        }
        SayfaBaslikBilgisi bilgi = sayfaBasliklari.get(anahtar);
        if (bilgi != null) {
            lblSayfaBaslik.setText(bilgi.baslik());
            lblSayfaAltBaslik.setText(bilgi.altBaslik());
        }
        if (SAYFA_ISTATISTIK.equals(anahtar)) {
            istatistikPanel.verileriYenile();
        } else if (SAYFA_HASTANELER.equals(anahtar)) {
            hastanelerPanel.verileriYenile();
        } else if (SAYFA_BINALAR.equals(anahtar)) {
            binalarPanel.verileriYenile();
        } else if (SAYFA_TOPLANMA.equals(anahtar)) {
            toplanmaPanel.verileriYenile();
        }
    }

    private void bolgeBinalariniAc(Bolge bolge) {
        sayfaSec(SAYFA_BINALAR);
        binalarPanel.filtreBolgeSec(bolge);
    }

    private void aracMenusuAc(JButton kaynak) {
        JPopupMenu menu = new JPopupMenu();

        JMenuItem miRastgele = new JMenuItem("Rastgele Tek İhbar Üret");
        miRastgele.setFont(Tema.NORMAL);
        miRastgele.addActionListener(e -> {
            sayfaSec(SAYFA_CANLI);
            baglam.getOlayServisi().rastgeleTestIhbariOlustur(kullanici);
            tumPanelleriYenile();
        });

        JMenuItem miTatbikat = new JMenuItem("Deprem Tatbikatı Başlat (Sismik Simülatör)...");
        miTatbikat.setFont(Tema.KALIN);
        miTatbikat.addActionListener(e -> depremTatbikatiAc());

        JMenuItem miTsunami = new JMenuItem("Tsunami Alarmı Başlat (Marmara Kıyı Simülatörü)...");
        miTsunami.setFont(Tema.KALIN);
        miTsunami.addActionListener(e -> tsunamiTatbikatiAc());

        JMenuItem miOrman = new JMenuItem("Orman Yangını Tatbikatı Başlat (Uçak + Arazöz)...");
        miOrman.setFont(Tema.KALIN);
        miOrman.addActionListener(e -> ormanYanginiAc());

        JMenuItem miBogaz = new JMenuItem("Boğaz Gemi Kazası & KBRN Alarmı Başlat...");
        miBogaz.setFont(Tema.KALIN);
        miBogaz.addActionListener(e -> bogazKazasiAc());

        JMenuItem miVatandas = new JMenuItem("Vatandaş 112 Telefon & HTTP Web Simülatörü...");
        miVatandas.setFont(Tema.KALIN);
        miVatandas.addActionListener(e -> vatandasPortalAc());

        JMenuItem miSurprizKarar = new JMenuItem("Sürpriz Kriz Kararı Göster (A/B Demo)");
        miSurprizKarar.setFont(Tema.KALIN);
        miSurprizKarar.addActionListener(e -> {
            if (baglam.getKrizKararServisi() != null) {
                baglam.getKrizKararServisi().rastgeleSurprizTetikle();
            }
        });

        JMenuItem miTts = new JMenuItem("Telsiz Sesli Anons (TTS): "
                + (SesUtil.isSesliAnonsAcik() ? "Açık (Kapat)" : "Kapalı (Aç)"));
        miTts.setFont(Tema.NORMAL);
        miTts.addActionListener(e -> {
            boolean yeniTts = !SesUtil.isSesliAnonsAcik();
            SesUtil.setSesliAnonsAcik(yeniTts);
            baglam.getSimulasyonServisi().gunluk("[TELSİZ TTS] Sesli Türkçe telsiz anonsu: "
                    + (yeniTts ? "AÇIK" : "KAPALI"));
        });

        JMenuItem miRota = new JMenuItem("Dijkstra Rota Test Aracı (Kara + Hava + Deniz)");
        miRota.setFont(Tema.NORMAL);
        miRota.addActionListener(e -> {
            sayfaSec(SAYFA_CANLI);
            canliPanel.rotaTestiAc();
        });

        JMenuItem miKuyruk = new JMenuItem("Kuyrukta Bekleyenleri Yeniden Yönlendir");
        miKuyruk.setFont(Tema.NORMAL);
        miKuyruk.addActionListener(e -> {
            int n = baglam.getYonlendirmeServisi().bekleyenleriYonlendir();
            Tema.bilgiGoster(this, n > 0 ? n + " yeni ekip yönlendirildi." : "Yönlendirilebilecek bekleyen olay bulunamadı.");
            tumPanelleriYenile();
        });

        JMenuItem miYollar = new JMenuItem("Kapalı Tüm Yolları Aç");
        miYollar.setFont(Tema.NORMAL);
        miYollar.addActionListener(e -> {
            baglam.getYonlendirmeServisi().tumYollariAc();
            tumPanelleriYenile();
        });

        JMenuItem miYataklar = new JMenuItem("Tüm Hastane Yataklarını Boşalt");
        miYataklar.setFont(Tema.NORMAL);
        miYataklar.addActionListener(e -> {
            baglam.getHastaneServisi().tumYataklariBosalt();
            tumPanelleriYenile();
        });

        JMenuItem miToplanmaSifirla = new JMenuItem("Toplanma Alanlarını Sıfırla");
        miToplanmaSifirla.setFont(Tema.NORMAL);
        miToplanmaSifirla.addActionListener(e -> {
            if (baglam.getToplanmaAlaniServisi() != null) {
                baglam.getToplanmaAlaniServisi().tumAlanlariSifirla();
                tumPanelleriYenile();
            }
        });

        JMenuItem miSunum = new JMenuItem("5 Dakikalık Sunum Sihirbazı...");
        miSunum.setFont(Tema.KALIN);
        miSunum.addActionListener(e -> sunumModuAc());

        JMenuItem miKarne = new JMenuItem("Son Operasyon Karnesini Göster");
        miKarne.setFont(Tema.NORMAL);
        miKarne.addActionListener(e -> sonKarneyiAc());

        JMenuItem miTrigger = new JMenuItem("MySQL Trigger Log İzleyici...");
        miTrigger.setFont(Tema.NORMAL);
        miTrigger.addActionListener(e -> triggerLogAc());

        JMenuItem miYardim = new JMenuItem("Kullanım Kılavuzu & Yardım");
        miYardim.setFont(Tema.NORMAL);
        miYardim.addActionListener(e -> new YardimDialog(this).setVisible(true));

        menu.add(miSunum);
        menu.add(miKarne);
        menu.add(miTrigger);
        menu.addSeparator();
        menu.add(miRastgele);
        menu.add(miTatbikat);
        menu.add(miTsunami);
        menu.add(miOrman);
        menu.add(miBogaz);
        menu.add(miVatandas);
        menu.add(miSurprizKarar);
        menu.addSeparator();
        menu.add(miTts);
        menu.add(miRota);
        menu.add(miKuyruk);
        menu.add(miYollar);
        menu.add(miYataklar);
        menu.add(miToplanmaSifirla);
        menu.addSeparator();
        menu.add(miYardim);
        menu.show(kaynak, 0, kaynak.getHeight() + 4);
    }

    private void sunumModuAc() {
        sayfaSec(SAYFA_CANLI);
        if (sunumDialog == null || !sunumDialog.isDisplayable()) {
            sunumDialog = new SunumModuDialog(
                    this, baglam, kullanici,
                    () -> {
                        sayfaSec(SAYFA_CANLI);
                        tumPanelleriYenile();
                    },
                    this::sonKarneyiAc,
                    this::triggerLogAc,
                    this::kadikoyStoredProcGoster);
        }
        sunumDialog.setVisible(true);
        sunumDialog.toFront();
    }

    private void triggerLogAc() {
        if (triggerDialog == null || !triggerDialog.isDisplayable()) {
            triggerDialog = new TriggerLogDialog(this, baglam);
        } else {
            triggerDialog.verileriYukle();
        }
        triggerDialog.setVisible(true);
        triggerDialog.toFront();
    }

    private void sonKarneyiAc() {
        DepremTatbikatiServisi.OperasyonKarnesi karne = baglam.getDepremTatbikatiServisi().getSonKarne();
        if (karne == null) {
            Tema.bilgiGoster(this, "Henüz tamamlanmış bir tatbikat karnesi yok.\nÖnce bir Deprem, Tsunami veya Orman Yangını tatbikatı tamamlayın.");
            return;
        }
        karneGoster(karne);
    }

    private void karneGoster(DepremTatbikatiServisi.OperasyonKarnesi karne) {
        new OperasyonKarnesiDialog(
                this, karne, baglam.getRaporServisi(),
                () -> sayfaSec(SAYFA_BINALAR)).setVisible(true);
    }

    private void kadikoyStoredProcGoster() {
        try {
            IstatistikDao.BolgeOzeti o = baglam.getIstatistikDao().bolgeOzetiGetir(11);
            String mesaj = String.format(
                    "Bölge               : %s (Nüfus: %,d)\n"
                  + "Merkez Ekip Sayısı  : %d ekip\n"
                  + "Toplam Olay         : %d\n"
                  + "Aktif Olay          : %d\n"
                  + "Tamamlanan Olay     : %d\n"
                  + "Toplam Etkilenen    : %d kişi\n"
                  + "Ort. Kapanış Süresi : %.1f dk\n\n"
                  + "(MySQL Stored Procedure 'sp_bolge_ozet' — CallableStatement kanıtı)",
                    o.bolgeAdi(), o.nufus(), o.merkezEkipSayisi(), o.toplamOlay(),
                    o.aktifOlay(), o.tamamlananOlay(), o.toplamEtkilenen(), o.ortSureDk());
            Tema.bilgiGoster(this, mesaj);
        } catch (RuntimeException ex) {
            Tema.hataGoster(this, ex.getMessage());
        }
    }

    private void yeniIhbarAc() {
        YeniIhbarDialog d = new YeniIhbarDialog(this, baglam);
        d.setVisible(true);
        if (d.isKaydedildi()) tumPanelleriYenile();
    }

    private void depremTatbikatiAc() {
        DepremTatbikatiDialog dialog = new DepremTatbikatiDialog(this, baglam);
        dialog.setVisible(true);
        if (dialog.isBaslatildi()) {
            sayfaSec(SAYFA_CANLI);
            tumPanelleriYenile();
        }
    }

    private void tsunamiTatbikatiAc() {
        TsunamiTatbikatiDialog dialog = new TsunamiTatbikatiDialog(this, baglam);
        dialog.setVisible(true);
        if (dialog.isBaslatildi()) {
            sayfaSec(SAYFA_CANLI);
            tumPanelleriYenile();
        }
    }

    private void ormanYanginiAc() {
        OrmanYanginiDialog dialog = new OrmanYanginiDialog(this, baglam);
        dialog.setVisible(true);
        if (dialog.isBaslatildi()) {
            sayfaSec(SAYFA_CANLI);
            tumPanelleriYenile();
        }
    }

    private void bogazKazasiAc() {
        BogazKazasiDialog dialog = new BogazKazasiDialog(this, baglam);
        dialog.setVisible(true);
        if (dialog.isBaslatildi()) {
            sayfaSec(SAYFA_CANLI);
            tumPanelleriYenile();
        }
    }

    private void vatandasPortalAc() {
        sayfaSec(SAYFA_CANLI);
        new VatandasIhbarSimDialog(this, baglam).setVisible(true);
    }

    private void saatGuncelle() {
        LocalDateTime simdi = LocalDateTime.now();
        lblUstSaat.setText(ZamanUtil.tarihSaat(simdi));
        canliPanel.saatGuncelle(ZamanUtil.saat(simdi));
    }

    private void sayacRozetleriniGuncelle() {
        SidebarNavButon canliNav = navButonlar.get(SAYFA_CANLI);
        if (canliNav != null) {
            canliNav.setRozetSayisi(baglam.getOlayServisi().aktifOlaylarSirali().size(), Tema.KIRMIZI);
        }
        SidebarNavButon binaNav = navButonlar.get(SAYFA_BINALAR);
        if (binaNav != null) {
            long hasarSay = baglam.getDepremTatbikatiServisi().tumHasarliBinalar().stream()
                    .filter(b -> b.getDurum().aktifHasarMi())
                    .count();
            binaNav.setRozetSayisi((int) hasarSay, Tema.TURUNCU);
        }
    }

    private void tumPanelleriYenile() {
        canliPanel.verileriYenile();
        binalarPanel.verileriYenile();
        toplanmaPanel.verileriYenile();
        olaylarPanel.verileriYenile();
        ekipPanel.verileriYenile();
        hastanelerPanel.verileriYenile();
        if (kullanicilarPanel != null) {
            kullanicilarPanel.verileriYenile();
        }
        sayacRozetleriniGuncelle();
    }

    private String basHarfler(String adSoyad) {
        if (adSoyad == null || adSoyad.isBlank()) return "112";
        String[] parcalar = adSoyad.trim().split("\\s+");
        if (parcalar.length == 1) return parcalar[0].substring(0, Math.min(2, parcalar[0].length())).toUpperCase();
        return ("" + parcalar[0].charAt(0) + parcalar[parcalar.length - 1].charAt(0)).toUpperCase();
    }

    // ------------------------------------------------------------------
    //  SimulasyonDinleyici (Arka plan thread'inden EDT'ye guvenli gecis)
    // ------------------------------------------------------------------

    @Override
    public void gunlukMesaji(String mesaj) {
        SwingUtilities.invokeLater(() -> canliPanel.gunlukSatiriEkle(mesaj));
    }

    @Override
    public void durumDegisti() {
        SwingUtilities.invokeLater(this::tumPanelleriYenile);
    }

    private void kaynaklariDurdur() {
        saatTimer.stop();
        canliPanel.durdur();
        SesUtil.aktifAnonsDurdur();
        baglam.getDepremTatbikatiServisi().setKarneDinleyici(null);
        if (baglam.getKrizKararServisi() != null) {
            baglam.getKrizKararServisi().setKararDinleyici(null);
        }
        if (baglam.getVatandasSunucuServisi() != null) {
            baglam.getVatandasSunucuServisi().setIhbarDinleyici(null);
            baglam.getVatandasSunucuServisi().durdur();
        }
        if (sunumDialog != null) sunumDialog.dispose();
        if (triggerDialog != null) triggerDialog.dispose();
        baglam.getSimulasyonServisi().dinleyiciCikar(this);
        baglam.getSimulasyonServisi().durdur();
    }

    private void oturumuKapat() {
        if (!Tema.onayIste(this, "Oturumu kapatıp giriş ekranına dönmek istiyor musunuz?")) return;
        kaynaklariDurdur();
        baglam.getKimlikServisi().cikisYap();
        dispose();
        new GirisEkrani(baglam).setVisible(true);
    }

    private void kapat() {
        if (!Tema.onayIste(this, "Uygulamadan çıkmak istiyor musunuz?")) return;
        kaynaklariDurdur();
        dispose();
        System.exit(0);
    }

    /** Sol kenar cubugunda yatay ikon + metin + sagda opsiyonel bildirim sayaci gosteren buton. */
    private static class SidebarNavButon extends JButton {
        private final String etiket;
        private final Ikonlar.Tur ikonTuru;
        private boolean secili;
        private int rozetSayisi;
        private Color rozetRengi = Tema.KIRMIZI;

        SidebarNavButon(String etiket, Ikonlar.Tur ikonTuru) {
            this.etiket = etiket;
            this.ikonTuru = ikonTuru;
            setFocusPainted(false);
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setRolloverEnabled(true);
            setAlignmentX(LEFT_ALIGNMENT);
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 33));
            setPreferredSize(new Dimension(204, 33));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(etiket);
        }

        void setSecili(boolean secili) {
            this.secili = secili;
            repaint();
        }

        void setRozetSayisi(int sayi, Color renk) {
            if (this.rozetSayisi == sayi && this.rozetRengi.equals(renk)) return;
            this.rozetSayisi = sayi;
            this.rozetRengi = renk;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            if (secili) {
                g2.setColor(new Color(23, 39, 68));
                g2.fillRoundRect(0, 1, w - 1, h - 2, 8, 8);
                g2.setColor(new Color(38, 62, 102));
                g2.drawRoundRect(0, 1, w - 1, h - 2, 8, 8);
                g2.setColor(Tema.CAMGOBEGI);
                g2.fillRoundRect(2, 7, 3, h - 14, 3, 3);
            } else if (getModel().isRollover()) {
                g2.setColor(new Color(19, 32, 56));
                g2.fillRoundRect(0, 1, w - 1, h - 2, 8, 8);
            }

            Color icRenk = secili ? Color.WHITE : Tema.METIN_IKINCIL;
            Ikonlar.olustur(ikonTuru, 16, secili ? Tema.CAMGOBEGI : icRenk)
                    .paintIcon(this, g2, 12, (h - 16) / 2);

            g2.setFont(new Font("Segoe UI", secili ? Font.BOLD : Font.PLAIN, 12));
            g2.setColor(icRenk);
            FontMetrics fm = g2.getFontMetrics();
            int textY = (h - fm.getHeight()) / 2 + fm.getAscent();
            g2.drawString(etiket, 36, textY);

            if (rozetSayisi > 0) {
                String s = rozetSayisi > 99 ? "99+" : String.valueOf(rozetSayisi);
                g2.setFont(new Font("Segoe UI", Font.BOLD, 10));
                FontMetrics rfm = g2.getFontMetrics();
                int rw = Math.max(20, rfm.stringWidth(s) + 10);
                int rh = 17;
                int rx = w - rw - 8;
                int ry = (h - rh) / 2;
                g2.setColor(rozetRengi);
                g2.fillRoundRect(rx, ry, rw, rh, 9, 9);
                g2.setColor(Color.WHITE);
                g2.drawString(s, rx + (rw - rfm.stringWidth(s)) / 2, ry + 12);
            }
            g2.dispose();
        }
    }
}
