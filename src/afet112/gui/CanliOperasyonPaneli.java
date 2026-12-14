package afet112.gui;

import afet112.dao.IstatistikDao;
import afet112.exception.GecersizVeriException;
import afet112.exception.MusaitEkipYokException;
import afet112.model.Bolge;
import afet112.model.EkipDurumu;
import afet112.model.HasarliBina;
import afet112.model.OlayDurumu;
import afet112.model.OrtamKosulu;
import afet112.model.ToplanmaAlani;
import afet112.model.ekip.Ekip;
import afet112.model.olay.Olay;
import afet112.service.SimulasyonServisi;
import afet112.service.UygulamaBaglami;
import afet112.util.ZamanUtil;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextPane;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.text.BadLocationException;
import javax.swing.text.Style;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.Consumer;

/**
 * Canli Operasyon & Kriz Haritasi Panosu:
 * - Ustte 5 adet ust-vurgulu telemetri KPI karti
 * - Solda kontrolleriyle cercevelenmis Istanbul Canli Kriz Haritasi (Uydu / Koyu / Aydinlik)
 * - Sagda eszamanli 3 yiginli kart: Aktif Olaylar & Binalar, Sahadaki Ekipler, Canli Telsiz Akisi
 */
public class CanliOperasyonPaneli extends JPanel {

    /** Sahadaki ekipler tablosunda ince parlak ilerleme cubugu cizmek icin tasiyici kayit. */
    private record IlerlemeVerisi(int yuzde, int kalanSn, SimulasyonServisi.Faz faz, boolean yolBekliyor) {
    }

    private final Frame anaPencere;
    private final UygulamaBaglami baglam;

    private final HaritaPaneli haritaPaneli;

    // Ust 5 KPI deger etiketi
    private final JLabel lblAktifOlay = new JLabel("0");
    private final JLabel lblBekleyen = new JLabel("0");
    private final JLabel lblMusaitEkip = new JLabel("0 / 0");
    private final JLabel lblGorevdeEkip = new JLabel("0");
    private final JLabel lblHasarliBina = new JLabel("0");

    // Harita baslik & ortam/katman kontrolleri
    private final JButton btnDuraklat = miniKapsulButon("Duraklat");
    private final JButton btnTatbikatBitir = Tema.buton("Bitir", Tema.TURUNCU, Tema.LACIVERT_KOYU);
    private final JButton btnYollariAc = Tema.buton("Yol Aç", Tema.KIRMIZI, Color.WHITE);
    private final JButton btnOrtamNormal = miniKapsulButon("Normal");
    private final JButton btnOrtamTrafik = miniKapsulButon("Yoğun Trafik");
    private final JButton btnOrtamFirtina = miniKapsulButon("Fırtına & Poyraz");
    private final JButton btnToplanma = miniKapsulButon("Toplanma");
    private final JButton btnAltyapi = miniKapsulButon("Altyapı");
    private final JButton btnTakipBirak = miniKapsulButon("Takibi Bırak");

    // Sag ust kart: Aktif Olaylar & Hasarli Binalar sekme gecisi
    private final CardLayout listeKart = new CardLayout();
    private final JPanel listeIcerik = new JPanel(listeKart);
    private final JButton btnTabOlay = miniKapsulButon("Olaylar (0)");
    private final JButton btnTabBina = miniKapsulButon("Binalar (0)");
    private final JButton btnDetay = Tema.birincilButon("Detay & Ekip Ata");

    // Sag orta & alt kartlar
    private final JLabel lblGorevSayisi = new JLabel("0 görev");

    private RotaTestDialog rotaTestDialog;

    private final DefaultTableModel olayModel;
    private final JTable tblAktifOlay;
    private final DefaultTableModel binaModel;
    private final JTable tblBina;
    private final DefaultTableModel gorevModel;
    private final JTextPane txtGunluk = new JTextPane();
    private final Timer gorevTabloTimer;

    private List<Olay> aktifOlaylar = List.of();
    private List<HasarliBina> hasarliBinalar = List.of();

    public CanliOperasyonPaneli(Frame anaPencere, UygulamaBaglami baglam) {
        this(anaPencere, baglam, null, null, null, null, null);
    }

    public CanliOperasyonPaneli(Frame anaPencere, UygulamaBaglami baglam,
                                Consumer<Bolge> bolgeBinalariIstendiginde) {
        this(anaPencere, baglam, bolgeBinalariIstendiginde, null, null, null, null);
    }

    public CanliOperasyonPaneli(Frame anaPencere, UygulamaBaglami baglam,
                                Consumer<Bolge> bolgeBinalariIstendiginde,
                                Runnable yeniIhbarAksiyonu,
                                Runnable depremAksiyonu,
                                Runnable tsunamiAksiyonu,
                                Consumer<JButton> aracMenusuAksiyonu) {
        this.anaPencere = anaPencere;
        this.baglam = baglam;

        setLayout(new BorderLayout(10, 10));
        setBackground(Tema.ARKA_PLAN);
        setBorder(BorderFactory.createEmptyBorder(10, 12, 12, 12));

        // 1) Ust 5 Telemetri KPI Karti
        JPanel kpiSatiri = new JPanel(new GridLayout(1, 5, 10, 0));
        kpiSatiri.setOpaque(false);
        kpiSatiri.setPreferredSize(new Dimension(0, 84));
        kpiSatiri.add(Tema.kpiKarti("AKTİF OLAYLAR", lblAktifOlay,
                "Müdahale bekleyen", Ikonlar.Tur.OLAY, Tema.KIRMIZI));
        kpiSatiri.add(Tema.kpiKarti("KUYRUKTA BEKLEYEN", lblBekleyen,
                "Ekip bekleyen sıra", Ikonlar.Tur.KUYRUK, Tema.TURUNCU));
        kpiSatiri.add(Tema.kpiKarti("MÜSAİT EKİPLER", lblMusaitEkip,
                "Göreve hazır birim", Ikonlar.Tur.EKIP, Tema.YESIL));
        kpiSatiri.add(Tema.kpiKarti("GÖREVDEKİ EKİPLER", lblGorevdeEkip,
                "Yolda veya sahada", Ikonlar.Tur.TAKIP, Tema.CAMGOBEGI));
        kpiSatiri.add(Tema.kpiKarti("HASARLI / YIKIK BİNA", lblHasarliBina,
                "Enkaz ve tahliye takibi", Ikonlar.Tur.BINA, Tema.MOR));
        add(kpiSatiri, BorderLayout.NORTH);

        // 2) Interaktif Harita Bileseni
        haritaPaneli = new HaritaPaneli(
                baglam,
                this::olayDetayAc,
                this::bolgedenHizliIhbarAc,
                this::bolgeOzetiGoster,
                bolgeBinalariIstendiginde,
                this::binaSecimAksiyonu);
        haritaPaneli.setGuvenliKenarBosluklari(0, 0, 0);
        haritaPaneli.setLejantAcik(true);

        JPanel haritaKarti = haritaKartiOlustur();

        // 3) Tablolar ve Sag 3 Yiginli Kart
        olayModel = new DefaultTableModel(
                new String[]{"#", "Öncelik", "Tür", "İlçe", "Durum", "Süre"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        tblAktifOlay = Tema.bosMesajliTablo(olayModel,
                "Şu an aktif olay yok.\nSol menüden '+ Yeni İhbar' girin veya '+ Demo / Test' menüsünü kullanın.");
        tblAktifOlay.getColumnModel().getColumn(0).setPreferredWidth(44);
        tblAktifOlay.getColumnModel().getColumn(0).setMinWidth(42);
        tblAktifOlay.getColumnModel().getColumn(1).setPreferredWidth(58);
        tblAktifOlay.getColumnModel().getColumn(2).setPreferredWidth(62);
        tblAktifOlay.getColumnModel().getColumn(3).setPreferredWidth(72);
        tblAktifOlay.getColumnModel().getColumn(4).setPreferredWidth(124);
        tblAktifOlay.getColumnModel().getColumn(5).setPreferredWidth(66);
        tblAktifOlay.getColumnModel().getColumn(1).setCellRenderer(Tema.rozetRenderer());
        tblAktifOlay.getColumnModel().getColumn(4).setCellRenderer(Tema.rozetRenderer());
        tblAktifOlay.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                haritaPaneli.setVurgulananOlayId(seciliOlayId());
            }
        });
        tblAktifOlay.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { if (e.getClickCount() == 2) seciliOlayiAc(); }
            @Override public void mousePressed(MouseEvent e) { sagTikKontrol(e); }
            @Override public void mouseReleased(MouseEvent e) { sagTikKontrol(e); }
        });

        binaModel = new DefaultTableModel(
                new String[]{"Bina", "İlçe", "Durum", "Mahsur"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        tblBina = Tema.bosMesajliTablo(binaModel,
                "Aktif yıkık/hasarlı bina kaydı yok.\nDeprem tatbikatında binalar burada listelenir.");
        tblBina.getColumnModel().getColumn(0).setPreferredWidth(134);
        tblBina.getColumnModel().getColumn(1).setPreferredWidth(76);
        tblBina.getColumnModel().getColumn(2).setPreferredWidth(118);
        tblBina.getColumnModel().getColumn(3).setPreferredWidth(62);
        tblBina.getColumnModel().getColumn(2).setCellRenderer(Tema.rozetRenderer());
        tblBina.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                HasarliBina hb = seciliBina();
                if (hb != null) binayaOdaklan(hb);
            }
        });
        tblBina.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    HasarliBina hb = seciliBina();
                    if (hb != null) binaSecimAksiyonu(hb);
                }
            }
        });

        gorevModel = new DefaultTableModel(
                new String[]{"Ekip", "Hedef", "Faz", "İlerleme"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        JTable tblGorev = Tema.bosMesajliTablo(gorevModel,
                "Tüm ekipler merkezlerinde göreve hazır bekliyor.");
        tblGorev.setAutoCreateRowSorter(false);
        tblGorev.getColumnModel().getColumn(0).setPreferredWidth(68);
        tblGorev.getColumnModel().getColumn(1).setPreferredWidth(108);
        tblGorev.getColumnModel().getColumn(2).setPreferredWidth(124);
        tblGorev.getColumnModel().getColumn(3).setPreferredWidth(96);
        tblGorev.getColumnModel().getColumn(3).setCellRenderer(new IlerlemeRenderer());
        tblGorev.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int r = tblGorev.getSelectedRow();
                List<SimulasyonServisi.AktifGorev> gorevler = baglam.getSimulasyonServisi().getAktifGorevler();
                if (r >= 0 && r < gorevler.size()) {
                    haritaPaneli.setTakipEdilenEkipId(gorevler.get(r).getEkip().getId());
                    btnTakipBirak.setVisible(true);
                }
            }
        });
        tblGorev.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int r = tblGorev.getSelectedRow();
                    List<SimulasyonServisi.AktifGorev> gorevler = baglam.getSimulasyonServisi().getAktifGorevler();
                    if (r >= 0 && r < gorevler.size()) {
                        SimulasyonServisi.AktifGorev ag = gorevler.get(r);
                        haritaPaneli.setTakipEdilenEkipId(ag.getEkip().getId());
                        double[] k = ag.konum();
                        haritaPaneli.noktayaOdaklan(k[0], k[1], 2.2);
                        btnTakipBirak.setVisible(true);
                    }
                }
            }
        });

        JPanel olayBinaKarti = olayBinaKartiOlustur();
        JPanel ekipKarti = ekipKartiOlustur(tblGorev);
        JPanel telsizKarti = telsizKartiOlustur();

        JSplitPane altSagBol = new JSplitPane(JSplitPane.VERTICAL_SPLIT, ekipKarti, telsizKarti);
        altSagBol.setResizeWeight(0.53);
        Tema.splitDuzenle(altSagBol);

        JSplitPane sagSutunBol = new JSplitPane(JSplitPane.VERTICAL_SPLIT, olayBinaKarti, altSagBol);
        sagSutunBol.setResizeWeight(0.41);
        Tema.splitDuzenle(sagSutunBol);

        JSplitPane anaBol = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, haritaKarti, sagSutunBol);
        anaBol.setResizeWeight(0.56);
        Tema.splitDuzenle(anaBol);
        add(anaBol, BorderLayout.CENTER);

        for (String satir : baglam.getSimulasyonServisi().getGunlukGecmisi()) {
            gunlukSatiriEkle(satir);
        }

        gorevTabloTimer = new Timer(400, e -> canliGorevleriYenile());
        gorevTabloTimer.start();

        verileriYenile();
    }

    private static JButton miniKapsulButon(String metin) {
        JButton b = Tema.kapsulButon(metin, null);
        b.setBorder(BorderFactory.createEmptyBorder(4, 7, 4, 7));
        return b;
    }

    private JPanel haritaKartiOlustur() {
        JPanel kart = Tema.kartPanel(10);

        JPanel baslikSatir = new JPanel(new BorderLayout(6, 0));
        baslikSatir.setOpaque(false);

        JPanel sol = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        sol.setOpaque(false);
        JLabel lHarita = new JLabel("İstanbul Canlı Kriz Haritası");
        lHarita.setFont(new Font("Segoe UI", Font.BOLD, 13));
        lHarita.setForeground(Tema.METIN);

        btnTatbikatBitir.setFont(Tema.KUCUK_KALIN);
        btnTatbikatBitir.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        btnTatbikatBitir.setVisible(false);
        btnTatbikatBitir.setToolTipText("Tatbikatı erken bitir (hasarlı binalar korunur)");
        btnTatbikatBitir.addActionListener(e -> {
            boolean aktif = baglam.getDepremTatbikatiServisi().getAktifTatbikat() != null
                    || baglam.getDepremTatbikatiServisi().getAktifTsunami() != null
                    || baglam.getDepremTatbikatiServisi().aktifOrmanYanginiVarMi();
            if (aktif) {
                baglam.getDepremTatbikatiServisi().tatbikatiDurdur();
                haritaPaneli.gorunumuSifirla();
            } else {
                baglam.getDepremTatbikatiServisi().hasarliBinalariTemizle();
            }
            verileriYenile();
        });

        btnYollariAc.setFont(Tema.KUCUK_KALIN);
        btnYollariAc.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        btnYollariAc.setVisible(false);
        btnYollariAc.addActionListener(e -> {
            baglam.getYonlendirmeServisi().tumYollariAc();
            verileriYenile();
        });

        sol.add(lHarita);
        sol.add(btnTatbikatBitir);
        sol.add(btnYollariAc);

        JPanel sag = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        sag.setOpaque(false);

        JLabel lHiz = new JLabel("Hız:");
        lHiz.setFont(Tema.KUCUK_KALIN);
        lHiz.setForeground(Tema.METIN_IKINCIL);

        JComboBox<String> cmbHiz = new JComboBox<>(new String[]{"1x", "2x", "4x", "8x"});
        cmbHiz.setFont(Tema.KUCUK_KALIN);
        cmbHiz.setBackground(Tema.LACIVERT);
        cmbHiz.setForeground(Tema.METIN);
        cmbHiz.setPreferredSize(new Dimension(62, 24));
        cmbHiz.setToolTipText("Simülasyon hız çarpanı");
        cmbHiz.addActionListener(e -> {
            double[] hizlar = {1.0, 2.0, 4.0, 8.0};
            double h = hizlar[cmbHiz.getSelectedIndex()];
            baglam.getSimulasyonServisi().setHizCarpani(h);
            baglam.getSimulasyonServisi().gunluk("[SİSTEM] Simülasyon hızı " + h + "x olarak ayarlandı.");
        });

        btnDuraklat.setToolTipText("Simülasyonu duraklat / devam ettir");
        btnDuraklat.addActionListener(e -> {
            boolean yeni = !baglam.getSimulasyonServisi().isDuraklatildi();
            baglam.getSimulasyonServisi().setDuraklatildi(yeni);
            btnDuraklat.setText(yeni ? "Devam" : "Duraklat");
            Tema.segmentDurumAyarla(btnDuraklat, yeni);
        });

        JButton bUydu = miniKapsulButon("Uydu");
        JButton bKoyu = miniKapsulButon("Koyu");
        JButton bAydinlik = miniKapsulButon("Aydınlık");

        Runnable modYenile = () -> {
            HaritaPaneli.HaritaModu m = haritaPaneli.getHaritaModu();
            Tema.segmentDurumAyarla(bUydu, m == HaritaPaneli.HaritaModu.UYDU);
            Tema.segmentDurumAyarla(bKoyu, m == HaritaPaneli.HaritaModu.RADAR);
            Tema.segmentDurumAyarla(bAydinlik, m == HaritaPaneli.HaritaModu.AYDINLIK);
        };
        modYenile.run();

        bUydu.addActionListener(e -> { haritaPaneli.setHaritaModu(HaritaPaneli.HaritaModu.UYDU); modYenile.run(); });
        bKoyu.addActionListener(e -> { haritaPaneli.setHaritaModu(HaritaPaneli.HaritaModu.RADAR); modYenile.run(); });
        bAydinlik.addActionListener(e -> { haritaPaneli.setHaritaModu(HaritaPaneli.HaritaModu.AYDINLIK); modYenile.run(); });

        JButton bIsi = miniKapsulButon("Isı");
        bIsi.setToolTipText("Geçmiş olay yoğunluğu ısı haritasını aç/kapat");
        Tema.segmentDurumAyarla(bIsi, haritaPaneli.isIsiHaritasiAcik());
        bIsi.addActionListener(e -> {
            boolean acik = !haritaPaneli.isIsiHaritasiAcik();
            haritaPaneli.setIsiHaritasiAcik(acik);
            Tema.segmentDurumAyarla(bIsi, acik);
        });

        JButton bLejant = miniKapsulButon("Lejant");
        bLejant.setToolTipText("Harita lejantını göster/gizle");
        Tema.segmentDurumAyarla(bLejant, haritaPaneli.isLejantAcik());
        bLejant.addActionListener(e -> {
            boolean acik = !haritaPaneli.isLejantAcik();
            haritaPaneli.setLejantAcik(acik);
            Tema.segmentDurumAyarla(bLejant, acik);
        });

        sag.add(lHiz);
        sag.add(cmbHiz);
        sag.add(btnDuraklat);
        sag.add(bUydu);
        sag.add(bKoyu);
        sag.add(bAydinlik);
        sag.add(bIsi);
        sag.add(bLejant);

        baslikSatir.add(sol, BorderLayout.WEST);
        baslikSatir.add(sag, BorderLayout.EAST);

        // Ortam & Katman seridi (Yoğun Trafik / Fırtına & Poyraz / Toplanma Katmanı / Takip)
        JPanel ortamSerit = new JPanel(new BorderLayout(6, 0));
        ortamSerit.setOpaque(false);
        ortamSerit.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));

        JPanel ortamSol = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        ortamSol.setOpaque(false);
        JLabel lOrtam = new JLabel("Ortam:");
        lOrtam.setFont(Tema.KUCUK_KALIN);
        lOrtam.setForeground(Tema.METIN_IKINCIL);
        btnOrtamNormal.setToolTipText(OrtamKosulu.NORMAL.getAciklama());
        btnOrtamTrafik.setToolTipText(OrtamKosulu.YOGUN_TRAFIK.getAciklama());
        btnOrtamFirtina.setToolTipText(OrtamKosulu.FIRTINA_POYRAZ.getAciklama());
        btnOrtamNormal.addActionListener(e -> { baglam.getYonlendirmeServisi().ortamKosuluDegistir(OrtamKosulu.NORMAL); verileriYenile(); });
        btnOrtamTrafik.addActionListener(e -> { baglam.getYonlendirmeServisi().ortamKosuluDegistir(OrtamKosulu.YOGUN_TRAFIK); verileriYenile(); });
        btnOrtamFirtina.addActionListener(e -> { baglam.getYonlendirmeServisi().ortamKosuluDegistir(OrtamKosulu.FIRTINA_POYRAZ); verileriYenile(); });
        ortamSol.add(lOrtam);
        ortamSol.add(btnOrtamNormal);
        ortamSol.add(btnOrtamTrafik);
        ortamSol.add(btnOrtamFirtina);

        JPanel ortamSag = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        ortamSag.setOpaque(false);
        btnToplanma.setToolTipText("Haritada acil toplanma alanlarını göster/gizle");
        Tema.segmentDurumAyarla(btnToplanma, haritaPaneli.isToplanmaAlaniAcik());
        btnToplanma.addActionListener(e -> {
            boolean acik = !haritaPaneli.isToplanmaAlaniAcik();
            haritaPaneli.setToplanmaAlaniAcik(acik);
            Tema.segmentDurumAyarla(btnToplanma, acik);
        });
        btnAltyapi.setToolTipText("Haritada enerji, doğalgaz vanası ve GSM arıza katmanını göster/gizle");
        Tema.segmentDurumAyarla(btnAltyapi, haritaPaneli.isAltyapiKatmaniAcik());
        btnAltyapi.addActionListener(e -> {
            boolean acik = !haritaPaneli.isAltyapiKatmaniAcik();
            haritaPaneli.setAltyapiKatmaniAcik(acik);
            Tema.segmentDurumAyarla(btnAltyapi, acik);
        });
        btnTakipBirak.setVisible(false);
        btnTakipBirak.setToolTipText("Haritada ekip takibini kapat");
        btnTakipBirak.addActionListener(e -> {
            haritaPaneli.setTakipEdilenEkipId(null);
            btnTakipBirak.setVisible(false);
        });
        ortamSag.add(btnTakipBirak);
        ortamSag.add(btnAltyapi);
        ortamSag.add(btnToplanma);
        ortamSerit.add(ortamSol, BorderLayout.WEST);
        ortamSerit.add(ortamSag, BorderLayout.EAST);
        ortamButonlariniGuncelle();

        JPanel haritaUstKapsayici = new JPanel(new BorderLayout(0, 4));
        haritaUstKapsayici.setOpaque(false);
        haritaUstKapsayici.add(baslikSatir, BorderLayout.NORTH);
        haritaUstKapsayici.add(ortamSerit, BorderLayout.SOUTH);

        JPanel haritaCerceve = new JPanel(new BorderLayout());
        haritaCerceve.setBackground(Tema.KART_YUZEY);
        haritaCerceve.setBorder(BorderFactory.createLineBorder(Tema.KENARLIK, 1));
        haritaCerceve.add(haritaPaneli, BorderLayout.CENTER);

        kart.add(haritaUstKapsayici, BorderLayout.NORTH);
        kart.add(haritaCerceve, BorderLayout.CENTER);
        return kart;
    }

    private void ortamButonlariniGuncelle() {
        OrtamKosulu m = baglam.getRotaHesaplayici().getOrtamKosulu();
        Tema.segmentDurumAyarla(btnOrtamNormal, m == OrtamKosulu.NORMAL);
        Tema.segmentDurumAyarla(btnOrtamTrafik, m == OrtamKosulu.YOGUN_TRAFIK);
        Tema.segmentDurumAyarla(btnOrtamFirtina, m == OrtamKosulu.FIRTINA_POYRAZ);
    }

    private JPanel olayBinaKartiOlustur() {
        JPanel kart = Tema.kartPanel(10);

        JPanel ust = new JPanel(new BorderLayout(8, 0));
        ust.setOpaque(false);

        JPanel tabSatir = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        tabSatir.setOpaque(false);
        tabSatir.add(btnTabOlay);
        tabSatir.add(btnTabBina);

        btnDetay.setFont(Tema.KUCUK_KALIN);
        btnDetay.setBorder(BorderFactory.createEmptyBorder(5, 11, 5, 11));
        btnDetay.addActionListener(e -> seciliOlayiAc());

        ust.add(tabSatir, BorderLayout.WEST);
        ust.add(btnDetay, BorderLayout.EAST);

        listeIcerik.setOpaque(false);
        listeIcerik.add(Tema.kaydirma(tblAktifOlay), "OLAYLAR");
        listeIcerik.add(Tema.kaydirma(tblBina), "BINALAR");

        btnTabOlay.addActionListener(e -> listeSekmeSec("OLAYLAR"));
        btnTabBina.addActionListener(e -> listeSekmeSec("BINALAR"));
        listeSekmeSec("OLAYLAR");

        kart.add(ust, BorderLayout.NORTH);
        kart.add(listeIcerik, BorderLayout.CENTER);
        return kart;
    }

    private void listeSekmeSec(String anahtar) {
        listeKart.show(listeIcerik, anahtar);
        Tema.segmentDurumAyarla(btnTabOlay, "OLAYLAR".equals(anahtar));
        Tema.segmentDurumAyarla(btnTabBina, "BINALAR".equals(anahtar));
        btnDetay.setVisible("OLAYLAR".equals(anahtar));
    }

    private JPanel ekipKartiOlustur(JTable tblGorev) {
        JPanel kart = Tema.kartPanel(10);

        JPanel ust = new JPanel(new BorderLayout());
        ust.setOpaque(false);
        JLabel lBaslik = new JLabel("Sahadaki Ekipler (Canlı)");
        lBaslik.setFont(new Font("Segoe UI", Font.BOLD, 13));
        lBaslik.setForeground(Tema.METIN);

        lblGorevSayisi.setFont(Tema.KUCUK_KALIN);
        lblGorevSayisi.setForeground(Tema.CAMGOBEGI);

        ust.add(lBaslik, BorderLayout.WEST);
        ust.add(lblGorevSayisi, BorderLayout.EAST);

        kart.add(ust, BorderLayout.NORTH);
        kart.add(Tema.kaydirma(tblGorev), BorderLayout.CENTER);
        return kart;
    }

    private JPanel telsizKartiOlustur() {
        JPanel kart = Tema.kartPanel(10);

        JPanel ust = new JPanel(new BorderLayout());
        ust.setOpaque(false);
        JLabel lBaslik = new JLabel("Canlı Telsiz & Olay Akışı");
        lBaslik.setFont(new Font("Segoe UI", Font.BOLD, 13));
        lBaslik.setForeground(Tema.METIN);

        JButton btnTemizle = miniKapsulButon("Temizle");
        btnTemizle.addActionListener(e -> txtGunluk.setText(""));

        ust.add(lBaslik, BorderLayout.WEST);
        ust.add(btnTemizle, BorderLayout.EAST);

        txtGunluk.setEditable(false);
        txtGunluk.setFont(Tema.MONO);
        txtGunluk.setBackground(new Color(10, 16, 30));
        txtGunluk.setForeground(Tema.METIN);
        txtGunluk.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));

        kart.add(ust, BorderLayout.NORTH);
        kart.add(Tema.kaydirma(txtGunluk), BorderLayout.CENTER);
        return kart;
    }

    public void saatGuncelle(String metin) {
        // Saat artik AnaPencere ust barinda gosteriliyor; uyumluluk icin korunur.
    }

    public void binayaOdaklan(HasarliBina b) {
        if (b == null) return;
        haritaPaneli.noktayaOdaklan(b.getHaritaX(), b.getHaritaY(), 2.8);
    }

    public void alanaOdaklan(ToplanmaAlani a) {
        if (a == null) return;
        haritaPaneli.setToplanmaAlaniAcik(true);
        Tema.segmentDurumAyarla(btnToplanma, true);
        haritaPaneli.noktayaOdaklan(a.getHaritaX(), a.getHaritaY(), 2.5);
    }

    public HaritaPaneli getHaritaPaneli() {
        return haritaPaneli;
    }

    public void rotaTestiAc() {
        if (rotaTestDialog == null || !rotaTestDialog.isDisplayable()) {
            rotaTestDialog = new RotaTestDialog(anaPencere, baglam, haritaPaneli);
        }
        rotaTestDialog.setVisible(true);
        rotaTestDialog.toFront();
        rotaTestDialog.hesapla();
    }

    private void binaSecimAksiyonu(HasarliBina hb) {
        binayaOdaklan(hb);
        String ilce = hb.getBolge() != null ? hb.getBolge().getAd() : "-";
        String bilgi = String.format(
                "%s (%d Kat — %s)\nDurum: %s\nTahmini Mahsur: %d kişi",
                hb.getBinaAdi(), hb.getKatSayisi(), ilce, hb.getDurum().getEtiket(), hb.getMahsurKisi());

        boolean olayVar = hb.getOlayId() != null;
        boolean tahliyeAcik = hb.getDurum().aktifHasarMi();

        if (!olayVar && !tahliyeAcik) {
            Tema.bilgiGoster(this, bilgi);
            return;
        }
        String[] secenekler = olayVar && tahliyeAcik
                ? new String[]{"Bağlı Olayı Aç (#" + hb.getOlayId() + ")", "Tahliye Edildi İşaretle", "Kapat"}
                : (olayVar ? new String[]{"Bağlı Olayı Aç (#" + hb.getOlayId() + ")", "Kapat"}
                           : new String[]{"Tahliye Edildi İşaretle", "Kapat"});

        int secim = JOptionPane.showOptionDialog(this, bilgi, "Hasarlı Bina İşlemi",
                JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null, secenekler, secenekler[0]);
        if (secim < 0 || secim >= secenekler.length) return;
        String sec = secenekler[secim];
        if (sec.startsWith("Bağlı Olayı Aç") && hb.getOlayId() != null) {
            baglam.getOlayServisi().idIleGetir(hb.getOlayId()).ifPresent(this::olayDetayAc);
        } else if (sec.startsWith("Tahliye Edildi")) {
            baglam.getDepremTatbikatiServisi().binaTahliyeEt(hb.getId());
            verileriYenile();
        }
    }

    private void sagTikKontrol(MouseEvent e) {
        if (!e.isPopupTrigger()) return;
        int row = tblAktifOlay.rowAtPoint(e.getPoint());
        if (row >= 0) {
            tblAktifOlay.setRowSelectionInterval(row, row);
        }
        Integer id = seciliOlayId();
        if (id == null) return;

        JPopupMenu menu = new JPopupMenu();
        JMenuItem miDetay = new JMenuItem("Olay Detayı / Ekip Ata");
        miDetay.setFont(Tema.KALIN);
        miDetay.addActionListener(ev -> seciliOlayiAc());

        JMenuItem miOto = new JMenuItem("Eksik Ekipleri Otomatik Ata (Dijkstra)");
        miOto.addActionListener(ev -> baglam.getOlayServisi().idIleGetir(id).ifPresent(o -> {
            try {
                int sayi = baglam.getYonlendirmeServisi().yonlendir(o).atamalar().size();
                Tema.bilgiGoster(this, sayi > 0 ? sayi + " ekip yönlendirildi." : "Bu olayın tüm ekipleri zaten atanmış.");
            } catch (MusaitEkipYokException ex) {
                Tema.uyariGoster(this, ex.getMessage());
            }
            verileriYenile();
        }));

        JMenuItem miTamamla = new JMenuItem("Müdahaleyi Tamamlandı İşaretle");
        miTamamla.addActionListener(ev -> {
            try {
                baglam.getOlayServisi().olayTamamla(id);
                verileriYenile();
            } catch (GecersizVeriException ex) {
                Tema.uyariGoster(this, ex.getMessage());
            }
        });

        menu.add(miDetay);
        menu.add(miOto);
        menu.addSeparator();
        menu.add(miTamamla);
        menu.show(tblAktifOlay, e.getX(), e.getY());
    }

    public void verileriYenile() {
        Integer oncekiSecim = seciliOlayId();

        aktifOlaylar = baglam.getOlayServisi().aktifOlaylarSirali();
        List<Ekip> ekipler = baglam.getEkipServisi().tumEkipler();
        hasarliBinalar = baglam.getDepremTatbikatiServisi().tumHasarliBinalar();

        long bekleyen = aktifOlaylar.stream().filter(o -> o.getDurum() == OlayDurumu.BEKLEMEDE).count();
        long musait = ekipler.stream().filter(Ekip::musaitMi).count();
        long gorevde = ekipler.stream().filter(e -> e.getDurum().gorevdeMi()).count();
        long bakimda = ekipler.stream().filter(e -> e.getDurum() == EkipDurumu.BAKIMDA).count();
        long aktifHasarBina = hasarliBinalar.stream().filter(b -> b.getDurum().aktifHasarMi()).count();
        long yikikSay = hasarliBinalar.stream().filter(b -> b.getDurum() == afet112.model.BinaHasarDurumu.YIKIK).count();

        lblAktifOlay.setText(String.valueOf(aktifOlaylar.size()));
        lblBekleyen.setText(String.valueOf(bekleyen));
        lblMusaitEkip.setText(musait + " / " + (ekipler.size() - bakimda));
        lblGorevdeEkip.setText(String.valueOf(gorevde));
        if (aktifHasarBina > 0) {
            lblHasarliBina.setText(yikikSay > 0
                    ? aktifHasarBina + " (" + yikikSay + " yıkık)"
                    : String.valueOf(aktifHasarBina));
        } else if (!hasarliBinalar.isEmpty()) {
            lblHasarliBina.setText(hasarliBinalar.size() + " tahliye");
        } else {
            lblHasarliBina.setText("0");
        }

        boolean tatbikatAktif = baglam.getDepremTatbikatiServisi().getAktifTatbikat() != null
                || baglam.getDepremTatbikatiServisi().getAktifTsunami() != null
                || baglam.getDepremTatbikatiServisi().aktifOrmanYanginiVarMi();
        if (tatbikatAktif) {
            btnTatbikatBitir.setText("Bitir");
            btnTatbikatBitir.setBackground(Tema.TURUNCU);
            btnTatbikatBitir.setForeground(Tema.LACIVERT_KOYU);
            btnTatbikatBitir.setToolTipText("Tatbikatı erken bitir (hasarlı binalar korunur)");
            btnTatbikatBitir.setVisible(true);
        } else if (!hasarliBinalar.isEmpty()) {
            btnTatbikatBitir.setText("Enkazı Temizle");
            btnTatbikatBitir.setBackground(Tema.LACIVERT);
            btnTatbikatBitir.setForeground(Tema.METIN);
            btnTatbikatBitir.setToolTipText("Harita ve listedeki bina kayıtlarını temizle");
            btnTatbikatBitir.setVisible(true);
        } else {
            btnTatbikatBitir.setVisible(false);
        }

        int kapaliYol = baglam.getRotaHesaplayici().kapaliYolSayisi();
        btnYollariAc.setVisible(kapaliYol > 0);
        if (kapaliYol > 0) {
            btnYollariAc.setText("Yol Aç (" + kapaliYol + ")");
        }

        olayModel.setRowCount(0);
        int secilecekSatir = -1;
        for (int i = 0; i < aktifOlaylar.size(); i++) {
            Olay o = aktifOlaylar.get(i);
            olayModel.addRow(new Object[]{
                    o.getId(),
                    o.getOncelik(),
                    o.getTur(),
                    o.getBolge(),
                    o.getDurum(),
                    ZamanUtil.gecenSure(o.getOlusturmaZamani())
            });
            if (oncekiSecim != null && oncekiSecim == o.getId()) {
                secilecekSatir = i;
            }
        }
        if (secilecekSatir >= 0) {
            int viewRow = tblAktifOlay.convertRowIndexToView(secilecekSatir);
            if (viewRow >= 0) tblAktifOlay.setRowSelectionInterval(viewRow, viewRow);
        } else {
            haritaPaneli.setVurgulananOlayId(null);
        }

        binaModel.setRowCount(0);
        for (HasarliBina hb : hasarliBinalar) {
            binaModel.addRow(new Object[]{
                    hb.getBinaAdi(),
                    hb.getBolge() != null ? hb.getBolge().getAd() : "-",
                    hb.getDurum(),
                    hb.getMahsurKisi() > 0 ? hb.getMahsurKisi() + " kişi" : "-"
            });
        }
        btnTabOlay.setText("Olaylar (" + aktifOlaylar.size() + ")");
        btnTabBina.setText("Binalar (" + hasarliBinalar.size() + ")");

        haritaPaneli.verileriYenile(
                aktifOlaylar,
                ekipler,
                baglam.getHastaneServisi().tumHastaneler(),
                baglam.getIstatistikDao().bolgeOlaySayilariMap(),
                hasarliBinalar);
        if (baglam.getToplanmaAlaniServisi() != null) {
            haritaPaneli.setToplanmaAlanlari(baglam.getToplanmaAlaniServisi().tumAlanlar());
        }
        ortamButonlariniGuncelle();
        btnTakipBirak.setVisible(haritaPaneli.getTakipEdilenEkipId() != null);
        if (rotaTestDialog != null && rotaTestDialog.isVisible()) {
            rotaTestDialog.hesapla();
        }
        canliGorevleriYenile();
    }

    private void canliGorevleriYenile() {
        List<SimulasyonServisi.AktifGorev> gorevler = baglam.getSimulasyonServisi().getAktifGorevler();
        lblGorevSayisi.setText(gorevler.size() + " görev");
        gorevModel.setRowCount(0);
        for (SimulasyonServisi.AktifGorev g : gorevler) {
            int yuzde = (int) Math.round(g.ilerleme() * 100);
            String hedefMetin = g.yolAcmaGoreviMi()
                    ? "Yol: " + g.getHedefYol().gorunenAd()
                    : "#" + g.getOlay().getId() + " " + g.getOlay().getBolge();
            Object fazMetin = g.isYolBekliyor() ? "Yol bekliyor" : g.getFaz();
            gorevModel.addRow(new Object[]{
                    g.getEkip().getKod(),
                    hedefMetin,
                    fazMetin,
                    new IlerlemeVerisi(yuzde, g.kalanSn(), g.getFaz(), g.isYolBekliyor())
            });
        }
    }

    /** Etikete gore renklendirilmis canli telsiz akisi satiri ekler. */
    public void gunlukSatiriEkle(String satir) {
        Color renk = gunlukRengi(satir);
        StyledDocument doc = txtGunluk.getStyledDocument();
        Style stil = txtGunluk.addStyle("satir", null);
        StyleConstants.setForeground(stil, renk);
        StyleConstants.setFontFamily(stil, Tema.MONO.getFamily());
        StyleConstants.setFontSize(stil, Tema.MONO.getSize());
        if (satir.contains("[TATBİKAT]") || satir.contains("[YOL KAPANDI]")
                || satir.contains("[ARTÇI]") || satir.contains("[YOL AÇMA]")
                || satir.contains("[ROTA DEĞİŞTİ]") || satir.contains("[BEKLEME]")
                || satir.contains("[ENKAZ]") || satir.contains("[KURTARMA]")
                || satir.contains("[TSUNAMI]") || satir.contains("[ORMAN YANGINI]")
                || satir.contains("[HAVA SÖNDÜRME]") || satir.contains("[ORMAN ARAZÖZ]")
                || satir.contains("[ASAYİŞ]") || satir.contains("[SU İKMALİ]")
                || satir.contains("[BAKIM]") || satir.contains("[ORTAM]")
                || satir.contains("[TAHLİYE]") || satir.contains("[TOPLANMA ALANI]")
                || satir.contains("[RÜZGAR SIÇRAMASI]")) {
            StyleConstants.setBold(stil, true);
        }
        try {
            doc.insertString(doc.getLength(), satir + "\n", stil);
            txtGunluk.setCaretPosition(doc.getLength());
        } catch (BadLocationException ignored) {
        }
    }

    private Color gunlukRengi(String s) {
        if (s.contains("[TSUNAMI]") || s.contains("[ROTA DEĞİŞTİ]") || s.contains("[ATAMA]")
                || s.contains("[HAVA SÖNDÜRME]") || s.contains("[SU İKMALİ]")
                || s.contains("[VATANDAŞ 112]") || s.contains("[AĞ SUNUCUSU]")) {
            return Tema.CAMGOBEGI;
        }
        if (s.contains("[KEŞİF İHA]")) {
            return Tema.BUZ_SIYAN;
        }
        if (s.contains("[BOĞAZ KBRN]") || s.contains("[KBRN HAZMAT]")) {
            return Tema.ASIT_SARI;
        }
        if (s.contains("[ENKAZ]") || s.contains("[İHBAR") || s.contains("[HATA]")
                || s.contains("[ORMAN YANGINI]") || s.contains("[RÜZGAR SIÇRAMASI]")
                || s.contains("[ALTYAPI ALARM]")) {
            return new Color(251, 113, 133);
        }
        if (s.contains("[KURTARMA]") || s.contains("[HASTANE]") || s.contains("[KAPANDI]")
                || s.contains("[YOL AÇILDI]") || s.contains("[MÜSAİT]") || s.contains("[ORMAN ARAZÖZ]")
                || s.contains("[TAHLİYE]") || s.contains("[TOPLANMA ALANI]")
                || s.contains("[SCADA VANA]") || s.contains("[ALTYAPI ONARIM]") || s.contains("[KRİZ KARARI")) {
            return Tema.YESIL;
        }
        if (s.contains("[BEKLEME]") || s.contains("[ARTÇI]") || s.contains("[YOL KAPANDI]")
                || s.contains("[YOL AÇMA]") || s.contains("[UYARI]") || s.contains("[KUYRUK]")
                || s.contains("[ASAYİŞ]") || s.contains("[BAKIM]") || s.contains("[ORTAM]")
                || s.contains("[ALTYAPI")) {
            return new Color(251, 191, 36);
        }
        if (s.contains("[TATBİKAT]")) return new Color(192, 132, 252);
        if (s.contains("[NAKİL]") || s.contains("[DALGIÇ]") || s.contains("[SAHİL GÜVENLİK]")) {
            return Tema.TEAL;
        }
        return new Color(203, 213, 225);
    }

    private Integer seciliOlayId() {
        int row = tblAktifOlay.getSelectedRow();
        if (row < 0) return null;
        return (Integer) olayModel.getValueAt(tblAktifOlay.convertRowIndexToModel(row), 0);
    }

    private HasarliBina seciliBina() {
        int row = tblBina.getSelectedRow();
        if (row < 0) return null;
        int idx = tblBina.convertRowIndexToModel(row);
        return (idx >= 0 && idx < hasarliBinalar.size()) ? hasarliBinalar.get(idx) : null;
    }

    private void seciliOlayiAc() {
        Integer id = seciliOlayId();
        if (id == null) {
            Tema.uyariGoster(this, "Lütfen listeden bir aktif olay seçin.");
            return;
        }
        baglam.getOlayServisi().idIleGetir(id).ifPresent(this::olayDetayAc);
    }

    private void olayDetayAc(Olay olay) {
        new OlayDetayDialog(anaPencere, baglam, olay.getId()).setVisible(true);
        verileriYenile();
    }

    private void bolgedenHizliIhbarAc(Bolge bolge) {
        YeniIhbarDialog d = new YeniIhbarDialog(anaPencere, baglam, bolge);
        d.setVisible(true);
        if (d.isKaydedildi()) verileriYenile();
    }

    private void bolgeOzetiGoster(Bolge bolge) {
        try {
            IstatistikDao.BolgeOzeti o = baglam.getIstatistikDao().bolgeOzetiGetir(bolge.getId());
            String mesaj = String.format(
                    "Bölge               : %s (Nüfus: %,d)\n"
                  + "Merkez Ekip Sayısı  : %d ekip\n"
                  + "Toplam Olay         : %d\n"
                  + "Aktif Olay          : %d\n"
                  + "Tamamlanan Olay     : %d\n"
                  + "Toplam Etkilenen    : %d kişi\n"
                  + "Ort. Kapanış Süresi : %.1f dk\n\n"
                  + "(Bu özet MySQL Stored Procedure 'sp_bolge_ozet' üzerinden CallableStatement ile çekildi.)",
                    o.bolgeAdi(), o.nufus(), o.merkezEkipSayisi(), o.toplamOlay(),
                    o.aktifOlay(), o.tamamlananOlay(), o.toplamEtkilenen(), o.ortSureDk());
            Tema.bilgiGoster(this, mesaj);
        } catch (RuntimeException ex) {
            Tema.hataGoster(this, ex.getMessage());
        }
    }

    public void durdur() {
        gorevTabloTimer.stop();
        haritaPaneli.durdur();
        if (rotaTestDialog != null) rotaTestDialog.dispose();
    }

    /** Sahadaki ekipler tablosunda koyu zeminli ince parlak ilerleme cubugu. */
    private static class IlerlemeRenderer extends JPanel implements TableCellRenderer {
        private int yuzde;
        private String metin = "";
        private Color dolguRengi = Tema.CAMGOBEGI;

        IlerlemeRenderer() {
            setOpaque(true);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus, int row, int col) {
            setBackground(isSelected
                    ? table.getSelectionBackground()
                    : (row % 2 == 0 ? Tema.KART_YUZEY : Tema.TABLO_ZEBRA));
            if (value instanceof IlerlemeVerisi v) {
                if (v.yolBekliyor()) {
                    this.yuzde = 100;
                    this.metin = "Yol bekliyor";
                    this.dolguRengi = Tema.KIRMIZI;
                } else {
                    this.yuzde = Math.max(0, Math.min(100, v.yuzde()));
                    this.metin = "%" + this.yuzde + " • " + v.kalanSn() + " sn";
                    this.dolguRengi = switch (v.faz()) {
                        case GIDIS -> Tema.CAMGOBEGI;
                        case MUDAHALE -> Tema.TURUNCU;
                        case ALTYAPI_ONARIM -> Tema.KEHRIBAR;
                        case SU_IKMALI -> Tema.TEAL;
                        case YOL_ACMA -> Tema.SARI;
                        case HASTANE_NAKLI -> Tema.YESIL;
                        case DONUS -> Tema.INDIGO;
                    };
                }
            }
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int padX = 6;
            int w = Math.max(10, getWidth() - padX * 2);
            int barH = 5;
            int barY = getHeight() - barH - 4;

            g2.setFont(Tema.KUCUK_KALIN);
            g2.setColor(Tema.METIN);
            g2.drawString(metin, padX, barY - 3);

            g2.setColor(new Color(30, 41, 59));
            g2.fillRoundRect(padX, barY, w, barH, barH, barH);

            int dolguW = (int) Math.round(w * (yuzde / 100.0));
            if (dolguW > 0) {
                g2.setColor(dolguRengi);
                g2.fillRoundRect(padX, barY, Math.max(6, dolguW), barH, barH, barH);
            }
            g2.dispose();
        }
    }
}
