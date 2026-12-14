package afet112.gui;

import afet112.model.BinaHasarDurumu;
import afet112.model.EkipDurumu;
import afet112.model.EkipTuru;
import afet112.model.OlayDurumu;
import afet112.model.OncelikSeviyesi;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.BasicSplitPaneDivider;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;

/**
 * Midnight Obsidian & Electric Sky-Cyan Dark Glass tasarim sistemi.
 * Zengin koyu obsidian yuzeyler, yari-saydam buzlu cam yuzen kartlar ve dengeli neon-pastel vurgular.
 */
public final class Tema {

    // Midnight Command Navy & Dark Glass paleti
    public static final Color SIDEBAR = new Color(11, 17, 30);
    public static final Color LACIVERT_KOYU = new Color(11, 17, 30);
    public static final Color LACIVERT = new Color(22, 33, 54);
    public static final Color ARKA_PLAN = new Color(9, 14, 26);
    public static final Color KART = new Color(16, 25, 42);
    public static final Color KART_YUZEY = new Color(12, 20, 34);
    public static final Color KART_HOVER = new Color(30, 44, 70);
    public static final Color KENARLIK = new Color(31, 46, 72);
    public static final Color TABLO_BASLIK = new Color(16, 26, 44);
    public static final Color TABLO_ZEBRA = new Color(15, 24, 40);
    public static final Color TABLO_SECIM = new Color(22, 65, 108);

    // Metin renkleri (Buz-beyazi ve sakin slate)
    public static final Color METIN = new Color(241, 245, 249);
    public static final Color METIN_IKINCIL = new Color(148, 163, 184);

    // Elektrik gok mavisi, mercan kirmizisi, zumrut ve kehribar vurgular (10 ekip turu benzersiz!)
    public static final Color TEAL = new Color(45, 212, 191);
    public static final Color TEAL_BUTON = new Color(2, 132, 199);
    public static final Color KIRMIZI = new Color(244, 63, 94);
    public static final Color KIRMIZI_ACIK = new Color(68, 20, 34);
    public static final Color TURUNCU = new Color(251, 146, 60);
    public static final Color TURUNCU_ACIK = new Color(66, 35, 16);
    public static final Color SARI = new Color(250, 204, 21);
    public static final Color SARI_ACIK = new Color(62, 50, 16);
    public static final Color MAVI = new Color(96, 165, 250);
    public static final Color MAVI_ACIK = new Color(22, 46, 82);
    public static final Color CAMGOBEGI = new Color(56, 189, 248);
    public static final Color YESIL = new Color(52, 211, 153);
    public static final Color YESIL_ACIK = new Color(14, 54, 42);
    public static final Color MOR = new Color(167, 139, 250);
    public static final Color MOR_ACIK = new Color(46, 30, 78);
    public static final Color TURKUAZ = new Color(34, 211, 238);
    public static final Color TURKUAZ_ACIK = new Color(14, 52, 64);
    public static final Color PEMBE = new Color(244, 114, 182);
    public static final Color LIME = new Color(163, 230, 53);
    public static final Color INDIGO = new Color(129, 140, 248);
    public static final Color ORMAN_YESIL = new Color(34, 197, 94);
    public static final Color FUCSIA = new Color(232, 121, 249);
    public static final Color BUZ_SIYAN = new Color(103, 232, 249);
    public static final Color ASIT_SARI = new Color(217, 249, 157);
    public static final Color KEHRIBAR = new Color(245, 158, 11);
    public static final Color GRI = new Color(148, 163, 184);
    public static final Color GRI_ACIK = new Color(30, 41, 59);

    // Yazi tipleri
    private static final String AILE = "Segoe UI";
    public static final Font BASLIK_BUYUK = new Font(AILE, Font.BOLD, 20);
    public static final Font BASLIK = new Font(AILE, Font.BOLD, 15);
    public static final Font ALT_BASLIK = new Font(AILE, Font.BOLD, 13);
    public static final Font NORMAL = new Font(AILE, Font.PLAIN, 13);
    public static final Font KALIN = new Font(AILE, Font.BOLD, 13);
    public static final Font KUCUK = new Font(AILE, Font.PLAIN, 11);
    public static final Font KUCUK_KALIN = new Font(AILE, Font.BOLD, 11);
    public static final Font MONO = new Font("Consolas", Font.PLAIN, 12);

    private Tema() {
    }

    /** Uygulama baslarken tum Swing varsayilanlarini koyu buzlu cam temasina ceker. */
    public static void uygula() {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {
        }

        // Metal OceanTheme beyaz-mavi gradyanlarini koyu obsidian gradyanla ez
        java.util.List<Object> koyuGradyan = java.util.Arrays.asList(
                0.3f, 0.0f,
                new ColorUIResource(LACIVERT),
                new ColorUIResource(LACIVERT),
                new ColorUIResource(new Color(17, 24, 38)));
        UIManager.put("Button.gradient", koyuGradyan);
        UIManager.put("CheckBox.gradient", koyuGradyan);
        UIManager.put("RadioButton.gradient", koyuGradyan);
        UIManager.put("Slider.gradient", koyuGradyan);
        UIManager.put("ScrollBar.gradient", koyuGradyan);
        UIManager.put("ToggleButton.gradient", koyuGradyan);

        ColorUIResource bg = new ColorUIResource(ARKA_PLAN);
        ColorUIResource kart = new ColorUIResource(KART);
        ColorUIResource girdi = new ColorUIResource(KART_YUZEY);
        ColorUIResource fg = new ColorUIResource(METIN);
        ColorUIResource fgIkincil = new ColorUIResource(METIN_IKINCIL);
        ColorUIResource secim = new ColorUIResource(TABLO_SECIM);
        ColorUIResource kenar = new ColorUIResource(KENARLIK);
        ColorUIResource vurgu = new ColorUIResource(CAMGOBEGI);

        Border girdiKenar = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(kenar, 1),
                BorderFactory.createEmptyBorder(5, 8, 5, 8));

        UIManager.put("control", bg);
        UIManager.put("Panel.background", bg);
        UIManager.put("Panel.foreground", fg);
        UIManager.put("Label.foreground", fg);
        UIManager.put("Label.font", NORMAL);

        UIManager.put("OptionPane.background", kart);
        UIManager.put("OptionPane.messageForeground", fg);
        UIManager.put("OptionPane.messageFont", NORMAL);
        UIManager.put("OptionPane.buttonFont", KALIN);

        UIManager.put("Button.background", new ColorUIResource(LACIVERT));
        UIManager.put("Button.foreground", fg);
        UIManager.put("Button.select", new ColorUIResource(KART_HOVER));
        UIManager.put("Button.focus", new ColorUIResource(new Color(0, 0, 0, 0)));
        UIManager.put("Button.border", BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(kenar, 1),
                BorderFactory.createEmptyBorder(6, 14, 6, 14)));
        UIManager.put("Button.font", KALIN);

        UIManager.put("TextField.background", girdi);
        UIManager.put("TextField.foreground", fg);
        UIManager.put("TextField.caretForeground", vurgu);
        UIManager.put("TextField.selectionBackground", secim);
        UIManager.put("TextField.selectionForeground", Color.WHITE);
        UIManager.put("TextField.border", girdiKenar);
        UIManager.put("TextField.font", NORMAL);

        UIManager.put("PasswordField.background", girdi);
        UIManager.put("PasswordField.foreground", fg);
        UIManager.put("PasswordField.caretForeground", vurgu);
        UIManager.put("PasswordField.selectionBackground", secim);
        UIManager.put("PasswordField.selectionForeground", Color.WHITE);
        UIManager.put("PasswordField.border", girdiKenar);

        UIManager.put("TextArea.background", girdi);
        UIManager.put("TextArea.foreground", fg);
        UIManager.put("TextArea.caretForeground", vurgu);
        UIManager.put("TextArea.selectionBackground", secim);
        UIManager.put("TextArea.selectionForeground", Color.WHITE);

        UIManager.put("FormattedTextField.background", girdi);
        UIManager.put("FormattedTextField.foreground", fg);
        UIManager.put("FormattedTextField.border", girdiKenar);

        UIManager.put("Spinner.background", girdi);
        UIManager.put("Spinner.foreground", fg);
        UIManager.put("Spinner.border", BorderFactory.createLineBorder(kenar, 1));

        UIManager.put("ComboBox.background", girdi);
        UIManager.put("ComboBox.foreground", fg);
        UIManager.put("ComboBox.selectionBackground", secim);
        UIManager.put("ComboBox.selectionForeground", Color.WHITE);
        UIManager.put("ComboBox.buttonBackground", new ColorUIResource(LACIVERT));
        UIManager.put("ComboBox.buttonDarkShadow", kenar);
        UIManager.put("ComboBox.buttonHighlight", new ColorUIResource(KART_HOVER));
        UIManager.put("ComboBox.border", BorderFactory.createLineBorder(kenar, 1));
        UIManager.put("ComboBox.font", NORMAL);

        UIManager.put("List.background", kart);
        UIManager.put("List.foreground", fg);
        UIManager.put("List.selectionBackground", secim);
        UIManager.put("List.selectionForeground", Color.WHITE);

        UIManager.put("PopupMenu.background", kart);
        UIManager.put("PopupMenu.foreground", fg);
        UIManager.put("PopupMenu.border", BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(kenar, 1),
                BorderFactory.createEmptyBorder(4, 0, 4, 0)));
        UIManager.put("MenuItem.background", kart);
        UIManager.put("MenuItem.foreground", fg);
        UIManager.put("MenuItem.selectionBackground", secim);
        UIManager.put("MenuItem.selectionForeground", Color.WHITE);
        UIManager.put("MenuItem.border", BorderFactory.createEmptyBorder(6, 12, 6, 16));
        UIManager.put("Separator.foreground", kenar);
        UIManager.put("Separator.background", kart);

        UIManager.put("CheckBox.background", bg);
        UIManager.put("CheckBox.foreground", fg);
        UIManager.put("CheckBox.focus", new ColorUIResource(new Color(0, 0, 0, 0)));

        UIManager.put("Slider.background", kart);
        UIManager.put("Slider.foreground", vurgu);
        UIManager.put("Slider.tickColor", fgIkincil);

        UIManager.put("TabbedPane.background", bg);
        UIManager.put("TabbedPane.foreground", fgIkincil);
        UIManager.put("TabbedPane.selected", kart);
        UIManager.put("TabbedPane.selectedForeground", fg);
        UIManager.put("TabbedPane.contentAreaColor", kart);
        UIManager.put("TabbedPane.borderHightlightColor", kenar);
        UIManager.put("TabbedPane.darkShadow", bg);
        UIManager.put("TabbedPane.light", kenar);
        UIManager.put("TabbedPane.focus", new ColorUIResource(new Color(0, 0, 0, 0)));
        UIManager.put("TabbedPane.tabInsets", new Insets(7, 16, 7, 16));

        UIManager.put("ScrollPane.background", kart);
        UIManager.put("ScrollPane.border", BorderFactory.createLineBorder(kenar, 1));
        UIManager.put("Viewport.background", KART_YUZEY);

        UIManager.put("Table.background", KART_YUZEY);
        UIManager.put("Table.foreground", fg);
        UIManager.put("Table.gridColor", new ColorUIResource(new Color(26, 36, 54)));
        UIManager.put("Table.selectionBackground", secim);
        UIManager.put("Table.selectionForeground", Color.WHITE);
        UIManager.put("TableHeader.background", new ColorUIResource(TABLO_BASLIK));
        UIManager.put("TableHeader.foreground", fgIkincil);

        UIManager.put("ToolTip.background", new ColorUIResource(SIDEBAR));
        UIManager.put("ToolTip.foreground", fg);
        UIManager.put("ToolTip.border", BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(vurgu, 1),
                BorderFactory.createEmptyBorder(5, 8, 5, 8)));
        UIManager.put("ToolTip.font", KUCUK);
    }

    // ------------------------------------------------------------------
    //  Durum & tur renk eslestirmeleri
    // ------------------------------------------------------------------

    public static Color oncelikRengi(OncelikSeviyesi o) {
        return switch (o) {
            case KRITIK -> KIRMIZI;
            case YUKSEK -> TURUNCU;
            case ORTA -> SARI;
            case DUSUK -> CAMGOBEGI;
        };
    }

    public static Color oncelikArkaPlani(OncelikSeviyesi o) {
        return switch (o) {
            case KRITIK -> KIRMIZI_ACIK;
            case YUKSEK -> TURUNCU_ACIK;
            case ORTA -> SARI_ACIK;
            case DUSUK -> MAVI_ACIK;
        };
    }

    public static Color ekipTuruRengi(EkipTuru t) {
        return switch (t) {
            case AMBULANS -> KIRMIZI;
            case ITFAIYE -> TURUNCU;
            case ARAMA_KURTARMA -> MOR;
            case POLIS -> MAVI;
            case LOJISTIK_TIR -> LIME;
            case UMKE -> PEMBE;
            case HELIKOPTER -> CAMGOBEGI;
            case IS_MAKINESI -> SARI;
            case SAHIL_GUVENLIK -> INDIGO;
            case SU_ALTI_KURTARMA -> TEAL;
            case YANGIN_UCAGI -> FUCSIA;
            case ORMAN_ARAZOZU -> ORMAN_YESIL;
            case KESIF_IHA -> BUZ_SIYAN;
            case KBRN -> ASIT_SARI;
            case ENERJI_ALTYAPI -> KEHRIBAR;
        };
    }

    public static Color ekipDurumuRengi(EkipDurumu d) {
        return switch (d) {
            case MUSAIT -> YESIL;
            case GOREVE_GIDIYOR -> CAMGOBEGI;
            case OLAY_YERINDE -> KIRMIZI;
            case HASTANEYE_NAKL -> TURKUAZ;
            case DONUYOR -> MOR;
            case BAKIMDA -> GRI;
        };
    }

    public static Color ekipDurumuArkaPlani(EkipDurumu d) {
        return switch (d) {
            case MUSAIT -> YESIL_ACIK;
            case GOREVE_GIDIYOR -> MAVI_ACIK;
            case OLAY_YERINDE -> KIRMIZI_ACIK;
            case HASTANEYE_NAKL -> TURKUAZ_ACIK;
            case DONUYOR -> MOR_ACIK;
            case BAKIMDA -> GRI_ACIK;
        };
    }

    public static Color olayDurumuRengi(OlayDurumu d) {
        return switch (d) {
            case BEKLEMEDE -> KIRMIZI;
            case YONLENDIRILDI -> CAMGOBEGI;
            case MUDAHALE_EDILIYOR -> TURUNCU;
            case TAMAMLANDI -> YESIL;
            case IPTAL -> GRI;
        };
    }

    public static Color olayDurumuArkaPlani(OlayDurumu d) {
        return switch (d) {
            case BEKLEMEDE -> KIRMIZI_ACIK;
            case YONLENDIRILDI -> MAVI_ACIK;
            case MUDAHALE_EDILIYOR -> TURUNCU_ACIK;
            case TAMAMLANDI -> YESIL_ACIK;
            case IPTAL -> GRI_ACIK;
        };
    }

    public static Color binaHasarRengi(BinaHasarDurumu d) {
        return switch (d) {
            case YIKIK -> KIRMIZI;
            case AGIR_HASARLI -> TURUNCU;
            case ORTA_HASARLI -> SARI;
            case TAHLIYE_EDILDI -> YESIL;
        };
    }

    public static Color binaHasarArkaPlani(BinaHasarDurumu d) {
        return switch (d) {
            case YIKIK -> KIRMIZI_ACIK;
            case AGIR_HASARLI -> TURUNCU_ACIK;
            case ORTA_HASARLI -> SARI_ACIK;
            case TAHLIYE_EDILDI -> YESIL_ACIK;
        };
    }

    // ------------------------------------------------------------------
    //  Modern bilesen fabrikalari
    // ------------------------------------------------------------------

    public static JButton buton(String metin, Color arkaPlan, Color yaziRengi) {
        return buton(metin, null, arkaPlan, yaziRengi);
    }

    public static JButton buton(String metin, Icon ikon, Color arkaPlan, Color yaziRengi) {
        JButton b = new JButton(metin, ikon) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color bg = getBackground() != null ? getBackground() : arkaPlan;
                boolean ikincilKoyu = bg.equals(KART) || bg.equals(LACIVERT);
                Color kenar = ikincilKoyu
                        ? KENARLIK
                        : new Color(Math.min(255, bg.getRed() + 34),
                                    Math.min(255, bg.getGreen() + 34),
                                    Math.min(255, bg.getBlue() + 34), 165);
                Color dolgu;
                if (!isEnabled()) {
                    dolgu = GRI_ACIK;
                } else if (getModel().isPressed()) {
                    dolgu = bg.darker();
                } else if (getModel().isRollover()) {
                    dolgu = ikincilKoyu ? KART_HOVER : bg.brighter();
                } else {
                    dolgu = bg;
                }
                g2.setColor(dolgu);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 9, 9);
                if (isEnabled()) {
                    g2.setColor(new Color(255, 255, 255, 22));
                    g2.drawLine(7, 1, Math.max(7, getWidth() - 8), 1);
                }
                g2.setColor(isEnabled() ? kenar : KENARLIK);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 9, 9);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        b.setBackground(arkaPlan);
        b.setFont(KALIN);
        b.setForeground(yaziRengi);
        b.setIconTextGap(7);
        b.setFocusPainted(false);
        b.setOpaque(false);
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setRolloverEnabled(true);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        return b;
    }

    /** Koyu ust/ray cubuklari icin sakin obsidian-slate buton. */
    public static JButton ustBarButon(String metin, Icon ikon) {
        JButton b = buton(metin, ikon, LACIVERT, METIN);
        b.setFont(KUCUK_KALIN);
        return b;
    }

    /** Sekme / mod butonunun aktif/pasif renk ve yazi kontrastini birlikte ayarlar. */
    public static void segmentDurumAyarla(JButton b, boolean aktif) {
        b.setBackground(aktif ? TEAL_BUTON : LACIVERT);
        b.setForeground(aktif ? Color.WHITE : new Color(203, 213, 225));
        b.repaint();
    }

    /** Yuzen kapsul barlar icin ince kompakt koyu cam hap buton. */
    public static JButton kapsulButon(String metin, Icon ikon) {
        JButton b = buton(metin, ikon, LACIVERT, METIN);
        b.setFont(KUCUK_KALIN);
        b.setBorder(BorderFactory.createEmptyBorder(4, 9, 4, 9));
        return b;
    }

    /** Harita uzerinde yuzen buzlu koyu cam kart/kapsul paneli (Midnight Obsidian Dark Glass). */
    public static JPanel yuzenKartPanel(int icBosluk, int yaricap) {
        int golge = 4;
        JPanel p = new JPanel(new BorderLayout(8, 8)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth() - golge * 2;
                int h = getHeight() - golge * 2;
                if (w > 4 && h > 4) {
                    // 3 katmanli koyu ambient golge
                    g2.setColor(new Color(0, 0, 0, 40));
                    g2.fillRoundRect(golge - 2, golge, w + 4, h + 4, yaricap + 3, yaricap + 3);
                    g2.setColor(new Color(0, 0, 0, 65));
                    g2.fillRoundRect(golge - 1, golge + 1, w + 2, h + 2, yaricap + 2, yaricap + 2);
                    g2.setColor(new Color(0, 0, 0, 90));
                    g2.fillRoundRect(golge, golge + 2, w, h, yaricap, yaricap);

                    // Buzlu koyu cam yuzey + ince cam yansimasi
                    g2.setColor(new Color(14, 20, 32, 240));
                    g2.fillRoundRect(golge, golge, w - 1, h - 1, yaricap, yaricap);
                    g2.setColor(new Color(255, 255, 255, 20));
                    g2.drawLine(golge + yaricap / 2, golge + 1, Math.max(golge + yaricap / 2, golge + w - yaricap / 2), golge + 1);
                    g2.setColor(new Color(71, 85, 105, 150));
                    g2.drawRoundRect(golge, golge, w - 1, h - 1, yaricap, yaricap);
                }
                g2.dispose();
            }
        };
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(
                icBosluk + golge, icBosluk + golge, icBosluk + golge, icBosluk + golge));
        // Tiklama/surukleme olaylarinin alttaki haritaya sizmasini engelle
        MouseAdapter yutucu = new MouseAdapter() { };
        p.addMouseListener(yutucu);
        p.addMouseMotionListener(yutucu);
        return p;
    }

    public static JButton acilButon(String metin) {
        return buton(metin, new Color(225, 29, 72), Color.WHITE);
    }

    public static JButton birincilButon(String metin) {
        return buton(metin, TEAL_BUTON, Color.WHITE);
    }

    public static JButton basariButon(String metin) {
        return buton(metin, new Color(16, 185, 129), Color.WHITE);
    }

    public static JButton ikincilButon(String metin) {
        return buton(metin, LACIVERT, METIN);
    }

    public static Border kartKenarlik(int icBosluk) {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(KENARLIK, 1),
                BorderFactory.createEmptyBorder(icBosluk, icBosluk, icBosluk, icBosluk));
    }

    /** Yuvarlak koseli koyu lacivert cam kart paneli. */
    public static JPanel kartPanel(int icBosluk) {
        JPanel p = new JPanel(new BorderLayout(8, 8)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, new Color(18, 29, 49), 0, getHeight(), new Color(12, 20, 35)));
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.setColor(new Color(255, 255, 255, 16));
                g2.drawLine(8, 1, Math.max(8, getWidth() - 9), 1);
                g2.setColor(KENARLIK);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.dispose();
            }
        };
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(icBosluk, icBosluk, icBosluk, icBosluk));
        return p;
    }

    public static JPanel kpiKarti(String baslik, JLabel degerEtiketi, Color vurgu) {
        return kpiKarti(baslik, degerEtiketi, null, null, vurgu);
    }

    public static JPanel kpiKarti(String baslik, JLabel degerEtiketi, String altAciklama, Color vurgu) {
        return kpiKarti(baslik, degerEtiketi, altAciklama, null, vurgu);
    }

    /** Ustten ince renkli vurgulu, koyu lacivert gradyanli telemetri KPI karti. */
    public static JPanel kpiKarti(String baslik, JLabel degerEtiketi, String altAciklama, Ikonlar.Tur ikonTuru, Color vurgu) {
        JPanel kart = new JPanel(new BorderLayout(10, 2)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth() - 1;
                int h = getHeight() - 1;
                g2.setPaint(new GradientPaint(0, 0, new Color(19, 31, 52), 0, h, new Color(13, 21, 37)));
                g2.fillRoundRect(0, 0, w, h, 10, 10);
                g2.setPaint(new GradientPaint(0, 0,
                        new Color(vurgu.getRed(), vurgu.getGreen(), vurgu.getBlue(), 24),
                        0, 16,
                        new Color(vurgu.getRed(), vurgu.getGreen(), vurgu.getBlue(), 0)));
                g2.fillRoundRect(1, 1, w - 2, 16, 8, 8);
                g2.setColor(new Color(vurgu.getRed(), vurgu.getGreen(), vurgu.getBlue(), 220));
                g2.fillRoundRect(8, 1, Math.max(20, w - 16), 2, 2, 2);
                g2.setColor(KENARLIK);
                g2.drawRoundRect(0, 0, w, h, 10, 10);
                g2.dispose();
            }
        };
        kart.setOpaque(false);
        kart.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 12));

        JPanel metinler = new JPanel(new BorderLayout(0, 2));
        metinler.setOpaque(false);

        JLabel lblBaslik = new JLabel(baslik);
        lblBaslik.setFont(new Font(AILE, Font.BOLD, 10));
        lblBaslik.setForeground(METIN_IKINCIL);

        degerEtiketi.setFont(new Font(AILE, Font.BOLD, 22));
        degerEtiketi.setForeground(METIN);

        metinler.add(lblBaslik, BorderLayout.NORTH);
        metinler.add(degerEtiketi, BorderLayout.CENTER);

        if (altAciklama != null && !altAciklama.isBlank()) {
            JLabel lblAlt = new JLabel(altAciklama);
            lblAlt.setFont(KUCUK);
            lblAlt.setForeground(METIN_IKINCIL);
            metinler.add(lblAlt, BorderLayout.SOUTH);
        }

        kart.add(metinler, BorderLayout.CENTER);

        if (ikonTuru != null) {
            JPanel ikonKutusu = new JPanel(new BorderLayout()) {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(new Color(vurgu.getRed(), vurgu.getGreen(), vurgu.getBlue(), 32));
                    g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 9, 9);
                    g2.setColor(new Color(vurgu.getRed(), vurgu.getGreen(), vurgu.getBlue(), 85));
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 9, 9);
                    g2.dispose();
                }
            };
            ikonKutusu.setOpaque(false);
            ikonKutusu.setPreferredSize(new Dimension(36, 36));
            JLabel lIkon = new JLabel(Ikonlar.olustur(ikonTuru, 18, vurgu), SwingConstants.CENTER);
            ikonKutusu.add(lIkon, BorderLayout.CENTER);

            JPanel sarici = new JPanel(new BorderLayout());
            sarici.setOpaque(false);
            sarici.add(ikonKutusu, BorderLayout.NORTH);
            kart.add(sarici, BorderLayout.EAST);
        }
        return kart;
    }

    /** Ince modern koyu kaydirma cubuklu JScrollPane. */
    public static JScrollPane kaydirma(Component bilesen) {
        JScrollPane sp = new JScrollPane(bilesen);
        sp.setBorder(BorderFactory.createLineBorder(KENARLIK, 1));
        sp.setBackground(KART_YUZEY);
        sp.getViewport().setBackground(KART_YUZEY);
        sp.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        sp.getHorizontalScrollBar().setUI(new ModernScrollBarUI());
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(9, 0));
        sp.getHorizontalScrollBar().setPreferredSize(new Dimension(0, 9));
        sp.getVerticalScrollBar().setUnitIncrement(16);
        return sp;
    }

    /** Klasik gri cizgisiz, modern ince bosluklu JSplitPane duzenlemesi. */
    public static void splitDuzenle(JSplitPane sp) {
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.setDividerSize(8);
        sp.setContinuousLayout(true);
        sp.setUI(new BasicSplitPaneUI() {
            @Override
            public BasicSplitPaneDivider createDefaultDivider() {
                return new BasicSplitPaneDivider(this) {
                    @Override
                    public void paint(Graphics g) {
                        g.setColor(ARKA_PLAN);
                        g.fillRect(0, 0, getWidth(), getHeight());
                        g.setColor(KENARLIK);
                        if (orientation == JSplitPane.HORIZONTAL_SPLIT) {
                            int x = getWidth() / 2;
                            g.fillRoundRect(x - 1, getHeight() / 2 - 18, 2, 36, 2, 2);
                        } else {
                            int y = getHeight() / 2;
                            g.fillRoundRect(getWidth() / 2 - 18, y - 1, 36, 2, 2, 2);
                        }
                    }
                };
            }
        });
    }

    public static void tabloBicimlendir(JTable tablo) {
        tablo.setFont(NORMAL);
        tablo.setRowHeight(30);
        tablo.setShowVerticalLines(false);
        tablo.setShowHorizontalLines(true);
        tablo.setGridColor(new Color(26, 36, 54));
        tablo.setBackground(KART_YUZEY);
        tablo.setForeground(METIN);
        tablo.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tablo.setSelectionBackground(TABLO_SECIM);
        tablo.setSelectionForeground(Color.WHITE);
        tablo.setIntercellSpacing(new Dimension(4, 1));
        tablo.setAutoCreateRowSorter(true);
        tablo.setFillsViewportHeight(true);

        // Zebra satir ve ic bosluklu varsayilan hucre cizicisi
        tablo.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(
                        table, value, isSelected, false, row, col);
                lbl.setBorder(BorderFactory.createEmptyBorder(0, 5, 0, 5));
                if (!isSelected) {
                    lbl.setBackground(row % 2 == 0 ? KART_YUZEY : TABLO_ZEBRA);
                    lbl.setForeground(METIN);
                }
                return lbl;
            }
        });

        JTableHeader header = tablo.getTableHeader();
        header.setFont(KUCUK_KALIN);
        header.setBackground(TABLO_BASLIK);
        header.setForeground(METIN_IKINCIL);
        header.setReorderingAllowed(false);
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 32));
        header.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus, int row, int col) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(table, value, false, false, row, col);
                l.setBackground(TABLO_BASLIK);
                l.setForeground(METIN_IKINCIL);
                l.setFont(KUCUK_KALIN);
                l.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, KENARLIK),
                        BorderFactory.createEmptyBorder(0, 8, 0, 8)));
                return l;
            }
        });
    }

    /** Bos oldugunda kullaniciya anlasilir yonlendirme metni gosteren koyu JTable. */
    public static JTable bosMesajliTablo(TableModel model, String bosMesaj) {
        JTable tablo = new JTable(model) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (getRowCount() == 0 && bosMesaj != null) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    g2.setFont(NORMAL);
                    g2.setColor(METIN_IKINCIL);
                    String[] satirlar = bosMesaj.split("\n");
                    int y = Math.max(40, (getHeight() - satirlar.length * 20) / 2);
                    for (String s : satirlar) {
                        int w = g2.getFontMetrics().stringWidth(s);
                        g2.drawString(s, Math.max(12, (getWidth() - w) / 2), y);
                        y += 20;
                    }
                    g2.dispose();
                }
            }
        };
        tabloBicimlendir(tablo);
        return tablo;
    }

    /** Enum degerlerini koyu temada yuvarlak parlayan hap rozet seklinde cizen renderer. */
    public static DefaultTableCellRenderer rozetRenderer() {
        return new DefaultTableCellRenderer() {
            private Color rozetFg = METIN;
            private Color rozetBg = GRI_ACIK;

            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(
                        table, value, isSelected, false, row, col);
                lbl.setHorizontalAlignment(SwingConstants.CENTER);
                lbl.setFont(KUCUK_KALIN);
                lbl.setOpaque(true);
                lbl.setBackground(isSelected ? table.getSelectionBackground() : (row % 2 == 0 ? KART_YUZEY : TABLO_ZEBRA));

                if (value instanceof OncelikSeviyesi o) {
                    rozetFg = oncelikRengi(o);
                    rozetBg = oncelikArkaPlani(o);
                } else if (value instanceof OlayDurumu d) {
                    rozetFg = olayDurumuRengi(d);
                    rozetBg = olayDurumuArkaPlani(d);
                } else if (value instanceof EkipDurumu d) {
                    rozetFg = ekipDurumuRengi(d);
                    rozetBg = ekipDurumuArkaPlani(d);
                } else if (value instanceof EkipTuru t) {
                    rozetFg = ekipTuruRengi(t);
                    rozetBg = new Color(rozetFg.getRed(), rozetFg.getGreen(), rozetFg.getBlue(), 34);
                } else if (value instanceof BinaHasarDurumu b) {
                    rozetFg = binaHasarRengi(b);
                    rozetBg = binaHasarArkaPlani(b);
                } else {
                    rozetFg = METIN;
                    rozetBg = GRI_ACIK;
                }
                lbl.setForeground(rozetFg);
                return lbl;
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(rozetBg);
                g2.fillRoundRect(6, 5, Math.max(10, getWidth() - 12), Math.max(12, getHeight() - 10), 12, 12);
                g2.setColor(new Color(rozetFg.getRed(), rozetFg.getGreen(), rozetFg.getBlue(), 105));
                g2.drawRoundRect(6, 5, Math.max(10, getWidth() - 12), Math.max(12, getHeight() - 10), 12, 12);
                g2.dispose();
                setOpaque(false);
                super.paintComponent(g);
                setOpaque(true);
            }
        };
    }

    public static void hataGoster(Component parent, String mesaj) {
        JOptionPane.showMessageDialog(parent, mesaj, "Hata", JOptionPane.ERROR_MESSAGE);
    }

    public static void uyariGoster(Component parent, String mesaj) {
        JOptionPane.showMessageDialog(parent, mesaj, "Uyarı", JOptionPane.WARNING_MESSAGE);
    }

    public static void bilgiGoster(Component parent, String mesaj) {
        JOptionPane.showMessageDialog(parent, mesaj, "Bilgi", JOptionPane.INFORMATION_MESSAGE);
    }

    public static boolean onayIste(Component parent, String mesaj) {
        return JOptionPane.showConfirmDialog(parent, mesaj, "Onay",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    public static JLabel bolumBasligi(String metin) {
        JLabel l = new JLabel(metin);
        l.setFont(BASLIK);
        l.setForeground(METIN);
        return l;
    }

    public static void icBosluk(JComponent c, int ust, int sol, int alt, int sag) {
        c.setBorder(BorderFactory.createEmptyBorder(ust, sol, alt, sag));
    }

    /** Ince, yuvarlak koseli koyu obsidian kaydirma cubugu. */
    private static class ModernScrollBarUI extends BasicScrollBarUI {
        @Override
        protected void configureScrollBarColors() {
            thumbColor = new Color(51, 65, 85);
            trackColor = KART_YUZEY;
        }

        @Override
        protected JButton createDecreaseButton(int orientation) {
            return bosButon();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return bosButon();
        }

        private JButton bosButon() {
            JButton b = new JButton();
            b.setPreferredSize(new Dimension(0, 0));
            return b;
        }

        @Override
        protected void paintTrack(Graphics g, JComponent c, java.awt.Rectangle r) {
            g.setColor(KART_YUZEY);
            g.fillRect(r.x, r.y, r.width, r.height);
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, java.awt.Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(isDragging ? CAMGOBEGI : (isThumbRollover() ? new Color(71, 85, 105) : thumbColor));
            g2.fillRoundRect(r.x + 2, r.y + 2, Math.max(4, r.width - 4), Math.max(4, r.height - 4), 6, 6);
            g2.dispose();
        }
    }
}
