package afet112.gui;

import afet112.exception.GecersizVeriException;
import afet112.model.AltyapiDurumu;
import afet112.model.BinaHasarDurumu;
import afet112.model.Bolge;
import afet112.model.BolgeBaglantisi;
import afet112.model.EkipTuru;
import afet112.model.HasarliBina;
import afet112.model.Hastane;
import afet112.model.IstanbulOrmani;
import afet112.model.OlayTuru;
import afet112.model.OrtamKosulu;
import afet112.model.ToplanmaAlani;
import afet112.model.YerlesimDuzeni;
import afet112.model.ekip.Ekip;
import afet112.model.olay.Olay;
import afet112.service.DepremTatbikatiServisi;
import afet112.service.Rota;
import afet112.service.RotaHesaplayici;
import afet112.service.SimulasyonServisi;
import afet112.service.UygulamaBaglami;
import afet112.util.SesUtil;

import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Canli interaktif Uydu / Taktik Radar Istanbul kriz haritasi (Graphics2D).
 * - Mouse tekerlegi ile imlec odakli yakinlastirma (0.85x - 4.2x) ve surukleyerek gezme (Pan)
 * - 3 gorunum modu: Uydu (bathymetry, orman ortusu, kent dokusu, sokaklar), Taktik Radar, Aydinlik
 * - Her ilce cevresinde minyatur 3D ev/apartman yerlesimi ve canli yikik/hasarli bina katmani
 * - Deprem P/S sok dalgalari, artci sarsinti, helikopter hava koridoru, canli Dijkstra akisi
 */
public class HaritaPaneli extends JPanel {

    public enum HaritaModu {
        UYDU("Uydu"),
        RADAR("Radar"),
        AYDINLIK("Aydınlık");

        private final String etiket;

        HaritaModu(String etiket) {
            this.etiket = etiket;
        }

        public String getEtiket() {
            return etiket;
        }
    }

    private static final double HARITA_W = 1020.0;
    private static final double HARITA_H = 600.0;
    private static final int PADDING = 20;
    private static final double MIN_ZOOM = 0.85;
    private static final double MAX_ZOOM = 4.20;

    private final UygulamaBaglami baglam;
    private final List<Bolge> bolgeler;
    private final List<BolgeBaglantisi> baglantilar;
    private final Consumer<Olay> olayTiklandiginda;
    private final Consumer<Bolge> hizliIhbarIstendiginde;
    private final Consumer<Bolge> bolgeOzetiIstendiginde;
    private final Consumer<Bolge> bolgeBinalariIstendiginde;
    private final Consumer<HasarliBina> binaTiklandiginda;

    private List<Olay> aktifOlaylar = List.of();
    private List<Ekip> tumEkipler = List.of();
    private List<Hastane> hastaneler = List.of();
    private List<HasarliBina> hasarliBinalar = List.of();
    private List<ToplanmaAlani> toplanmaAlanlari = List.of();
    private Map<Integer, Integer> bolgeOlaySayilari = Map.of();

    private Integer vurgulananOlayId;
    private Integer takipEdilenEkipId;
    private Rota testRotasi;
    private HaritaModu haritaModu = HaritaModu.UYDU;
    private boolean isiHaritasiAcik = false;
    private boolean lejantAcik = true;
    private boolean toplanmaAlaniAcik = true;
    private boolean altyapiKatmaniAcik = true;
    private Runnable toplanmaEkraniIstendiginde;
    private int ustKenarBosluk = 0;
    private int sagKenarBosluk = 0;
    private int altKenarBosluk = 0;

    // Kamera (Zoom & Pan)
    private double zoom = 1.0;
    private double panX = 0.0;
    private double panY = 0.0;
    private int surukleBasX, surukleBasY;
    private double basPanX, basPanY;
    private boolean surukleniyor = false;

    // Floating zoom HUD hit-test alanlari
    private final Rectangle2D.Double rectZoomEksi = new Rectangle2D.Double();
    private final Rectangle2D.Double rectZoomArti = new Rectangle2D.Double();
    private final Rectangle2D.Double rectZoomSifirla = new Rectangle2D.Double();

    private BolgeBaglantisi uzerindekiYol;
    private Bolge uzerindekiBolge;
    private HasarliBina uzerindekiBina;
    private ToplanmaAlani uzerindekiToplanma;

    private double nabizFazi = 0.0;
    private float akisFazi = 0f;
    private double tsunamiFazi = 0.0;
    private double radarAci = 0.0;
    private double gemiTrafikFazi = 0.0;
    private final Timer animasyonTimer;

    public HaritaPaneli(UygulamaBaglami baglam,
                        Consumer<Olay> olayTiklandiginda,
                        Consumer<Bolge> hizliIhbarIstendiginde,
                        Consumer<Bolge> bolgeOzetiIstendiginde) {
        this(baglam, olayTiklandiginda, hizliIhbarIstendiginde, bolgeOzetiIstendiginde, null, null);
    }

    public HaritaPaneli(UygulamaBaglami baglam,
                        Consumer<Olay> olayTiklandiginda,
                        Consumer<Bolge> hizliIhbarIstendiginde,
                        Consumer<Bolge> bolgeOzetiIstendiginde,
                        Consumer<Bolge> bolgeBinalariIstendiginde,
                        Consumer<HasarliBina> binaTiklandiginda) {
        this.baglam = baglam;
        this.bolgeler = baglam.getBolgeDao().tumunuGetir();
        this.baglantilar = baglam.getRotaHesaplayici().getBaglantilar();
        this.olayTiklandiginda = olayTiklandiginda;
        this.hizliIhbarIstendiginde = hizliIhbarIstendiginde;
        this.bolgeOzetiIstendiginde = bolgeOzetiIstendiginde;
        this.bolgeBinalariIstendiginde = bolgeBinalariIstendiginde;
        this.binaTiklandiginda = binaTiklandiginda;

        setPreferredSize(new Dimension(760, 480));
        setToolTipText("");

        animasyonTimer = new Timer(33, e -> {
            if (!baglam.getSimulasyonServisi().isDuraklatildi()) {
                nabizFazi = (nabizFazi + 0.055) % (Math.PI * 2);
                akisFazi = (akisFazi + 0.65f) % 24f;
                tsunamiFazi = (tsunamiFazi + 0.036) % 10_000.0;
                radarAci = (radarAci + 0.045) % (Math.PI * 2);
                gemiTrafikFazi = (gemiTrafikFazi + 0.0022) % 1.0;
            }
            repaint();
        });
        animasyonTimer.start();

        addMouseWheelListener(e -> {
            double carpan = e.getWheelRotation() < 0 ? 1.16 : (1.0 / 1.16);
            yakinlastir(carpan, e.getX(), e.getY());
        });

        MouseAdapter fare = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    surukleBasX = e.getX();
                    surukleBasY = e.getY();
                    basPanX = panX;
                    basPanY = panY;
                    surukleniyor = false;
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) return;
                int dx = e.getX() - surukleBasX;
                int dy = e.getY() - surukleBasY;
                if (!surukleniyor && Math.hypot(dx, dy) > 5) {
                    surukleniyor = true;
                    setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                }
                if (surukleniyor) {
                    panX = basPanX + dx;
                    panY = basPanY + dy;
                    panSinirla();
                    repaint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (surukleniyor) {
                    surukleniyor = false;
                    setCursor(Cursor.getDefaultCursor());
                    repaint();
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                if (zoomHudUzerindeMi(e.getX(), e.getY())) {
                    setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                    return;
                }
                SimulasyonServisi.AktifGorev ag = ekipBul(e.getX(), e.getY());
                Olay o = (ag == null) ? olayBul(e.getX(), e.getY()) : null;
                HasarliBina hb = (ag == null && o == null) ? binaBul(e.getX(), e.getY()) : null;
                ToplanmaAlani ta = (ag == null && o == null && hb == null) ? toplanmaAlaniBul(e.getX(), e.getY()) : null;
                Bolge b = (ag == null && o == null && hb == null && ta == null) ? bolgeBul(e.getX(), e.getY()) : null;
                BolgeBaglantisi y = (ag == null && o == null && hb == null && ta == null && b == null)
                        ? yolBul(e.getX(), e.getY()) : null;

                boolean degisti = (y != uzerindekiYol) || (b != uzerindekiBolge)
                        || (hb != uzerindekiBina) || (ta != uzerindekiToplanma);
                uzerindekiBolge = b;
                uzerindekiYol = y;
                uzerindekiBina = hb;
                uzerindekiToplanma = ta;
                setCursor((ag != null || o != null || hb != null || ta != null || b != null || y != null)
                        ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                        : Cursor.getDefaultCursor());
                if (degisti) repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                uzerindekiYol = null;
                uzerindekiBolge = null;
                uzerindekiBina = null;
                uzerindekiToplanma = null;
                setCursor(Cursor.getDefaultCursor());
                repaint();
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                // 1) Zoom HUD butonlari
                if (rectZoomArti.contains(e.getX(), e.getY())) {
                    yakinlastir(1.25, getWidth() / 2, getHeight() / 2);
                    return;
                }
                if (rectZoomEksi.contains(e.getX(), e.getY())) {
                    yakinlastir(0.80, getWidth() / 2, getHeight() / 2);
                    return;
                }
                if (rectZoomSifirla.contains(e.getX(), e.getY())) {
                    gorunumuSifirla();
                    return;
                }

                // 2) Hareketli ekip takibi, Olay, Hasarli Bina, Toplanma Alani, Ilce, Yol tiklamalari
                SimulasyonServisi.AktifGorev ag = ekipBul(e.getX(), e.getY());
                if (ag != null) {
                    int id = ag.getEkip().getId();
                    takipEdilenEkipId = (takipEdilenEkipId != null && takipEdilenEkipId == id) ? null : id;
                    repaint();
                    return;
                }
                Olay o = olayBul(e.getX(), e.getY());
                if (o != null) {
                    if (olayTiklandiginda != null) olayTiklandiginda.accept(o);
                    return;
                }
                HasarliBina hb = binaBul(e.getX(), e.getY());
                if (hb != null) {
                    if (binaTiklandiginda != null) {
                        binaTiklandiginda.accept(hb);
                    } else {
                        binaMenusuAc(hb, e.getX(), e.getY());
                    }
                    return;
                }
                ToplanmaAlani ta = toplanmaAlaniBul(e.getX(), e.getY());
                if (ta != null) {
                    toplanmaMenusuAc(ta, e.getX(), e.getY());
                    return;
                }
                Bolge b = bolgeBul(e.getX(), e.getY());
                if (b != null) {
                    bolgeMenusuAc(b, e.getX(), e.getY());
                    return;
                }
                BolgeBaglantisi y = yolBul(e.getX(), e.getY());
                if (y != null) {
                    if (baglam.getRotaHesaplayici().yolKapaliMi(y)) {
                        kapaliYolMenusuAc(y, e.getX(), e.getY());
                    } else {
                        baglam.getYonlendirmeServisi().yolDurumuDegistir(y, true);
                        repaint();
                    }
                    return;
                }

                // 3) Bos alana cift tiklama = hizli zoom / sifirla; tek tik = takibi birak
                if (e.getClickCount() == 2) {
                    if (zoom < 1.8) {
                        yakinlastir(2.2 / zoom, e.getX(), e.getY());
                    } else {
                        gorunumuSifirla();
                    }
                } else if (takipEdilenEkipId != null) {
                    takipEdilenEkipId = null;
                    repaint();
                }
            }
        };
        addMouseListener(fare);
        addMouseMotionListener(fare);
    }

    private boolean zoomHudUzerindeMi(int mx, int my) {
        return rectZoomEksi.contains(mx, my) || rectZoomArti.contains(mx, my) || rectZoomSifirla.contains(mx, my);
    }

    private void kapaliYolMenusuAc(BolgeBaglantisi yol, int x, int y) {
        JPopupMenu menu = new JPopupMenu();

        JMenuItem miIsMakinesi = new JMenuItem("İş Makinesi Gönder (Enkaz Temizle & Aç)");
        miIsMakinesi.setFont(Tema.KALIN);
        miIsMakinesi.addActionListener(e -> {
            try {
                baglam.getYonlendirmeServisi().yolAcmaEkibiGonder(yol);
                repaint();
            } catch (GecersizVeriException ex) {
                Tema.uyariGoster(HaritaPaneli.this, ex.getMessage());
            }
        });

        JMenuItem miManuelAc = new JMenuItem("Yolu Anında Aç (Manuel)");
        miManuelAc.setFont(Tema.NORMAL);
        miManuelAc.addActionListener(e -> {
            baglam.getYonlendirmeServisi().yolDurumuDegistir(yol, false);
            repaint();
        });

        menu.add(miIsMakinesi);
        menu.add(miManuelAc);
        menu.show(this, x, y);
    }

    private void bolgeMenusuAc(Bolge b, int x, int y) {
        JPopupMenu menu = new JPopupMenu();

        JMenuItem miIhbar = new JMenuItem("+ " + b.getAd() + " İçin Yeni İhbar Kaydet");
        miIhbar.setFont(Tema.KALIN);
        miIhbar.addActionListener(e -> {
            if (hizliIhbarIstendiginde != null) hizliIhbarIstendiginde.accept(b);
        });

        JMenuItem miYaklas = new JMenuItem(b.getAd() + " İlçesine Yakınlaştır (Uydu)");
        miYaklas.setFont(Tema.NORMAL);
        miYaklas.addActionListener(e -> bolgeyeOdaklan(b));

        long ilceBinaSay = hasarliBinalar.stream()
                .filter(hb -> hb.getBolge() != null && hb.getBolge().equals(b))
                .count();
        JMenuItem miBinalar = new JMenuItem(b.getAd() + " Hasarlı Binalar (" + ilceBinaSay + ")");
        miBinalar.setFont(Tema.NORMAL);
        miBinalar.setEnabled(ilceBinaSay > 0 && bolgeBinalariIstendiginde != null);
        miBinalar.addActionListener(e -> {
            if (bolgeBinalariIstendiginde != null) bolgeBinalariIstendiginde.accept(b);
        });

        JMenuItem miOzet = new JMenuItem(b.getAd() + " İlçe Özeti (SQL Stored Procedure)");
        miOzet.setFont(Tema.NORMAL);
        miOzet.addActionListener(e -> {
            if (bolgeOzetiIstendiginde != null) bolgeOzetiIstendiginde.accept(b);
        });

        JMenuItem miIha = new JMenuItem("İHA ile Termal Tarama Başlat");
        miIha.setFont(Tema.NORMAL);
        miIha.addActionListener(e -> {
            baglam.getDepremTatbikatiServisi().ihaTaramasiBaslat(b, "IHA-01");
            if (baglam.getYonlendirmeServisi() != null) {
                try {
                    baglam.getYonlendirmeServisi().ihaKesifGonder(b, null);
                } catch (GecersizVeriException ignored) {
                }
            }
            repaint();
        });

        AltyapiDurumu altDurum = baglam.getAltyapiServisi() != null
                ? baglam.getAltyapiServisi().durumGetir(b.getId()) : null;
        boolean acikGaz = altDurum != null && altDurum.isDogalgazKacagi() && !altDurum.isDogalgazVanasiKapali();
        boolean arizaVar = altDurum != null && altDurum.herhangiArizaVarMi();

        JMenuItem miVana = new JMenuItem("İGDAŞ Doğalgaz Vanasını Uzaktan Kapat");
        miVana.setFont(Tema.KALIN);
        miVana.setEnabled(acikGaz);
        miVana.addActionListener(e -> {
            if (baglam.getAltyapiServisi().dogalgazVanasiUzaktanKapat(b.getId())) {
                baglam.getSimulasyonServisi().gunluk("[SCADA VANA] " + b.getAd()
                        + " doğalgaz ana vanası uzaktan kapatıldı — yangın riski önlendi.");
                SesUtil.telsizAnonsuOku(b.getAd() + " doğalgaz vanası uzaktan kapatıldı.");
                baglam.getSimulasyonServisi().durumDegistiBildir();
                repaint();
            }
        });

        JMenuItem miAltyapi = new JMenuItem("Enerji & Altyapı Ekibi Sevk Et");
        miAltyapi.setFont(Tema.NORMAL);
        miAltyapi.setEnabled(arizaVar && baglam.getYonlendirmeServisi() != null);
        miAltyapi.addActionListener(e -> {
            try {
                baglam.getYonlendirmeServisi().altyapiEkibiGonder(b, null);
            } catch (GecersizVeriException ex) {
                Tema.uyariGoster(HaritaPaneli.this, ex.getMessage());
            }
        });

        menu.add(miIha);
        menu.add(miVana);
        menu.add(miAltyapi);
        menu.addSeparator();
        menu.add(miIhbar);
        menu.add(miYaklas);
        menu.add(miBinalar);
        menu.addSeparator();
        menu.add(miOzet);
        menu.show(this, x, y);
    }

    private void binaMenusuAc(HasarliBina hb, int x, int y) {
        JPopupMenu menu = new JPopupMenu();
        JMenuItem miBaslik = new JMenuItem(hb.getBinaAdi() + " (" + hb.getDurum().getEtiket() + ")");
        miBaslik.setEnabled(false);
        miBaslik.setFont(Tema.KUCUK_KALIN);
        menu.add(miBaslik);
        menu.addSeparator();

        JMenuItem miOdak = new JMenuItem("Bu Binaya Yakınlaştır");
        miOdak.addActionListener(e -> noktayaOdaklan(hb.getHaritaX(), hb.getHaritaY(), 2.8));
        menu.add(miOdak);

        if (hb.getOlayId() != null && olayTiklandiginda != null) {
            JMenuItem miOlay = new JMenuItem("Bağlı Olayı Aç (#" + hb.getOlayId() + ")");
            miOlay.setFont(Tema.KALIN);
            miOlay.addActionListener(e -> baglam.getOlayServisi().idIleGetir(hb.getOlayId()).ifPresent(olayTiklandiginda));
            menu.add(miOlay);
        }

        if (hb.getDurum().aktifHasarMi()) {
            JMenuItem miTahliye = new JMenuItem("Tahliye / Kurtarıldı İşaretle");
            miTahliye.addActionListener(e -> baglam.getDepremTatbikatiServisi().binaTahliyeEt(hb.getId()));
            menu.add(miTahliye);
        }
        menu.show(this, x, y);
    }

    // ------------------------------------------------------------------
    //  Dis veri & kamera kontrolleri
    // ------------------------------------------------------------------

    public void verileriYenile(List<Olay> aktifOlaylar, List<Ekip> tumEkipler,
                               List<Hastane> hastaneler, Map<Integer, Integer> bolgeOlaySayilari) {
        verileriYenile(aktifOlaylar, tumEkipler, hastaneler, bolgeOlaySayilari, List.of());
    }

    public void verileriYenile(List<Olay> aktifOlaylar, List<Ekip> tumEkipler,
                               List<Hastane> hastaneler, Map<Integer, Integer> bolgeOlaySayilari,
                               List<HasarliBina> hasarliBinalar) {
        this.aktifOlaylar = aktifOlaylar;
        this.tumEkipler = tumEkipler;
        this.hastaneler = hastaneler;
        this.bolgeOlaySayilari = bolgeOlaySayilari;
        this.hasarliBinalar = hasarliBinalar == null ? List.of() : hasarliBinalar;
        repaint();
    }

    public void setVurgulananOlayId(Integer olayId) {
        this.vurgulananOlayId = olayId;
        repaint();
    }

    public void setTestRotasi(Rota rota) {
        this.testRotasi = rota;
        repaint();
    }

    public HaritaModu getHaritaModu() {
        return haritaModu;
    }

    public void setHaritaModu(HaritaModu haritaModu) {
        this.haritaModu = haritaModu == null ? HaritaModu.UYDU : haritaModu;
        repaint();
    }

    public boolean isKoyuMod() {
        return haritaModu != HaritaModu.AYDINLIK;
    }

    public void setKoyuMod(boolean koyuMod) {
        setHaritaModu(koyuMod ? HaritaModu.UYDU : HaritaModu.AYDINLIK);
    }

    public boolean isIsiHaritasiAcik() {
        return isiHaritasiAcik;
    }

    public void setIsiHaritasiAcik(boolean acik) {
        this.isiHaritasiAcik = acik;
        repaint();
    }

    public boolean isLejantAcik() {
        return lejantAcik;
    }

    public void setLejantAcik(boolean lejantAcik) {
        this.lejantAcik = lejantAcik;
        repaint();
    }

    public void setToplanmaAlanlari(List<ToplanmaAlani> alanlar) {
        this.toplanmaAlanlari = alanlar == null ? List.of() : alanlar;
        repaint();
    }

    public boolean isToplanmaAlaniAcik() {
        return toplanmaAlaniAcik;
    }

    public void setToplanmaAlaniAcik(boolean acik) {
        this.toplanmaAlaniAcik = acik;
        repaint();
    }

    public boolean isAltyapiKatmaniAcik() {
        return altyapiKatmaniAcik;
    }

    public void setAltyapiKatmaniAcik(boolean acik) {
        this.altyapiKatmaniAcik = acik;
        repaint();
    }

    public void setToplanmaEkraniIstendiginde(Runnable r) {
        this.toplanmaEkraniIstendiginde = r;
    }

    public Integer getTakipEdilenEkipId() {
        return takipEdilenEkipId;
    }

    public void setTakipEdilenEkipId(Integer ekipId) {
        this.takipEdilenEkipId = ekipId;
        repaint();
    }

    private void toplanmaMenusuAc(ToplanmaAlani ta, int x, int y) {
        JPopupMenu menu = new JPopupMenu();
        JMenuItem miBaslik = new JMenuItem(ta.getAd() + " (" + ta.getDoluKisi() + "/" + ta.getKapasite() + ")");
        miBaslik.setEnabled(false);
        miBaslik.setFont(Tema.KUCUK_KALIN);
        menu.add(miBaslik);
        menu.addSeparator();

        JMenuItem miYaklas = new JMenuItem("Haritada Yakınlaştır");
        miYaklas.addActionListener(e -> noktayaOdaklan(ta.getHaritaX(), ta.getHaritaY(), 2.5));
        menu.add(miYaklas);

        if (baglam.getToplanmaAlaniServisi() != null) {
            JMenuItem miCadir = new JMenuItem("+50 Çadır Kur (AFAD +250 Kapasite)");
            miCadir.setFont(Tema.KALIN);
            miCadir.addActionListener(e -> {
                try {
                    baglam.getToplanmaAlaniServisi().manuelCadirKur(ta.getId(), 50);
                    setToplanmaAlanlari(baglam.getToplanmaAlaniServisi().tumAlanlar());
                } catch (GecersizVeriException ex) {
                    Tema.uyariGoster(HaritaPaneli.this, ex.getMessage());
                }
            });
            menu.add(miCadir);
        }

        if (toplanmaEkraniIstendiginde != null) {
            JMenuItem miEkran = new JMenuItem("Toplanma Alanları Ekranını Aç");
            miEkran.addActionListener(e -> toplanmaEkraniIstendiginde.run());
            menu.add(miEkran);
        }
        menu.show(this, x, y);
    }

    /** Harita uzerinde yuzen panellerin kapatmadigi alana gore odak ve HUD bosluklarini ayarlar. */
    public void setGuvenliKenarBosluklari(int ust, int sag, int alt) {
        int yUst = Math.max(0, ust);
        int ySag = Math.max(0, sag);
        int yAlt = Math.max(0, alt);
        if (this.ustKenarBosluk == yUst && this.sagKenarBosluk == ySag && this.altKenarBosluk == yAlt) {
            return;
        }
        this.ustKenarBosluk = yUst;
        this.sagKenarBosluk = ySag;
        this.altKenarBosluk = yAlt;
        panSinirla();
        repaint();
    }

    public void yakinlastir(double carpan, int mx, int my) {
        double eskiOlcek = olcek();
        double yeniZoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom * carpan));
        if (Math.abs(yeniZoom - zoom) < 0.001) return;

        // Imlec altindaki harita noktasini zoom sonrasinda sabit tut
        double hx = (mx - tabanOfsetX() - panX) / eskiOlcek;
        double hy = (my - tabanOfsetY() - panY) / eskiOlcek;

        zoom = yeniZoom;
        double yeniOlcek = olcek();
        panX = mx - tabanOfsetX() - hx * yeniOlcek;
        panY = my - tabanOfsetY() - hy * yeniOlcek;
        panSinirla();
        repaint();
    }

    public void gorunumuSifirla() {
        zoom = 1.0;
        panX = 0.0;
        panY = 0.0;
        repaint();
    }

    public void noktayaOdaklan(double hx, double hy, double hedefZoom) {
        zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, hedefZoom));
        double s = olcek();
        double alanW = Math.max(180.0, getWidth() - sagKenarBosluk);
        double alanH = Math.max(140.0, getHeight() - ustKenarBosluk - altKenarBosluk);
        panX = (alanW / 2.0) - tabanOfsetX() - hx * s;
        panY = (ustKenarBosluk + alanH / 2.0) - tabanOfsetY() - hy * s;
        panSinirla();
        repaint();
    }

    public void bolgeyeOdaklan(Bolge bolge) {
        if (bolge == null) return;
        noktayaOdaklan(bolge.getX(), bolge.getY(), 2.5);
    }

    public void durdur() {
        animasyonTimer.stop();
    }

    // ------------------------------------------------------------------
    //  Koordinat & Kamera donusumu
    // ------------------------------------------------------------------

    private double tabanOlcek() {
        double sx = Math.max(180.0, getWidth() - 2.0 * PADDING - sagKenarBosluk) / HARITA_W;
        double sy = Math.max(140.0, getHeight() - 2.0 * PADDING - ustKenarBosluk - altKenarBosluk) / HARITA_H;
        return Math.max(0.2, Math.min(sx, sy));
    }

    private double olcek() {
        return tabanOlcek() * zoom;
    }

    private double tabanOfsetX() {
        return (getWidth() - sagKenarBosluk - HARITA_W * olcek()) / 2.0;
    }

    private double tabanOfsetY() {
        return ustKenarBosluk + (getHeight() - ustKenarBosluk - altKenarBosluk - HARITA_H * olcek()) / 2.0;
    }

    private void panSinirla() {
        double w = HARITA_W * olcek();
        double h = HARITA_H * olcek();
        double maxPanX = Math.max(140.0, w * 0.45);
        double maxPanY = Math.max(110.0, h * 0.45);
        panX = Math.max(-maxPanX, Math.min(maxPanX, panX));
        panY = Math.max(-maxPanY, Math.min(maxPanY, panY));
    }

    private double fx(double hx) {
        return tabanOfsetX() + panX + hx * olcek();
    }

    private double fy(double hy) {
        return tabanOfsetY() + panY + hy * olcek();
    }

    private int tx(double hx) {
        return (int) Math.round(fx(hx));
    }

    private int ty(double hy) {
        return (int) Math.round(fy(hy));
    }

    private boolean koyuTemaMi() {
        return haritaModu != HaritaModu.AYDINLIK;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        // Deprem veya artci sarsinti aninda kamera sarsintisi
        DepremTatbikatiServisi.AktifTatbikat tatbikat = baglam.getDepremTatbikatiServisi().getAktifTatbikat();
        double sarsintiX = 0, sarsintiY = 0;
        if (tatbikat != null) {
            long simdi = System.currentTimeMillis();
            long gecenMs = simdi - tatbikat.baslangicMs();
            if (gecenMs >= 0 && gecenMs < 1600) {
                double azalma = 1.0 - (gecenMs / 1600.0);
                double genlik = (3.5 + (tatbikat.plan().buyukluk() - 5.0) * 2.4) * azalma * azalma;
                sarsintiX = Math.sin(gecenMs * 0.065) * genlik;
                sarsintiY = Math.cos(gecenMs * 0.082) * genlik * 0.8;
                g2.translate(sarsintiX, sarsintiY);
            } else if (tatbikat.sonArtciMs() > 0) {
                long artciMs = simdi - tatbikat.sonArtciMs();
                if (artciMs >= 0 && artciMs < 900) {
                    double azalma = 1.0 - (artciMs / 900.0);
                    double genlik = 3.6 * azalma * azalma;
                    sarsintiX = Math.sin(artciMs * 0.075) * genlik;
                    sarsintiY = Math.cos(artciMs * 0.092) * genlik * 0.75;
                    g2.translate(sarsintiX, sarsintiY);
                }
            }
        }

        cizDenizVeIstanbulKiyilari(g2);
        if (haritaModu == HaritaModu.RADAR) {
            cizRadarIzgarasi(g2);
        } else if (haritaModu == HaritaModu.UYDU) {
            cizUyduKoordinatIzgarasi(g2);
        }
        cizBogazGemileriVeKbrn(g2);
        DepremTatbikatiServisi.AktifTsunami tsunami = baglam.getDepremTatbikatiServisi().getAktifTsunami();
        DepremTatbikatiServisi.YaklasanTsunami yaklasan =
                (tsunami == null) ? baglam.getDepremTatbikatiServisi().getYaklasanTsunami() : null;
        if (tsunami != null || yaklasan != null) {
            cizTsunamiEtkiAlanlari(g2, tsunami, yaklasan);
        }
        if (tatbikat != null) cizDepremHasarBolgeleri(g2, tatbikat);
        if (isiHaritasiAcik) cizIsiHaritasi(g2);
        cizBaglantilar(g2);
        cizBinalarVeHasarlar(g2);
        cizAktifRotalar(g2);
        cizTestRotasi(g2);
        cizBolgeler(g2);
        if (altyapiKatmaniAcik && baglam.getAltyapiServisi() != null) {
            cizAltyapiKatmani(g2);
        }
        cizHastaneler(g2);
        if (toplanmaAlaniAcik && !toplanmaAlanlari.isEmpty()) {
            cizToplanmaAlanlari(g2);
        }
        if (baglam.getDepremTatbikatiServisi().aktifOrmanYanginiVarMi()) {
            cizOrmanYanginlari(g2);
        }
        if (tatbikat != null) cizSokDalgalariVeMerkezUssu(g2, tatbikat);
        if (tsunami != null || yaklasan != null) {
            cizTsunamiDalgaAnimasyonu(g2, tsunami, yaklasan);
        }
        cizHavaDurumuEfekti(g2);
        cizAktifOlaylar(g2);
        cizIhaTaramalari(g2);
        cizHareketliEkipler(g2);

        if (sarsintiX != 0 || sarsintiY != 0) {
            g2.translate(-sarsintiX, -sarsintiY);
        }
        cizPusula(g2);
        cizDurumRozetleri(g2);
        cizLejant(g2);
        cizZoomKontrolu(g2);

        g2.dispose();
    }

    /**
     * Alt katman: Marmara Denizi dalga enerji alani, yonlu tsunami koridoru ve Istanbul kiyilarina
     * kirpilmis animasyonlu kiyi su baskini bolgeleri.
     */
    private void cizTsunamiEtkiAlanlari(Graphics2D g2,
                                        DepremTatbikatiServisi.AktifTsunami tsunami,
                                        DepremTatbikatiServisi.YaklasanTsunami yaklasan) {
        DepremTatbikatiServisi.TsunamiKaynak kaynak = (tsunami != null) ? tsunami.kaynak() : yaklasan.kaynak();
        double dalgaMetre = (tsunami != null) ? tsunami.dalgaMetre() : yaklasan.dalgaMetre();
        List<Bolge> hedefKiyilar = (tsunami != null) ? tsunami.etkilenenKiyilar() : yaklasan.riskliKiyilar();

        int kx = tx(kaynak.getHaritaX());
        int ky = ty(kaynak.getHaritaY());
        double s = olcek();
        boolean koyu = koyuTemaMi();

        // 1) Marmara Denizi kaynak enerjisi parlamasi
        float enerjiR = Math.max(12f, (float) ((185.0 + dalgaMetre * 28.0) * s));
        RadialGradientPaint denizEnerji = new RadialGradientPaint(
                new Point2D.Float(kx, ky), enerjiR,
                new float[]{0f, 0.48f, 1f},
                tsunami != null
                        ? new Color[]{new Color(14, 165, 233, 88), new Color(6, 182, 212, 36), new Color(6, 182, 212, 0)}
                        : new Color[]{new Color(56, 189, 248, 52), new Color(245, 158, 11, 22), new Color(6, 182, 212, 0)});
        g2.setPaint(denizEnerji);
        g2.fill(new Ellipse2D.Double(kx - enerjiR, ky - enerjiR, enerjiR * 2, enerjiR * 2));

        // 2) Kaynaktan tehdit altindaki kiyilara uzanan yonlu tsunami koridoru yelpazesi
        if (!hedefKiyilar.isEmpty()) {
            double[] acilar = hesaplaKiyiAciAraligi(kx, ky, hedefKiyilar);
            double koridorR = Math.max(80.0 * s, enUzakKiyiMesafesiPx(kx, ky, hedefKiyilar) + 24.0 * s);
            Path2D koridor = new Path2D.Double();
            koridor.moveTo(kx, ky);
            int adim = 28;
            for (int i = 0; i <= adim; i++) {
                double a = acilar[0] + (acilar[1] - acilar[0]) * (i / (double) adim);
                koridor.lineTo(kx + Math.cos(a) * koridorR, ky + Math.sin(a) * koridorR);
            }
            koridor.closePath();
            g2.setColor(tsunami != null
                    ? new Color(14, 165, 233, koyu ? 30 : 40)
                    : new Color(245, 158, 11, koyu ? 20 : 28));
            g2.fill(koridor);
        }

        // 3) Istanbul kara poligonlarina kirpilmis su baskini bolgeleri
        Area karaAlani = new Area(avrupaPoligonu());
        karaAlani.add(new Area(anadoluPoligonu()));

        if (tsunami != null) {
            cizKiyiSuBaskini(g2, tsunami, karaAlani, s, koyu);
        } else {
            cizYaklasanTsunamiAlanlari(g2, yaklasan, karaAlani, s);
        }
    }

    private void cizKiyiSuBaskini(Graphics2D g2, DepremTatbikatiServisi.AktifTsunami tsunami,
                                  Area karaAlani, double s, boolean koyu) {
        List<Bolge> kiyilar = tsunami.etkilenenKiyilar();
        Shape anaKlip = g2.getClip();

        // Kirpilmis kara ici su baskini dolgusu ve dalga cizgileri
        g2.clip(karaAlani);
        for (int idx = 0; idx < kiyilar.size(); idx++) {
            Bolge kiyi = kiyilar.get(idx);
            int bx = tx(kiyi.getX());
            int by = ty(kiyi.getY());
            double nabiz = 0.94 + 0.08 * Math.sin(tsunamiFazi * 2.1 - idx * 0.85);
            double etkiR = Math.max(16.0, tsunami.kiyiEtkiYaricapiPx(kiyi) * s * nabiz);

            RadialGradientPaint selBoyasi = new RadialGradientPaint(
                    new Point2D.Float(bx, by), Math.max(2f, (float) etkiR),
                    new float[]{0f, 0.58f, 1f},
                    new Color[]{
                            new Color(2, 132, 199, koyu ? 155 : 130),
                            new Color(6, 182, 212, koyu ? 108 : 92),
                            new Color(56, 189, 248, 22)
                    });
            g2.setPaint(selBoyasi);
            g2.fill(new Ellipse2D.Double(bx - etkiR, by - etkiR, etkiR * 2, etkiR * 2));

            // Su baskini alani icinde animasyonlu su dalgasi cizgileri
            Area selKlip = new Area(karaAlani);
            selKlip.intersect(new Area(new Ellipse2D.Double(bx - etkiR, by - etkiR, etkiR * 2, etkiR * 2)));
            Shape karaKlip = g2.getClip();
            g2.setClip(selKlip);
            g2.setColor(new Color(186, 230, 253, koyu ? 95 : 125));
            g2.setStroke(new BasicStroke(1.25f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            double adimY = Math.max(7.0, etkiR * 0.28);
            double fazKayma = (tsunamiFazi * 12.0 + idx * 5.0) % adimY;
            for (double dy = -etkiR + fazKayma; dy <= etkiR; dy += adimY) {
                Path2D cizgi = new Path2D.Double();
                for (int p = 0; p <= 16; p++) {
                    double px = bx - etkiR + (etkiR * 2.0) * (p / 16.0);
                    double py = by + dy + Math.sin(p * 0.9 + tsunamiFazi * 3.0 + idx) * (2.2 * s);
                    if (p == 0) cizgi.moveTo(px, py);
                    else cizgi.lineTo(px, py);
                }
                g2.draw(cizgi);
            }
            g2.setClip(karaKlip);
        }
        g2.setClip(anaKlip);

        // Kara disinda da net gorunen kesikli su baskini sinir halkasi
        for (int idx = 0; idx < kiyilar.size(); idx++) {
            Bolge kiyi = kiyilar.get(idx);
            int bx = tx(kiyi.getX());
            int by = ty(kiyi.getY());
            double nabiz = 0.94 + 0.08 * Math.sin(tsunamiFazi * 2.1 - idx * 0.85);
            double etkiR = Math.max(16.0, tsunami.kiyiEtkiYaricapiPx(kiyi) * s * nabiz);

            g2.setColor(new Color(224, 242, 254, 110));
            g2.setStroke(new BasicStroke(1.1f));
            g2.draw(new Ellipse2D.Double(bx - etkiR * 0.72, by - etkiR * 0.72, etkiR * 1.44, etkiR * 1.44));

            g2.setColor(new Color(56, 189, 248, 215));
            g2.setStroke(new BasicStroke(2.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                    8f, new float[]{8f, 5f}, akisFazi % 13f));
            g2.draw(new Ellipse2D.Double(bx - etkiR, by - etkiR, etkiR * 2, etkiR * 2));
        }
    }

    private void cizYaklasanTsunamiAlanlari(Graphics2D g2, DepremTatbikatiServisi.YaklasanTsunami yaklasan,
                                            Area karaAlani, double s) {
        List<Bolge> riskli = yaklasan.riskliKiyilar();
        double nabiz = (Math.sin(tsunamiFazi * 3.2) + 1.0) / 2.0;
        Shape anaKlip = g2.getClip();
        g2.clip(karaAlani);
        for (Bolge kiyi : riskli) {
            int bx = tx(kiyi.getX());
            int by = ty(kiyi.getY());
            double etkiR = Math.max(16.0, (46.0 + yaklasan.dalgaMetre() * 7.0) * s);
            g2.setColor(new Color(245, 158, 11, (int) (38 + nabiz * 36)));
            g2.fill(new Ellipse2D.Double(bx - etkiR, by - etkiR, etkiR * 2, etkiR * 2));
        }
        g2.setClip(anaKlip);

        for (Bolge kiyi : riskli) {
            int bx = tx(kiyi.getX());
            int by = ty(kiyi.getY());
            double etkiR = Math.max(16.0, (46.0 + yaklasan.dalgaMetre() * 7.0) * s);
            g2.setColor(new Color(251, 191, 36, (int) (130 + nabiz * 80)));
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                    8f, new float[]{6f, 5f}, akisFazi % 11f));
            g2.draw(new Ellipse2D.Double(bx - etkiR, by - etkiR, etkiR * 2, etkiR * 2));
        }
    }

    /**
     * Ust katman: Marmara'dan kiyiya surekli ilerleyen sinus tepeli kopuklu dalga cepheleri,
     * kiyiya carpan kirilma dalgalari, ilce su baskini rozetleri ve kaynak merkezi isaretcisi.
     */
    private void cizTsunamiDalgaAnimasyonu(Graphics2D g2,
                                            DepremTatbikatiServisi.AktifTsunami tsunami,
                                            DepremTatbikatiServisi.YaklasanTsunami yaklasan) {
        DepremTatbikatiServisi.TsunamiKaynak kaynak = (tsunami != null) ? tsunami.kaynak() : yaklasan.kaynak();
        double dalgaMetre = (tsunami != null) ? tsunami.dalgaMetre() : yaklasan.dalgaMetre();
        List<Bolge> hedefKiyilar = (tsunami != null) ? tsunami.etkilenenKiyilar() : yaklasan.riskliKiyilar();

        int kx = tx(kaynak.getHaritaX());
        int ky = ty(kaynak.getHaritaY());
        double s = olcek();
        double[] acilar = hesaplaKiyiAciAraligi(kx, ky, hedefKiyilar);
        double maxMenzilPx = Math.max(115.0 * s, enUzakKiyiMesafesiPx(kx, ky, hedefKiyilar) + 26.0 * s);
        double cizgiOlcek = Math.min(1.5, Math.max(0.85, zoom));

        if (tsunami != null) {
            // 1) Marmara Denizi'nden etkilenen kiyiya ilerleyen 5 sinus tepeli kopuklu dalga cephesi
            for (int w = 0; w < 5; w++) {
                double faz = (tsunamiFazi * 0.20 + w / 5.0) % 1.0;
                double r = (16.0 * s) + faz * maxMenzilPx;
                double gorunurluk = faz < 0.12
                        ? (faz / 0.12)
                        : (faz > 0.78 ? Math.max(0.0, (1.0 - faz) / 0.22) : 1.0);
                if (gorunurluk <= 0.02) continue;

                Path2D anaCephe = sinusDalgaYolu(kx, ky, r, acilar[0], acilar[1], 3.0 * s, w * 1.35);
                Path2D kopukCephe = sinusDalgaYolu(kx, ky, r * 0.965, acilar[0] + 0.02, acilar[1] - 0.02, 2.3 * s, w * 1.35 + 0.4);

                g2.setColor(new Color(2, 132, 199, (int) Math.round(92 * gorunurluk)));
                g2.setStroke(new BasicStroke((float) (9.5 * cizgiOlcek), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(anaCephe);

                g2.setColor(new Color(56, 189, 248, (int) Math.round(225 * gorunurluk)));
                g2.setStroke(new BasicStroke((float) ((4.2 - faz * 1.4) * cizgiOlcek), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(anaCephe);

                g2.setColor(new Color(240, 249, 255, (int) Math.round(210 * gorunurluk)));
                g2.setStroke(new BasicStroke((float) (1.9 * cizgiOlcek), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                        8f, new float[]{10f, 5f}, akisFazi % 15f));
                g2.draw(kopukCephe);
            }

            // 2) Her etkilenen kiyi ilcesine carpan dalga kirilmasi ve SU BASKINI rozeti
            Set<Integer> hasarRozetliBolgeler = new HashSet<>();
            if (zoom < 1.85) {
                for (HasarliBina hb : hasarliBinalar) {
                    if (hb.getBolge() == null || !hb.getDurum().aktifHasarMi()) continue;
                    if (hb.getDurum() == BinaHasarDurumu.YIKIK || hb.getDurum() == BinaHasarDurumu.AGIR_HASARLI) {
                        hasarRozetliBolgeler.add(hb.getBolge().getId());
                    }
                }
            }

            for (int idx = 0; idx < hedefKiyilar.size(); idx++) {
                Bolge kiyi = hedefKiyilar.get(idx);
                int bx = tx(kiyi.getX());
                int by = ty(kiyi.getY());
                double gelisAci = Math.atan2(by - ky, bx - kx);

                for (int k = 0; k < 2; k++) {
                    double fazKiyi = (tsunamiFazi * 0.55 + idx * 0.27 + k * 0.5) % 1.0;
                    double mesafe = (26.0 - fazKiyi * 20.0) * s;
                    double kcx = bx - Math.cos(gelisAci) * mesafe;
                    double kcy = by - Math.sin(gelisAci) * mesafe;
                    double alfa = 1.0 - fazKiyi;
                    Path2D kirilma = kiyiKirilmaDalgasiYolu(kcx, kcy, gelisAci, 20.0 * s);

                    g2.setColor(new Color(56, 189, 248, (int) Math.round(180 * alfa)));
                    g2.setStroke(new BasicStroke((float) (3.2 * cizgiOlcek), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.draw(kirilma);

                    g2.setColor(new Color(240, 249, 255, (int) Math.round(215 * alfa)));
                    g2.setStroke(new BasicStroke((float) (1.5 * cizgiOlcek), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.draw(kirilma);
                }

                // Ilce bazli su baskini rozeti
                double yerelDalga = tsunami.kiyiDalgaYuksekligi(kiyi);
                String etiket = String.format("SU BASKINI • %.1f m", yerelDalga);
                g2.setFont(new Font("Segoe UI", Font.BOLD, 9));
                int tw = g2.getFontMetrics().stringWidth(etiket);
                int rx = bx - tw / 2 - 5;
                int extraY = hasarRozetliBolgeler.contains(kiyi.getId()) ? 15 : 0;
                DepremTatbikatiServisi.AktifTatbikat aktifDeprem =
                        baglam.getDepremTatbikatiServisi().getAktifTatbikat();
                if (aktifDeprem != null && aktifDeprem.plan().merkezUssu().getId() == kiyi.getId()) {
                    extraY = Math.max(extraY, 17);
                }
                int ry = by + 31 + extraY;
                g2.setColor(new Color(8, 100, 130, 234));
                g2.fillRoundRect(rx, ry, tw + 10, 14, 6, 6);
                g2.setColor(new Color(56, 189, 248, 225));
                g2.setStroke(new BasicStroke(1.0f));
                g2.drawRoundRect(rx, ry, tw + 10, 14, 6, 6);
                g2.setColor(Color.WHITE);
                g2.drawString(etiket, rx + 5, ry + 10);
            }

            // 3) Tsunami kaynak merkezi isaretcisi
            cizTsunamiMerkezi(g2, kx, ky,
                    String.format("TSUNAMİ MERKEZİ • %.1f m", dalgaMetre),
                    String.format("%d Kıyı İlçesi Etki Altında", hedefKiyilar.size()),
                    new Color(14, 116, 144, 240), new Color(56, 189, 248));
        } else if (yaklasan != null) {
            // Deprem sonrasi yaklasan tsunami on-uyari dalga cephesi
            double oran = Math.max(0.06, Math.min(0.95, 1.0 - yaklasan.kalanSn() / Math.max(1.0, yaklasan.toplamSn())));
            for (int k = 0; k < 2; k++) {
                double f = Math.max(0.05, oran - k * 0.14);
                double r = (18.0 * s) + f * maxMenzilPx;
                Path2D onCephe = sinusDalgaYolu(kx, ky, r, acilar[0], acilar[1], 2.5 * s, k * 1.1);
                g2.setColor(new Color(56, 189, 248, k == 0 ? 210 : 135));
                g2.setStroke(new BasicStroke((float) ((k == 0 ? 3.5 : 2.2) * cizgiOlcek), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(onCephe);
                g2.setColor(new Color(240, 249, 255, k == 0 ? 190 : 110));
                g2.setStroke(new BasicStroke(1.4f));
                g2.draw(onCephe);
            }
            cizTsunamiMerkezi(g2, kx, ky,
                    String.format("TSUNAMİ GELİYOR • ~%d sn (%.1f m)", (int) Math.ceil(yaklasan.kalanSn()), dalgaMetre),
                    String.format("%d Kıyı Tehdit Altında", hedefKiyilar.size()),
                    new Color(180, 83, 9, 238), new Color(251, 191, 36));
        }
    }

    private double[] hesaplaKiyiAciAraligi(double kx, double ky, List<Bolge> kiyilar) {
        if (kiyilar == null || kiyilar.isEmpty()) {
            return new double[]{-Math.PI + 0.18, -0.18};
        }
        double minA = Double.POSITIVE_INFINITY;
        double maxA = Double.NEGATIVE_INFINITY;
        for (Bolge kiyi : kiyilar) {
            double a = Math.atan2(ty(kiyi.getY()) - ky, tx(kiyi.getX()) - kx);
            if (a > Math.PI * 0.5) a -= Math.PI * 2.0;
            if (a < minA) minA = a;
            if (a > maxA) maxA = a;
        }
        minA -= 0.24;
        maxA += 0.24;
        if (maxA - minA < 1.30) {
            double orta = (minA + maxA) / 2.0;
            minA = orta - 0.65;
            maxA = orta + 0.65;
        }
        minA = Math.max(-Math.PI + 0.06, minA);
        maxA = Math.min(0.14, maxA);
        if (maxA <= minA) {
            return new double[]{-Math.PI + 0.18, -0.18};
        }
        return new double[]{minA, maxA};
    }

    private double enUzakKiyiMesafesiPx(double kx, double ky, List<Bolge> kiyilar) {
        double maxD = 0.0;
        for (Bolge kiyi : kiyilar) {
            double d = Math.hypot(tx(kiyi.getX()) - kx, ty(kiyi.getY()) - ky);
            if (d > maxD) maxD = d;
        }
        return maxD;
    }

    private Path2D sinusDalgaYolu(double kx, double ky, double r, double minAci, double maxAci,
                                  double genlik, double fazOfset) {
        Path2D yol = new Path2D.Double();
        int adim = 44;
        for (int i = 0; i <= adim; i++) {
            double aci = minAci + (maxAci - minAci) * (i / (double) adim);
            double titresim = Math.sin(i * 0.85 + tsunamiFazi * 4.2 + fazOfset) * genlik;
            double rr = Math.max(4.0, r + titresim);
            double px = kx + Math.cos(aci) * rr;
            double py = ky + Math.sin(aci) * rr;
            if (i == 0) yol.moveTo(px, py);
            else yol.lineTo(px, py);
        }
        return yol;
    }

    private Path2D kiyiKirilmaDalgasiYolu(double cx, double cy, double gelisAci, double yarimGenislik) {
        double dikX = -Math.sin(gelisAci);
        double dikY = Math.cos(gelisAci);
        double ileriX = Math.cos(gelisAci);
        double ileriY = Math.sin(gelisAci);
        Path2D yol = new Path2D.Double();
        int adim = 14;
        for (int i = 0; i <= adim; i++) {
            double t = -1.0 + 2.0 * (i / (double) adim);
            double egri = (1.0 - t * t) * (yarimGenislik * 0.38) + Math.sin(t * 4.0 + tsunamiFazi * 5.0) * 1.4;
            double px = cx + dikX * (t * yarimGenislik) + ileriX * egri;
            double py = cy + dikY * (t * yarimGenislik) + ileriY * egri;
            if (i == 0) yol.moveTo(px, py);
            else yol.lineTo(px, py);
        }
        return yol;
    }

    private void cizTsunamiMerkezi(Graphics2D g2, int kx, int ky, String ustEtiket, String altEtiket,
                                   Color arkaRenk, Color vurguRenk) {
        double nabiz = (Math.sin(tsunamiFazi * 3.0) + 1.0) / 2.0;
        double r1 = 15 + nabiz * 7;
        double r2 = 23 + nabiz * 10;
        g2.setColor(new Color(vurguRenk.getRed(), vurguRenk.getGreen(), vurguRenk.getBlue(), 210));
        g2.setStroke(new BasicStroke(2.0f));
        g2.draw(new Ellipse2D.Double(kx - r1, ky - r1, r1 * 2, r1 * 2));
        g2.setColor(new Color(vurguRenk.getRed(), vurguRenk.getGreen(), vurguRenk.getBlue(), 110));
        g2.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                6f, new float[]{4f, 4f}, akisFazi % 8f));
        g2.draw(new Ellipse2D.Double(kx - r2, ky - r2, r2 * 2, r2 * 2));

        // Orta ikon dairesi + stilize dalga sembolu
        g2.setColor(arkaRenk);
        g2.fillOval(kx - 11, ky - 11, 22, 22);
        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke(1.4f));
        g2.drawOval(kx - 11, ky - 11, 22, 22);
        cizMiniDalgaSimgesi(g2, kx - 6, ky - 2, 12, Color.WHITE);

        g2.setFont(new Font("Segoe UI", Font.BOLD, 10));
        FontMetrics fmUst = g2.getFontMetrics();
        int twUst = fmUst.stringWidth(ustEtiket);

        g2.setFont(new Font("Segoe UI", Font.PLAIN, 9));
        FontMetrics fmAlt = g2.getFontMetrics();
        int twAlt = fmAlt.stringWidth(altEtiket);

        int kutuW = Math.max(twUst, twAlt) + 16;
        int kutuH = 29;
        int ex = Math.max(8, Math.min(getWidth() - sagKenarBosluk - kutuW - 8, kx - kutuW / 2));
        int ey = Math.min(getHeight() - kutuH - altKenarBosluk - (lejantAcik ? 98 : 42), ky + 16);

        g2.setColor(arkaRenk);
        g2.fillRoundRect(ex, ey, kutuW, kutuH, 8, 8);
        g2.setColor(vurguRenk);
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawRoundRect(ex, ey, kutuW, kutuH, 8, 8);

        g2.setFont(new Font("Segoe UI", Font.BOLD, 10));
        g2.setColor(Color.WHITE);
        g2.drawString(ustEtiket, ex + (kutuW - twUst) / 2, ey + 12);

        g2.setFont(new Font("Segoe UI", Font.PLAIN, 9));
        g2.setColor(new Color(224, 242, 254));
        g2.drawString(altEtiket, ex + (kutuW - twAlt) / 2, ey + 24);
    }

    private void cizMiniDalgaSimgesi(Graphics2D g2, int x, int y, int w, Color renk) {
        Path2D dalga = new Path2D.Double();
        dalga.moveTo(x, y + 3);
        dalga.curveTo(x + w * 0.25, y - 3, x + w * 0.45, y + 6, x + w * 0.68, y + 1);
        dalga.curveTo(x + w * 0.82, y - 2, x + w * 0.92, y + 2, x + w, y + 3);
        g2.setColor(renk);
        g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(dalga);

        Path2D altDalga = new Path2D.Double();
        altDalga.moveTo(x + 1, y + 6);
        altDalga.curveTo(x + w * 0.30, y + 2, x + w * 0.55, y + 8, x + w - 1, y + 5);
        g2.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(altDalga);
    }

    /** Deprem merkez ussu etrafinda es merkezli Agir / Yuksek / Hafif hasar halkalarini cizer. */
    private void cizDepremHasarBolgeleri(Graphics2D g2, DepremTatbikatiServisi.AktifTatbikat tatbikat) {
        DepremTatbikatiServisi.DepremPlani plan = tatbikat.plan();
        int cx = tx(plan.merkezUssu().getX());
        int cy = ty(plan.merkezUssu().getY());
        double s = olcek();
        boolean koyu = koyuTemaMi();

        // Hafif transparan dolgular: alt katmanlari camurlastirmadan etki alanini belirgin tutar
        cizHasarBolgesiHalkasi(g2, cx, cy, plan.hafifYaricapPx() * s,
                new Color(234, 179, 8, koyu ? 14 : 18), new Color(202, 138, 4, 155));
        cizHasarBolgesiHalkasi(g2, cx, cy, plan.yuksekYaricapPx() * s,
                new Color(249, 115, 22, koyu ? 20 : 24), new Color(234, 88, 12, 185));
        cizHasarBolgesiHalkasi(g2, cx, cy, plan.agirYaricapPx() * s,
                new Color(239, 68, 68, koyu ? 26 : 30), new Color(220, 38, 38, 215));
    }

    private void cizHasarBolgesiHalkasi(Graphics2D g2, int cx, int cy, double r, Color dolgu, Color kenar) {
        if (r < 6) return;
        Ellipse2D daire = new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2);
        g2.setColor(dolgu);
        g2.fill(daire);
        g2.setColor(kenar);
        g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                10f, new float[]{6f, 5f}, 0f));
        g2.draw(daire);
    }

    /** Merkez ussunden yayilan P/S sok dalgalari, artci halkasi ve merkez ussu isaretcisi. */
    private void cizSokDalgalariVeMerkezUssu(Graphics2D g2, DepremTatbikatiServisi.AktifTatbikat tatbikat) {
        DepremTatbikatiServisi.DepremPlani plan = tatbikat.plan();
        int cx = tx(plan.merkezUssu().getX());
        int cy = ty(plan.merkezUssu().getY());
        long gecenMs = System.currentTimeMillis() - tatbikat.baslangicMs();

        if (gecenMs >= 0 && gecenMs < 5000) {
            double pOran = gecenMs / 3200.0;
            if (pOran <= 1.0) {
                double pR = pOran * Math.max(getWidth(), getHeight()) * 0.72;
                int pAlpha = (int) ((1.0 - pOran) * 195);
                g2.setColor(new Color(56, 189, 248, Math.max(0, pAlpha)));
                g2.setStroke(new BasicStroke(2.6f));
                g2.draw(new Ellipse2D.Double(cx - pR, cy - pR, pR * 2, pR * 2));
            }
            double sOran = gecenMs / 4600.0;
            if (sOran <= 1.0) {
                double sR = sOran * Math.max(getWidth(), getHeight()) * 0.65;
                int sAlpha = (int) ((1.0 - sOran) * 235);
                g2.setColor(new Color(239, 68, 68, Math.max(0, sAlpha)));
                g2.setStroke(new BasicStroke(4.0f));
                g2.draw(new Ellipse2D.Double(cx - sR, cy - sR, sR * 2, sR * 2));
            }
        }

        double nabiz = (Math.sin(nabizFazi * 1.4) + 1.0) / 2.0;
        double r = 18 + nabiz * 8;
        g2.setColor(new Color(239, 68, 68, 215));
        g2.setStroke(new BasicStroke(2.2f));
        g2.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        g2.drawLine(cx - 24, cy, cx - 12, cy);
        g2.drawLine(cx + 12, cy, cx + 24, cy);
        g2.drawLine(cx, cy - 24, cx, cy - 12);
        g2.drawLine(cx, cy + 12, cx, cy + 24);

        String etiket = String.format("MERKEZ ÜSSÜ • Mw %.1f", plan.buyukluk());
        g2.setFont(new Font("Segoe UI", Font.BOLD, 10));
        int tw = g2.getFontMetrics().stringWidth(etiket);
        int ex = cx - tw / 2 - 6;
        int ey = cy + 30;
        g2.setColor(new Color(185, 28, 28, 235));
        g2.fillRoundRect(ex, ey, tw + 12, 17, 8, 8);
        g2.setColor(Color.WHITE);
        g2.drawString(etiket, ex + 6, ey + 12);

        if (tatbikat.sonArtciMs() > 0 && tatbikat.artciMerkez() != null) {
            long artciMs = System.currentTimeMillis() - tatbikat.sonArtciMs();
            if (artciMs >= 0 && artciMs < 3800) {
                int ax = tx(tatbikat.artciMerkez().getX());
                int ay = ty(tatbikat.artciMerkez().getY());
                double oran = artciMs / 3800.0;
                double aR = 16 + oran * Math.max(getWidth(), getHeight()) * 0.38;
                int aAlpha = (int) ((1.0 - oran) * 215);
                g2.setColor(new Color(251, 146, 60, Math.max(0, aAlpha)));
                g2.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                        8f, new float[]{8f, 6f}, 0f));
                g2.draw(new Ellipse2D.Double(ax - aR, ay - aR, aR * 2, aR * 2));
            }
        }
    }

    private Path2D avrupaPoligonu() {
        Path2D avrupa = new Path2D.Double();
        avrupa.moveTo(fx(-60), fy(44));
        avrupa.curveTo(fx(120), fy(26), fx(315), fy(34), fx(478), fy(26));
        avrupa.curveTo(fx(508), fy(28), fx(516), fy(68), fx(512), fy(118));
        avrupa.curveTo(fx(506), fy(168), fx(516), fy(216), fx(506), fy(250));
        avrupa.curveTo(fx(492), fy(286), fx(468), fy(312), fx(444), fy(316));
        avrupa.curveTo(fx(415), fy(316), fx(388), fy(296), fx(372), fy(304));
        avrupa.curveTo(fx(368), fy(316), fx(406), fy(328), fx(442), fy(338));
        avrupa.curveTo(fx(452), fy(354), fx(420), fy(386), fx(366), fy(396));
        avrupa.curveTo(fx(304), fy(408), fx(268), fy(438), fx(214), fy(434));
        avrupa.curveTo(fx(155), fy(430), fx(115), fy(396), fx(52), fy(394));
        avrupa.curveTo(fx(8), fy(392), fx(-28), fy(376), fx(-60), fy(368));
        avrupa.closePath();
        return avrupa;
    }

    private Path2D anadoluPoligonu() {
        Path2D anadolu = new Path2D.Double();
        anadolu.moveTo(fx(544), fy(28));
        anadolu.curveTo(fx(690), fy(18), fx(880), fy(26), fx(1080), fy(42));
        anadolu.lineTo(fx(1080), fy(610));
        anadolu.curveTo(fx(1000), fy(595), fx(942), fy(578), fx(892), fy(542));
        anadolu.curveTo(fx(842), fy(506), fx(782), fy(482), fx(725), fy(462));
        anadolu.curveTo(fx(664), fy(442), fx(602), fy(444), fx(570), fy(414));
        anadolu.curveTo(fx(544), fy(386), fx(548), fy(336), fx(544), fy(286));
        anadolu.curveTo(fx(542), fy(232), fx(556), fy(175), fx(550), fy(118));
        anadolu.curveTo(fx(546), fy(72), fx(536), fy(42), fx(544), fy(28));
        anadolu.closePath();
        return anadolu;
    }

    /** Uydu / Radar / Aydinlik kiyi seridi, batimetri, orman ortusu ve sokak dokusu. */
    private void cizDenizVeIstanbulKiyilari(Graphics2D g2) {
        // 1) Deniz zemini
        GradientPaint deniz = switch (haritaModu) {
            case UYDU -> new GradientPaint(0, 0, new Color(5, 19, 34), 0, getHeight(), new Color(10, 34, 58));
            case RADAR -> new GradientPaint(0, 0, new Color(6, 14, 24), 0, getHeight(), new Color(10, 22, 36));
            case AYDINLIK -> new GradientPaint(0, 0, new Color(212, 231, 247), 0, getHeight(), new Color(229, 241, 251));
        };
        g2.setPaint(deniz);
        g2.fillRect(0, 0, getWidth(), getHeight());

        // 2) Avrupa ve Anadolu Yakasi poligonlari
        Path2D avrupa = avrupaPoligonu();
        Path2D anadolu = anadoluPoligonu();

        // Sahil kenari sig deniz batimetrisi (Uydu ve Aydinlik harita)
        if (haritaModu == HaritaModu.UYDU) {
            g2.setStroke(new BasicStroke((float) (18.0 * Math.min(2.0, zoom)), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(new Color(14, 72, 92, 75));
            g2.draw(avrupa);
            g2.draw(anadolu);

            g2.setStroke(new BasicStroke((float) (8.0 * Math.min(2.0, zoom)), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(new Color(24, 108, 122, 95));
            g2.draw(avrupa);
            g2.draw(anadolu);
        } else if (haritaModu == HaritaModu.AYDINLIK) {
            g2.setStroke(new BasicStroke((float) (14.0 * Math.min(2.0, zoom)), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(new Color(187, 217, 242, 115));
            g2.draw(avrupa);
            g2.draw(anadolu);
        }

        // Kara dolgusu
        GradientPaint kara = switch (haritaModu) {
            case UYDU -> new GradientPaint(0, 0, new Color(24, 38, 31), 0, getHeight(), new Color(33, 41, 39));
            case RADAR -> new GradientPaint(0, 0, new Color(18, 28, 42), 0, getHeight(), new Color(14, 21, 33));
            case AYDINLIK -> new GradientPaint(0, 0, new Color(250, 251, 253), 0, getHeight(), new Color(241, 245, 249));
        };
        g2.setPaint(kara);
        g2.fill(avrupa);
        g2.fill(anadolu);

        // Kara icerisinde orman ortusu, kentsel doku ve zoom'da sokak izgarasi
        if (haritaModu == HaritaModu.UYDU || haritaModu == HaritaModu.AYDINLIK) {
            Shape eskiKlip = g2.getClip();
            Area karaAlani = new Area(avrupa);
            karaAlani.add(new Area(anadolu));
            g2.clip(karaAlani);

            // Kuzey orman kusagi ve gercek Istanbul ormanlari
            cizIstanbulOrmanlari(g2);

            // Ilcelerin altinda kentsel yerlesim yogunlugu
            double s = olcek();
            boolean uydu = (haritaModu == HaritaModu.UYDU);
            for (Bolge b : bolgeler) {
                float r = (float) ((44 + Math.min(28, b.getNufus() / 32000.0)) * s);
                int cx = tx(b.getX());
                int cy = ty(b.getY());
                RadialGradientPaint kent = new RadialGradientPaint(
                        new Point2D.Float(cx, cy), Math.max(12f, r),
                        new float[]{0f, 0.65f, 1f},
                        uydu
                                ? new Color[]{new Color(52, 58, 66, 145), new Color(41, 47, 52, 70), new Color(33, 41, 39, 0)}
                                : new Color[]{new Color(226, 232, 240, 140), new Color(226, 232, 240, 55), new Color(241, 245, 249, 0)});
                g2.setPaint(kent);
                g2.fill(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
            }

            // Yakınlastirilinca sokak / cadde izgarasi gorunsun (zoom >= 1.35)
            if (zoom >= 1.35) {
                float alfa = (float) Math.min(1.0, (zoom - 1.35) / 1.1);
                g2.setColor(uydu
                        ? new Color(94, 108, 122, Math.round(45 + alfa * 55))
                        : new Color(203, 213, 225, Math.round(70 + alfa * 85)));
                g2.setStroke(new BasicStroke(0.9f));
                for (Bolge b : bolgeler) {
                    int gx = b.getX();
                    int gy = b.getY();
                    for (int k = -45; k <= 45; k += 15) {
                        g2.drawLine(tx(gx - 50), ty(gy + k), tx(gx + 50), ty(gy + k));
                        g2.drawLine(tx(gx + k), ty(gy - 42), tx(gx + k), ty(gy + 42));
                    }
                }
            }

            g2.setClip(eskiKlip);
        } else {
            Shape eskiKlip = g2.getClip();
            Area karaAlani = new Area(avrupa);
            karaAlani.add(new Area(anadolu));
            g2.clip(karaAlani);
            cizIstanbulOrmanlari(g2);
            g2.setClip(eskiKlip);
        }

        // Kiyi konturu
        Color kiyiDis = switch (haritaModu) {
            case UYDU -> new Color(56, 189, 248, 45);
            case RADAR -> new Color(20, 184, 166, 48);
            case AYDINLIK -> new Color(96, 165, 250, 55);
        };
        Color kiyiIc = switch (haritaModu) {
            case UYDU -> new Color(110, 196, 204, 145);
            case RADAR -> new Color(20, 184, 166, 135);
            case AYDINLIK -> new Color(147, 197, 253, 190);
        };
        g2.setStroke(new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(kiyiDis);
        g2.draw(avrupa);
        g2.draw(anadolu);

        g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(kiyiIc);
        g2.draw(avrupa);
        g2.draw(anadolu);

        // 4) Prens Adalari
        double[][] adalar = {
                {662, 486, 11, 7}, {688, 500, 12, 8}, {718, 512, 16, 9}, {754, 526, 20, 11}
        };
        double zOlc = Math.max(0.8, Math.min(2.6, zoom));
        for (double[] a : adalar) {
            double aw = a[2] * zOlc;
            double ah = a[3] * zOlc;
            Ellipse2D ada = new Ellipse2D.Double(fx(a[0]) - aw / 2, fy(a[1]) - ah / 2, aw, ah);
            g2.setPaint(kara);
            g2.fill(ada);
            g2.setColor(kiyiIc);
            g2.setStroke(new BasicStroke(1.1f));
            g2.draw(ada);
        }

        // 5) Cografi etiketler
        g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
        g2.setColor(switch (haritaModu) {
            case UYDU -> new Color(148, 168, 160, 180);
            case RADAR -> new Color(75, 115, 130);
            case AYDINLIK -> new Color(148, 163, 184);
        });
        g2.drawString("AVRUPA YAKASI", tx(34), ty(76));
        g2.drawString("ANADOLU YAKASI", tx(760), ty(76));

        g2.setFont(new Font("Segoe UI", Font.ITALIC, 11));
        g2.setColor(koyuTemaMi() ? new Color(82, 148, 188, 180) : new Color(86, 144, 196));
        g2.drawString("Karadeniz", tx(240), ty(22));
        g2.drawString("Marmara Denizi", tx(360), ty(505));
        g2.setFont(new Font("Segoe UI", Font.ITALIC, 10));
        g2.drawString("Adalar", tx(698), ty(542));
    }

    /** Istanbul'un 6 gercek orman kusagini yesil ortu, minyatur cam agaclari ve isim etiketiyle cizer. */
    private void cizIstanbulOrmanlari(Graphics2D g2) {
        cizOrmanDokusu(g2, 245, 78, 180, 75);
        cizOrmanDokusu(g2, 425, 92, 130, 82);
        cizOrmanDokusu(g2, 650, 95, 220, 95);
        cizOrmanDokusu(g2, 845, 210, 210, 125);
        cizOrmanDokusu(g2, 835, 385, 135, 85);

        double s = olcek();
        boolean aydinlik = (haritaModu == HaritaModu.AYDINLIK);
        boolean radar = (haritaModu == HaritaModu.RADAR);
        for (IstanbulOrmani orman : IstanbulOrmani.values()) {
            int ox = tx(orman.getHaritaX());
            int oy = ty(orman.getHaritaY());
            double rw = orman.getYaricapX() * s;
            double rh = orman.getYaricapY() * s;

            g2.setColor(aydinlik
                    ? new Color(187, 232, 190, 165)
                    : (radar ? new Color(20, 83, 45, 95) : new Color(22, 92, 54, 155)));
            g2.fill(new Ellipse2D.Double(ox - rw, oy - rh, rw * 2, rh * 2));
            g2.setColor(aydinlik
                    ? new Color(34, 197, 94, 110)
                    : new Color(52, 211, 153, radar ? 75 : 95));
            g2.setStroke(new BasicStroke(1.0f));
            g2.draw(new Ellipse2D.Double(ox - rw, oy - rh, rw * 2, rh * 2));

            int agacSay = 11;
            int seed = orman.ordinal() * 37 + 13;
            for (int k = 0; k < agacSay; k++) {
                double a = (2.0 * Math.PI * k / agacSay) + ((seed + k) % 5) * 0.17;
                double d = 0.25 + ((seed + k * 7) % 10) * 0.062;
                int ax = (int) Math.round(ox + Math.cos(a) * rw * 0.74 * d);
                int ay = (int) Math.round(oy + Math.sin(a) * rh * 0.72 * d);
                cizCamAgaci(g2, ax, ay, Math.max(4.5, 5.5 * Math.min(1.6, zoom)), aydinlik);
            }

            if (zoom >= 0.85) {
                g2.setFont(new Font("Segoe UI", Font.ITALIC | Font.BOLD, 9));
                String ad = orman.getAd();
                int tw = g2.getFontMetrics().stringWidth(ad);
                g2.setColor(aydinlik ? new Color(21, 128, 61, 215) : new Color(110, 231, 183, 210));
                g2.drawString(ad, ox - tw / 2, (int) Math.round(oy + rh + 10));
            }
        }
    }

    private void cizCamAgaci(Graphics2D g2, int cx, int cy, double boyut, boolean aydinlik) {
        double y = boyut * 1.15;
        double x = boyut * 0.72;
        Path2D cam = new Path2D.Double();
        cam.moveTo(cx, cy - y);
        cam.lineTo(cx + x, cy + y * 0.35);
        cam.lineTo(cx - x, cy + y * 0.35);
        cam.closePath();
        g2.setColor(aydinlik ? new Color(22, 101, 52, 220) : new Color(20, 83, 45, 235));
        g2.fill(cam);
        g2.setColor(aydinlik ? new Color(34, 197, 94, 210) : new Color(52, 211, 153, 185));
        g2.draw(cam);
    }

    /** Aktif orman yanginlarini canli alev, ruzgara egilen duman ve sebep etiketiyle cizer. */
    private void cizOrmanYanginlari(Graphics2D g2) {
        double s = olcek();
        List<SimulasyonServisi.AktifGorev> gorevler = baglam.getSimulasyonServisi().getAktifGorevler();
        for (DepremTatbikatiServisi.AktifOrmanYangini yangin : baglam.getDepremTatbikatiServisi().getAktifOrmanYanginlari()) {
            IstanbulOrmani orman = yangin.orman();
            int ox = tx(orman.getHaritaX());
            int oy = ty(orman.getHaritaY());

            // Ucak veya arazöz müdahale ediyorsa alev siddeti su bosalttikca azalir
            double toplamIlerleme = 0;
            int mudahaleSay = 0;
            for (SimulasyonServisi.AktifGorev g : gorevler) {
                if (g.getOlay() != null && g.getOlay().getId() == yangin.olayId()
                        && g.getFaz() == SimulasyonServisi.Faz.MUDAHALE) {
                    toplamIlerleme += g.ilerleme();
                    mudahaleSay++;
                }
            }
            double sondurme = mudahaleSay > 0 ? Math.min(0.70, (toplamIlerleme / mudahaleSay) * 0.70) : 0.0;
            double siddet = 1.0 - sondurme;

            double ruzgarOlc = 1.0 + Math.min(0.45, yangin.ruzgarKmSa() / 120.0);
            float pariltiR = (float) (Math.max(24.0, (34.0 * ruzgarOlc * siddet) * s));
            RadialGradientPaint isi = new RadialGradientPaint(
                    new Point2D.Float(ox, oy), pariltiR,
                    new float[]{0f, 0.45f, 1f},
                    new Color[]{
                            new Color(249, 115, 22, (int) (175 * siddet)),
                            new Color(220, 38, 38, (int) (95 * siddet)),
                            new Color(220, 38, 38, 0)
                    });
            g2.setPaint(isi);
            g2.fill(new Ellipse2D.Double(ox - pariltiR, oy - pariltiR, pariltiR * 2, pariltiR * 2));

            // Kesikli ates cephesi halkasi
            double cepheRx = orman.getYaricapX() * 0.72 * s * ruzgarOlc * (0.65 + 0.35 * siddet);
            double cepheRy = orman.getYaricapY() * 0.76 * s * (0.65 + 0.35 * siddet);
            g2.setColor(new Color(251, 146, 60, (int) (215 * siddet)));
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                    8f, new float[]{6f, 4f}, akisFazi % 10f));
            g2.draw(new Ellipse2D.Double(ox - cepheRx, oy - cepheRy, cepheRx * 2, cepheRy * 2));

            // Yukselen duman bulutlari (ruzgar yonune dogru kayar)
            for (int d = 0; d < 5; d++) {
                double faz = (nabizFazi * 0.28 + d / 5.0) % 1.0;
                double dx = ox + faz * 26.0 * s + Math.sin(nabizFazi * 1.6 + d) * 4.0 * s;
                double dy = oy - 6.0 * s - faz * 28.0 * s;
                double dr = (5.0 + faz * 10.0) * s * (0.55 + 0.45 * siddet);
                int alpha = (int) Math.max(10, (1.0 - faz) * 115 * siddet);
                g2.setColor(new Color(148, 163, 184, alpha));
                g2.fill(new Ellipse2D.Double(dx - dr, dy - dr, dr * 2, dr * 2));
            }

            // Cok katmanli titresen alev dilleri
            int alevSay = 8;
            for (int f = 0; f < alevSay; f++) {
                double aci = (2.0 * Math.PI * f / alevSay) + 0.3;
                double mes = (f == 0 ? 0.0 : 0.48) * cepheRx;
                double fxAlev = ox + Math.cos(aci) * mes;
                double fyAlev = oy + Math.sin(aci) * (f == 0 ? 0.0 : cepheRy * 0.48);
                double titreme = 0.80 + 0.28 * Math.sin(nabizFazi * 4.2 + f * 1.4);
                double ah = (9.5 + (f == 0 ? 3.5 : 0.0)) * s * titreme * (0.45 + 0.55 * siddet);
                double aw = ah * 0.52;
                cizAlevDili(g2, fxAlev, fyAlev, aw, ah, siddet);
            }

            String etiket = String.format("YANGIN • %s (%s)", orman.getAd(), kisaSebepEtiketi(yangin.sebep()));
            g2.setFont(new Font("Segoe UI", Font.BOLD, 9));
            int tw = g2.getFontMetrics().stringWidth(etiket);
            int rx = ox - tw / 2 - 5;
            int ry = (int) Math.round(oy + orman.getYaricapY() * s + 13);
            g2.setColor(new Color(153, 27, 27, 232));
            g2.fillRoundRect(rx, ry, tw + 10, 14, 6, 6);
            g2.setColor(new Color(251, 146, 60, 220));
            g2.setStroke(new BasicStroke(1f));
            g2.drawRoundRect(rx, ry, tw + 10, 14, 6, 6);
            g2.setColor(Color.WHITE);
            g2.drawString(etiket, rx + 5, ry + 10);
        }
    }

    private void cizAlevDili(Graphics2D g2, double cx, double tabanY, double w, double h, double siddet) {
        Path2D dis = new Path2D.Double();
        dis.moveTo(cx, tabanY - h);
        dis.curveTo(cx + w, tabanY - h * 0.35, cx + w * 0.85, tabanY, cx, tabanY + h * 0.14);
        dis.curveTo(cx - w * 0.85, tabanY, cx - w, tabanY - h * 0.35, cx, tabanY - h);
        dis.closePath();
        g2.setColor(new Color(239, 68, 68, (int) (225 * (0.4 + 0.6 * siddet))));
        g2.fill(dis);

        Path2D orta = new Path2D.Double();
        orta.moveTo(cx, tabanY - h * 0.72);
        orta.curveTo(cx + w * 0.62, tabanY - h * 0.22, cx + w * 0.55, tabanY, cx, tabanY + h * 0.08);
        orta.curveTo(cx - w * 0.55, tabanY, cx - w * 0.62, tabanY - h * 0.22, cx, tabanY - h * 0.72);
        orta.closePath();
        g2.setColor(new Color(249, 115, 22, 235));
        g2.fill(orta);

        g2.setColor(new Color(254, 240, 138, 235));
        g2.fill(new Ellipse2D.Double(cx - w * 0.25, tabanY - h * 0.34, w * 0.50, h * 0.34));
    }

    private String kisaSebepEtiketi(afet112.model.YanginSebebi sebep) {
        return switch (sebep) {
            case KUNDAKLAMA -> "Kundaklama";
            case MANGAL_PIKNIK -> "Mangal";
            case CAM_SISE -> "Cam Şişe";
            case ANIZ_SIGARA -> "İzmarit";
            case YILDIRIM -> "Yıldırım";
        };
    }

    private void cizOrmanDokusu(Graphics2D g2, double hx, double hy, double rx, double ry) {
        int cx = tx(hx);
        int cy = ty(hy);
        float w = (float) (rx * olcek());
        float h = (float) (ry * olcek());
        boolean aydinlik = (haritaModu == HaritaModu.AYDINLIK);
        RadialGradientPaint orman = new RadialGradientPaint(
                new Point2D.Float(cx, cy), Math.max(16f, w * 0.6f),
                new float[]{0f, 0.7f, 1f},
                aydinlik
                        ? new Color[]{new Color(209, 234, 206, 155), new Color(220, 238, 217, 90), new Color(241, 245, 249, 0)}
                        : new Color[]{new Color(22, 62, 42, 175), new Color(24, 52, 38, 110), new Color(24, 38, 31, 0)});
        g2.setPaint(orman);
        g2.fill(new Ellipse2D.Float(cx - w / 2f, cy - h / 2f, w, h));
    }

    private void cizBogazGemileriVeKbrn(Graphics2D g2) {
        double[][] bogazHatti = {
                {528, 36}, {528, 118}, {528, 180}, {526, 240}, {518, 295}, {504, 352}, {512, 435}
        };
        List<DepremTatbikatiServisi.AktifBogazKazasi> kazalar =
                baglam.getDepremTatbikatiServisi().getAktifBogazKazalari();
        boolean trafikDurdu = !kazalar.isEmpty();

        // Bogaz deniz trafigi (4 gemi: kaza aninda tum trafik sabitlenir)
        double f = trafikDurdu ? 0.34 : gemiTrafikFazi;
        double[] konumOranlari = {0.16, 0.44, 0.72, 0.88};
        for (int idx = 0; idx < konumOranlari.length; idx++) {
            boolean kuzey = (idx % 2 == 0);
            double u = kuzey
                    ? ((1.0 - f + konumOranlari[idx]) % 1.0)
                    : ((f + konumOranlari[idx]) % 1.0);
            double[] pt = noktaYoluUzerinde(List.of(bogazHatti), u);
            int gx = tx(pt[0] + (kuzey ? 4.5 : -4.5));
            int gy = ty(pt[1]);

            g2.setColor(trafikDurdu ? new Color(248, 113, 113, 190)
                    : (koyuTemaMi() ? new Color(148, 163, 184, 175) : new Color(71, 85, 105, 185)));
            Path2D gemi = new Path2D.Double();
            double yon = kuzey ? -1.0 : 1.0;
            gemi.moveTo(gx, gy + yon * 6.5);
            gemi.lineTo(gx + 3.2, gy - yon * 2.0);
            gemi.lineTo(gx + 2.6, gy - yon * 6.0);
            gemi.lineTo(gx - 2.6, gy - yon * 6.0);
            gemi.lineTo(gx - 3.2, gy - yon * 2.0);
            gemi.closePath();
            g2.fill(gemi);

            if (!trafikDurdu) {
                g2.setColor(new Color(186, 230, 253, 120));
                g2.setStroke(new BasicStroke(1.0f));
                g2.drawLine(gx, gy - (int) (yon * 7), gx, gy - (int) (yon * 13));
            }
        }

        // Aktif Bogaz gemi carpismasi & KBRN sizinti/bariyer animasyonu
        for (DepremTatbikatiServisi.AktifBogazKazasi k : kazalar) {
            int kx = tx(k.nokta().getX());
            int ky = ty(k.nokta().getY());
            double nabiz = (Math.sin(nabizFazi * 2.0) + 1.0) / 2.0;

            // Petrol / kimyasal yayilim lekesi
            double rx = 24.0 + nabiz * 7.0;
            double ry = 16.0 + nabiz * 4.5;
            Color lekeIc = k.madde() == DepremTatbikatiServisi.KbrnMaddesi.HAM_PETROL
                    ? new Color(15, 23, 42, 200)
                    : new Color(132, 204, 22, 145);
            Color lekeDis = k.madde() == DepremTatbikatiServisi.KbrnMaddesi.HAM_PETROL
                    ? new Color(120, 53, 15, 140)
                    : new Color(250, 204, 21, 110);
            g2.setPaint(new RadialGradientPaint(new Point2D.Float(kx, ky), (float) rx,
                    new float[]{0f, 0.7f, 1f}, new Color[]{lekeIc, lekeDis, new Color(0, 0, 0, 0)}));
            g2.fill(new Ellipse2D.Double(kx - rx, ky - ry, rx * 2, ry * 2));

            // Toksik gaz / duman konisi
            g2.setColor(new Color(217, 249, 157, 72));
            g2.fill(new Arc2D.Double(kx - 42, ky - 42, 84, 84, -20 + Math.sin(nabizFazi) * 12, 55, Arc2D.PIE));

            // Turuncu yuzen KBRN deniz bariyeri (kesikli halka)
            g2.setColor(Tema.TURUNCU);
            g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                    6f, new float[]{6f, 4f}, akisFazi % 10f));
            g2.draw(new Ellipse2D.Double(kx - 28, ky - 20, 56, 40));

            // Carpisan iki tanker ikonu
            g2.setColor(Tema.KIRMIZI);
            g2.fillRoundRect(kx - 10, ky - 4, 11, 5, 2, 2);
            g2.setColor(Tema.ASIT_SARI);
            g2.fillRoundRect(kx - 1, ky - 2, 11, 5, 2, 2);

            String kbrnEtiket = "KBRN • " + k.madde().name().replace('_', ' ');
            g2.setFont(new Font("Segoe UI", Font.BOLD, 9));
            int kw = g2.getFontMetrics().stringWidth(kbrnEtiket);
            g2.setColor(new Color(15, 23, 42, 228));
            g2.fillRoundRect(kx - (kw + 10) / 2, ky - 34, kw + 10, 15, 6, 6);
            g2.setColor(Tema.ASIT_SARI);
            g2.drawString(kbrnEtiket, kx - kw / 2, ky - 23);
        }
    }

    private void cizAltyapiKatmani(Graphics2D g2) {
        if (baglam.getAltyapiServisi() == null) return;
        for (Bolge b : bolgeler) {
            AltyapiDurumu d = baglam.getAltyapiServisi().durumGetir(b.getId());
            if (!d.herhangiArizaVarMi() && !d.isDogalgazVanasiKapali()) continue;

            int bx = tx(b.getX());
            int by = ty(b.getY());
            double nabiz = (Math.sin(nabizFazi * 2.5) + 1.0) / 2.0;

            if (d.isDogalgazKacagi() && !d.isDogalgazVanasiKapali()) {
                double r = 24.0 + nabiz * 6.0;
                g2.setColor(new Color(239, 68, 68, 175));
                g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                        5f, new float[]{4f, 4f}, 0f));
                g2.draw(new Ellipse2D.Double(bx - r, by - r, r * 2, r * 2));
            }

            List<String> rozetler = new ArrayList<>();
            if (d.isElektrikKesik()) rozetler.add("ELK");
            if (d.isGsmAriza()) rozetler.add("GSM");
            if (d.isDogalgazKacagi()) {
                rozetler.add(d.isDogalgazVanasiKapali() ? "VANA KAPALI" : "GAZ KAÇAĞI");
            }
            if (rozetler.isEmpty()) continue;

            String metin = String.join(" • ", rozetler);
            g2.setFont(new Font("Segoe UI", Font.BOLD, 8));
            int mw = g2.getFontMetrics().stringWidth(metin);
            int px = bx - (mw + 10) / 2;
            int py = by - 36;
            boolean acikGaz = d.isDogalgazKacagi() && !d.isDogalgazVanasiKapali();
            g2.setColor(acikGaz ? new Color(153, 27, 27, 232) : new Color(120, 53, 15, 224));
            g2.fillRoundRect(px, py, mw + 10, 14, 6, 6);
            g2.setColor(acikGaz ? new Color(254, 202, 202) : Tema.KEHRIBAR);
            g2.drawRoundRect(px, py, mw + 10, 14, 6, 6);
            g2.setColor(Color.WHITE);
            g2.drawString(metin, px + 5, py + 10);
        }
    }

    private void cizIhaTaramalari(Graphics2D g2) {
        List<DepremTatbikatiServisi.AktifIhaTaramasi> taramalar =
                baglam.getDepremTatbikatiServisi().getAktifIhaTaramalari();
        if (taramalar.isEmpty()) return;

        for (DepremTatbikatiServisi.AktifIhaTaramasi t : taramalar) {
            int cx = tx(t.x());
            int cy = ty(t.y());
            double koniR = 54.0 * Math.max(0.75, Math.min(1.6, olcek()));
            double aciDeg = (Math.toDegrees(radarAci * 1.4)) % 360.0;

            // FLIR termal tarama konisi
            g2.setColor(new Color(103, 232, 249, 44));
            g2.fill(new Arc2D.Double(cx - koniR, cy - koniR, koniR * 2, koniR * 2, aciDeg, 48.0, Arc2D.PIE));
            g2.setColor(new Color(103, 232, 249, 130));
            g2.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                    4f, new float[]{4f, 4f}, 0f));
            g2.draw(new Ellipse2D.Double(cx - koniR * 0.65, cy - koniR * 0.65, koniR * 1.3, koniR * 1.3));

            // Tespit edilen canli isi sinyalleri
            for (int k = 0; k < t.isiImzaSayisi(); k++) {
                double ia = (k * 2.1) + 0.4;
                double ir = 14.0 + (k % 3) * 11.0;
                int ix = cx + (int) Math.round(Math.cos(ia) * ir);
                int iy = cy + (int) Math.round(Math.sin(ia) * ir * 0.72);
                double p = 3.2 + ((Math.sin(nabizFazi * 3.0 + k) + 1.0) * 1.5);
                g2.setColor(new Color(251, 146, 60, 210));
                g2.fill(new Ellipse2D.Double(ix - p, iy - p, p * 2, p * 2));
                g2.setColor(Tema.SARI);
                g2.fill(new Ellipse2D.Double(ix - 1.5, iy - 1.5, 3, 3));
            }

            // Orbiting IHA ikonu
            double ihaOrbit = nabizFazi * 1.6;
            int ux = cx + (int) Math.round(Math.cos(ihaOrbit) * 26);
            int uy = cy + (int) Math.round(Math.sin(ihaOrbit) * 18);
            g2.setColor(Tema.BUZ_SIYAN);
            g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawLine(ux - 8, uy, ux + 8, uy);
            g2.drawLine(ux, uy - 5, ux, uy + 6);

            g2.setFont(new Font("Segoe UI", Font.BOLD, 8));
            String flirTxt = "FLIR • " + t.isiImzaSayisi() + " ısı";
            int fw = g2.getFontMetrics().stringWidth(flirTxt);
            g2.setColor(new Color(8, 47, 73, 224));
            g2.fillRoundRect(ux + 8, uy - 12, fw + 8, 13, 5, 5);
            g2.setColor(Tema.BUZ_SIYAN);
            g2.drawString(flirTxt, ux + 12, uy - 2);
        }
    }

    private void cizRadarIzgarasi(Graphics2D g2) {
        g2.setColor(new Color(20, 184, 166, 16));
        g2.setStroke(new BasicStroke(1f));
        for (int x = 0; x < getWidth(); x += 52) g2.drawLine(x, 0, x, getHeight());
        for (int y = 0; y < getHeight(); y += 52) g2.drawLine(0, y, getWidth(), y);

        // 360 derece donen taktik radar tarama konisi ve mesafe halkalari
        double rcx = fx(515);
        double rcy = fy(295);
        double maxR = Math.max(getWidth(), getHeight()) * 0.62;
        g2.setStroke(new BasicStroke(1.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                6f, new float[]{4f, 6f}, 0f));
        for (int i = 1; i <= 4; i++) {
            double r = (maxR / 4.0) * i;
            g2.setColor(new Color(20, 184, 166, 36));
            g2.draw(new Ellipse2D.Double(rcx - r, rcy - r, r * 2, r * 2));
        }

        double derece = Math.toDegrees(radarAci) % 360.0;
        for (int k = 0; k < 6; k++) {
            int alfa = 28 - k * 4;
            g2.setColor(new Color(45, 212, 191, Math.max(4, alfa)));
            g2.fill(new Arc2D.Double(rcx - maxR, rcy - maxR, maxR * 2, maxR * 2,
                    derece + k * 7.0, 8.0, Arc2D.PIE));
        }
        double radOn = Math.toRadians(-derece);
        g2.setColor(new Color(94, 234, 212, 155));
        g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Line2D.Double(rcx, rcy, rcx + Math.cos(radOn) * maxR, rcy + Math.sin(radOn) * maxR));
    }

    private void cizUyduKoordinatIzgarasi(Graphics2D g2) {
        g2.setColor(new Color(148, 163, 184, 18));
        g2.setStroke(new BasicStroke(0.8f));
        for (int hx = 100; hx <= 900; hx += 200) {
            int sx = tx(hx);
            g2.drawLine(sx, 0, sx, getHeight());
        }
        for (int hy = 100; hy <= 500; hy += 150) {
            int sy = ty(hy);
            g2.drawLine(0, sy, getWidth(), sy);
        }
        g2.setFont(new Font("Consolas", Font.PLAIN, 9));
        g2.setColor(new Color(148, 163, 184, 95));
        g2.drawString("41°08'N", 8, ty(100) - 3);
        g2.drawString("41°00'N", 8, ty(250) - 3);
        g2.drawString("40°52'N", 8, ty(400) - 3);
        int koordAltY = getHeight() - Math.max(24, altKenarBosluk + (lejantAcik ? 74 : 20));
        g2.drawString("28°45'E", tx(100) + 4, koordAltY);
        g2.drawString("29°00'E", tx(500) + 4, koordAltY);
        g2.drawString("29°15'E", tx(900) + 4, koordAltY);
    }

    private void cizIsiHaritasi(Graphics2D g2) {
        if (bolgeOlaySayilari.isEmpty()) return;
        int max = bolgeOlaySayilari.values().stream().mapToInt(Integer::intValue).max().orElse(1);
        if (max <= 0) return;

        for (Bolge b : bolgeler) {
            int sayi = bolgeOlaySayilari.getOrDefault(b.getId(), 0);
            if (sayi <= 0) continue;
            float oran = Math.min(1f, sayi / (float) max);
            float yaricap = (34f + oran * 56f) * (float) Math.max(0.7, olcek());
            int cx = tx(b.getX());
            int cy = ty(b.getY());

            Color merkezRenk = oran >= 0.65f
                    ? new Color(239, 68, 68, 150)
                    : (oran >= 0.35f ? new Color(249, 115, 22, 135) : new Color(250, 204, 21, 115));
            Color ortaRenk = new Color(merkezRenk.getRed(), merkezRenk.getGreen(), merkezRenk.getBlue(), 55);
            Color disRenk = new Color(merkezRenk.getRed(), merkezRenk.getGreen(), merkezRenk.getBlue(), 0);

            RadialGradientPaint paint = new RadialGradientPaint(
                    new Point2D.Float(cx, cy), yaricap,
                    new float[]{0f, 0.55f, 1f},
                    new Color[]{merkezRenk, ortaRenk, disRenk});
            g2.setPaint(paint);
            g2.fill(new Ellipse2D.Float(cx - yaricap, cy - yaricap, yaricap * 2, yaricap * 2));
        }
    }

    private void cizBaglantilar(Graphics2D g2) {
        RotaHesaplayici rh = baglam.getRotaHesaplayici();
        boolean koyu = koyuTemaMi();
        Stroke normalYol = new BasicStroke(2.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        Stroke hoverYol = new BasicStroke(4.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        Stroke kopruYol = new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                10f, new float[]{6f, 5f}, 0f);
        Stroke kapaliYol = new BasicStroke(2.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                10f, new float[]{5f, 5f}, 0f);
        Stroke yogunYol = new BasicStroke(3.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                10f, new float[]{7f, 5f}, akisFazi % 12f);

        for (BolgeBaglantisi b : baglantilar) {
            int x1 = tx(b.bolge1().getX()), y1 = ty(b.bolge1().getY());
            int x2 = tx(b.bolge2().getX()), y2 = ty(b.bolge2().getY());
            boolean kapali = rh.yolKapaliMi(b);
            boolean yogun = rh.yolYogunMu(b);
            boolean uzerinde = (b == uzerindekiYol);

            if (kapali) {
                g2.setColor(new Color(239, 68, 68, uzerinde ? 255 : 215));
                g2.setStroke(uzerinde ? hoverYol : kapaliYol);
            } else if (uzerinde) {
                g2.setColor(koyu ? Tema.TEAL : Tema.MAVI);
                g2.setStroke(hoverYol);
            } else if (yogun) {
                g2.setColor(new Color(245, 158, 11, 215));
                g2.setStroke(yogunYol);
            } else if (b.denizGecisiMi()) {
                g2.setColor(koyu ? new Color(56, 189, 248, 190) : new Color(37, 99, 235, 175));
                g2.setStroke(kopruYol);
            } else {
                g2.setColor(haritaModu == HaritaModu.UYDU
                        ? new Color(148, 163, 184, 155)
                        : (koyu ? new Color(71, 95, 128, 175) : new Color(148, 163, 184, 165)));
                g2.setStroke(normalYol);
            }
            g2.drawLine(x1, y1, x2, y2);

            int mx = (x1 + x2) / 2;
            int my = (y1 + y2) / 2;
            double uzunlukPx = Math.hypot(x2 - x1, y2 - y1);

            if (kapali) {
                g2.setColor(Tema.KIRMIZI);
                g2.fillOval(mx - 8, my - 8, 16, 16);
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(mx - 4, my - 4, mx + 4, my + 4);
                g2.drawLine(mx + 4, my - 4, mx - 4, my + 4);
            } else if (uzerinde || (zoom >= 1.35 ? uzunlukPx >= 52 : uzunlukPx >= 72)) {
                String etiket = uzerinde && b.aciklama() != null && !b.aciklama().isBlank()
                        ? b.aciklama() + " (" + String.format("%.0f km", b.mesafeKm()) + ")"
                        : String.format("%.0f km", b.mesafeKm());
                g2.setFont(new Font("Segoe UI", uzerinde ? Font.BOLD : Font.PLAIN, 9));
                FontMetrics fm = g2.getFontMetrics();
                int tw = fm.stringWidth(etiket);
                g2.setColor(uzerinde
                        ? (koyu ? Tema.TEAL_BUTON : Tema.MAVI)
                        : (koyu ? new Color(13, 17, 23, 195) : new Color(255, 255, 255, 200)));
                g2.fillRoundRect(mx - tw / 2 - 4, my - 8, tw + 8, 14, 7, 7);
                g2.setColor(uzerinde
                        ? Color.WHITE
                        : (koyu ? new Color(148, 163, 184) : new Color(71, 85, 105)));
                g2.drawString(etiket, mx - tw / 2, my + 2);
            }
        }
    }

    /** Uydu modunda minyatur 3D ev/apartmanlar ve tum modlarda hasarli/yikik bina simgeleri. */
    private void cizBinalarVeHasarlar(Graphics2D g2) {
        double olc = Math.max(0.75, Math.min(2.1, Math.pow(zoom, 0.72)));
        boolean evleriCiz = (haritaModu == HaritaModu.UYDU) || zoom >= 1.25;

        // 1) Saglam minyatur ev/apartman yerlesimi
        if (evleriCiz) {
            for (Bolge b : bolgeler) {
                for (YerlesimDuzeni.BinaSlot slot : YerlesimDuzeni.binaSlotlari(b)) {
                    if (slotHasarliMi(slot)) continue;
                    int sx = tx(slot.x());
                    int sy = ty(slot.y());
                    int bw = Math.max(4, (int) Math.round(slot.genislik() * olc));
                    int bh = Math.max(4, (int) Math.round(slot.yukseklik() * olc));
                    cizSaglamEv(g2, sx, sy, bw, bh, slot.apartman());
                }
            }
        }

        // 2) Deprem / hasarli & yikik bina katmani (her zoomda gorunur)
        double nabiz = (Math.sin(nabizFazi * 1.35) + 1.0) / 2.0;
        for (HasarliBina hb : hasarliBinalar) {
            int bx = tx(hb.getHaritaX());
            int by = ty(hb.getHaritaY());
            boolean uzerinde = (hb == uzerindekiBina);
            BinaHasarDurumu durum = hb.getDurum();
            Color renk = Tema.binaHasarRengi(durum);

            int bw = Math.max(8, (int) Math.round(9 * olc)) + (uzerinde ? 2 : 0);
            int bh = Math.max(8, (int) Math.round(8 * olc)) + (uzerinde ? 2 : 0);

            if (durum == BinaHasarDurumu.YIKIK) {
                double hr = (bw * 0.95) + nabiz * 6.5;
                g2.setColor(new Color(239, 68, 68, (int) ((1.0 - nabiz) * 185 + 35)));
                g2.setStroke(new BasicStroke(1.8f));
                g2.draw(new Ellipse2D.Double(bx - hr, by - hr, hr * 2, hr * 2));

                // Yikik bina silueti + enkaz tabani
                g2.setColor(new Color(69, 10, 10, 225));
                g2.fillRoundRect(bx - bw / 2 - 2, by - bh / 2 + 1, bw + 4, bh, 3, 3);
                Path2D enkaz = new Path2D.Double();
                enkaz.moveTo(bx - bw / 2.0 - 1, by + bh / 2.0);
                enkaz.lineTo(bx - bw / 4.0, by - bh / 3.0);
                enkaz.lineTo(bx, by);
                enkaz.lineTo(bx + bw / 4.0, by - bh / 2.0);
                enkaz.lineTo(bx + bw / 2.0 + 1, by + bh / 2.0);
                enkaz.closePath();
                g2.setColor(renk);
                g2.fill(enkaz);
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(1.3f));
                g2.draw(enkaz);
                g2.drawLine(bx - 3, by - 3, bx + 3, by + 3);
                g2.drawLine(bx + 3, by - 3, bx - 3, by + 3);
            } else {
                if (uzerinde || durum == BinaHasarDurumu.AGIR_HASARLI) {
                    g2.setColor(new Color(renk.getRed(), renk.getGreen(), renk.getBlue(), uzerinde ? 140 : 75));
                    g2.fillOval(bx - bw, by - bh, bw * 2, bh * 2);
                }
                // Cati + govde
                g2.setColor(new Color(0, 0, 0, 120));
                g2.fillRect(bx - bw / 2 + 1, by - bh / 2 + 2, bw, bh);
                g2.setColor(renk);
                g2.fillRoundRect(bx - bw / 2, by - bh / 2, bw, bh, 3, 3);
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(uzerinde ? 1.8f : 1.1f));
                g2.drawRoundRect(bx - bw / 2, by - bh / 2, bw, bh, 3, 3);

                if (durum == BinaHasarDurumu.AGIR_HASARLI) {
                    // Catlak cizgisi
                    g2.setColor(Tema.LACIVERT_KOYU);
                    g2.setStroke(new BasicStroke(1.4f));
                    g2.drawLine(bx - bw / 4, by - bh / 3, bx + bw / 4, by + bh / 3);
                }
            }

            // Yakinlastirinca yikik/agir hasarli binalarin adini goster
            if (zoom >= 1.75 && (durum == BinaHasarDurumu.YIKIK || durum == BinaHasarDurumu.AGIR_HASARLI || uzerinde)) {
                String ad = hb.getBinaAdi();
                g2.setFont(new Font("Segoe UI", Font.BOLD, 9));
                int tw = g2.getFontMetrics().stringWidth(ad);
                g2.setColor(new Color(13, 17, 23, 215));
                g2.fillRoundRect(bx - tw / 2 - 4, by + bh / 2 + 3, tw + 8, 13, 5, 5);
                g2.setColor(renk);
                g2.drawString(ad, bx - tw / 2, by + bh / 2 + 13);
            }
        }
    }

    private boolean slotHasarliMi(YerlesimDuzeni.BinaSlot slot) {
        for (HasarliBina hb : hasarliBinalar) {
            if (Math.hypot(hb.getHaritaX() - slot.x(), hb.getHaritaY() - slot.y()) < 2.2) {
                return true;
            }
        }
        return false;
    }

    private void cizSaglamEv(Graphics2D g2, int cx, int cy, int w, int h, boolean apartman) {
        int x = cx - w / 2;
        int y = cy - h / 2;
        boolean koyu = koyuTemaMi();

        // Golge
        g2.setColor(new Color(0, 0, 0, koyu ? 105 : 40));
        g2.fillRect(x + 1, y + 2, w, h);

        if (apartman) {
            // Apartman blok catisi
            g2.setColor(koyu ? new Color(76, 92, 108, 220) : new Color(148, 163, 184, 210));
            g2.fillRect(x, y, w, h);
            g2.setColor(koyu ? new Color(115, 135, 152, 200) : new Color(100, 116, 139, 190));
            g2.setStroke(new BasicStroke(0.8f));
            g2.drawRect(x, y, w, h);
            if (w >= 7) {
                g2.setColor(koyu ? new Color(52, 66, 80) : new Color(190, 202, 216));
                g2.fillRect(x + 2, y + 2, Math.max(2, w - 4), Math.max(2, h - 4));
            }
        } else {
            // Kiremit catili kucuk ev
            g2.setColor(koyu ? new Color(138, 78, 58, 225) : new Color(185, 112, 86, 220));
            g2.fillRect(x, y, w, h);
            g2.setColor(koyu ? new Color(176, 104, 78, 220) : new Color(148, 82, 58));
            g2.drawLine(x, cy, x + w, cy);
        }

        // Yakinlastirinca isikli pencere noktalari
        if (zoom >= 1.60 && w >= 6) {
            g2.setColor(new Color(253, 224, 71, 185));
            g2.fillRect(x + 1, y + h - 2, 1, 1);
            g2.fillRect(x + w - 2, y + h - 2, 1, 1);
        }
    }

    private void cizAktifRotalar(Graphics2D g2) {
        Stroke glowCizgi = new BasicStroke(8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        Stroke anaCizgi = new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        Stroke vurguluCizgi = new BasicStroke(4.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        Stroke akisCizgi = new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                10f, new float[]{6f, 10f}, Math.max(0f, 16f - (akisFazi % 16f)));
        Stroke donusCizgi = new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                8f, new float[]{4f, 6f}, 0f);
        Stroke havaKoridorCizgi = new BasicStroke(2.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                10f, new float[]{10f, 6f}, Math.max(0f, 16f - (akisFazi % 16f)));
        Stroke denizKoridorCizgi = new BasicStroke(3.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                10f, new float[]{8f, 6f}, Math.max(0f, 14f - (akisFazi % 14f)));
        boolean koyu = koyuTemaMi();

        for (SimulasyonServisi.AktifGorev g : baglam.getSimulasyonServisi().getAktifGorevler()) {
            if (g.isYolBekliyor() || g.getFaz() == SimulasyonServisi.Faz.MUDAHALE
                    || g.getFaz() == SimulasyonServisi.Faz.YOL_ACMA) continue;
            List<double[]> noktalar = gorevYoluNoktalari(g);
            if (noktalar.size() < 2) continue;

            boolean takipEdilen = (takipEdilenEkipId != null && g.getEkip().getId() == takipEdilenEkipId);
            boolean baskaTakip = (takipEdilenEkipId != null && !takipEdilen);
            boolean vurgulu = takipEdilen || (vurgulananOlayId != null && g.getOlay() != null && vurgulananOlayId == g.getOlay().getId());
            boolean digeriSecili = baskaTakip || (vurgulananOlayId != null && !vurgulu);
            boolean suIkmali = (g.getFaz() == SimulasyonServisi.Faz.SU_IKMALI);
            boolean havaAraci = g.getEkip().havaAraciMi();
            boolean denizAraci = g.getEkip().denizAraciMi();
            boolean bagimsiz = havaAraci || denizAraci;
            Color c = suIkmali ? Tema.CAMGOBEGI
                    : ((g.getFaz() == SimulasyonServisi.Faz.HASTANE_NAKLI && !bagimsiz)
                    ? Tema.TURKUAZ
                    : Tema.ekipTuruRengi(g.getEkip().getTur()));

            if ((koyu || vurgulu) && !digeriSecili && g.getFaz() != SimulasyonServisi.Faz.DONUS) {
                g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), vurgulu ? 120 : 60));
                g2.setStroke(glowCizgi);
                cizNoktaYolParcalari(g2, noktalar);
            }

            int alpha = digeriSecili ? 45 : (g.getFaz() == SimulasyonServisi.Faz.DONUS ? 120 : 235);
            g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha));
            if (havaAraci || suIkmali) {
                g2.setStroke(g.getFaz() == SimulasyonServisi.Faz.DONUS ? donusCizgi : havaKoridorCizgi);
            } else if (denizAraci) {
                g2.setStroke(g.getFaz() == SimulasyonServisi.Faz.DONUS ? donusCizgi : denizKoridorCizgi);
            } else {
                g2.setStroke(g.getFaz() == SimulasyonServisi.Faz.DONUS
                        ? donusCizgi
                        : (vurgulu ? vurguluCizgi : anaCizgi));
            }
            cizNoktaYolParcalari(g2, noktalar);

            if (!digeriSecili && !bagimsiz && g.getFaz() != SimulasyonServisi.Faz.DONUS) {
                g2.setColor(new Color(255, 255, 255, 175));
                g2.setStroke(akisCizgi);
                cizNoktaYolParcalari(g2, noktalar);
            }
        }
    }

    private double[] olayKonumu(Olay o) {
        if (o != null && o.getTur() == OlayTuru.ORMAN_YANGINI) {
            Optional<DepremTatbikatiServisi.AktifOrmanYangini> oy =
                    baglam.getDepremTatbikatiServisi().olayIcinOrmanYangini(o.getId());
            if (oy.isPresent()) {
                return new double[]{oy.get().orman().getHaritaX(), oy.get().orman().getHaritaY()};
            }
            IstanbulOrmani enYakin = IstanbulOrmani.enYakinOrman(o.getBolge());
            return new double[]{enYakin.getHaritaX(), enYakin.getHaritaY()};
        }
        if (o != null && o.getTur() == OlayTuru.KBRN_DENIZ_KAZASI) {
            for (DepremTatbikatiServisi.AktifBogazKazasi k : baglam.getDepremTatbikatiServisi().getAktifBogazKazalari()) {
                if (k.olayId() == o.getId()) {
                    return new double[]{k.nokta().getX(), k.nokta().getY()};
                }
            }
            return new double[]{
                    DepremTatbikatiServisi.BogazKazaNoktasi.ORTAKOY_KURUCESME.getX(),
                    DepremTatbikatiServisi.BogazKazaNoktasi.ORTAKOY_KURUCESME.getY()
            };
        }
        return new double[]{o.getBolge().getX(), o.getBolge().getY()};
    }

    private String olayGrupAnahtari(Olay o) {
        if (o != null && o.getTur() == OlayTuru.ORMAN_YANGINI) {
            Optional<DepremTatbikatiServisi.AktifOrmanYangini> oy =
                    baglam.getDepremTatbikatiServisi().olayIcinOrmanYangini(o.getId());
            IstanbulOrmani orman = oy.isPresent()
                    ? oy.get().orman()
                    : IstanbulOrmani.enYakinOrman(o.getBolge());
            return "ORMAN_" + orman.ordinal();
        }
        if (o != null && o.getTur() == OlayTuru.KBRN_DENIZ_KAZASI) {
            return "BOGAZ_KBRN_" + o.getId();
        }
        return "BOLGE_" + o.getBolge().getId();
    }

    private List<double[]> gorevYoluNoktalari(SimulasyonServisi.AktifGorev g) {
        if (g.getFaz() == SimulasyonServisi.Faz.SU_IKMALI && g.getOlay() != null) {
            double[] ormanPt = g.getOrmanMerkezi() != null ? g.getOrmanMerkezi() : olayKonumu(g.getOlay());
            double[] ikmalPt = g.getIkmalNoktasi() != null
                    ? g.getIkmalNoktasi()
                    : (ormanPt[1] < 260.0
                    ? new double[]{ormanPt[0], 24.0}
                    : new double[]{Math.min(840.0, ormanPt[0] - 55.0), 512.0});
            return List.of(ormanPt, ikmalPt);
        }
        Rota rota = g.getAktifRota();
        List<double[]> noktalar = new ArrayList<>();
        if (rota != null && rota.yol() != null) {
            for (Bolge b : rota.yol()) {
                noktalar.add(new double[]{b.getX(), b.getY()});
            }
        }
        if (g.getOlay() != null && (g.getOlay().getTur() == OlayTuru.ORMAN_YANGINI
                || g.getOlay().getTur() == OlayTuru.KBRN_DENIZ_KAZASI) && !noktalar.isEmpty()) {
            double[] hedefPt = olayKonumu(g.getOlay());
            if (g.getEkip().karayolundanBagimsizMi()) {
                if (g.getFaz() == SimulasyonServisi.Faz.GIDIS) {
                    noktalar.set(noktalar.size() - 1, hedefPt);
                    if (noktalar.size() == 1) noktalar.add(hedefPt);
                } else if (g.getFaz() == SimulasyonServisi.Faz.DONUS) {
                    noktalar.set(0, hedefPt);
                    if (noktalar.size() == 1) noktalar.add(hedefPt);
                }
            } else {
                if (g.getFaz() == SimulasyonServisi.Faz.GIDIS) {
                    noktalar.add(hedefPt);
                } else if (g.getFaz() == SimulasyonServisi.Faz.HASTANE_NAKLI
                        || g.getFaz() == SimulasyonServisi.Faz.DONUS) {
                    noktalar.add(0, hedefPt);
                }
            }
        }
        return noktalar;
    }

    private void cizNoktaYolParcalari(Graphics2D g2, List<double[]> noktalar) {
        for (int i = 0; i < noktalar.size() - 1; i++) {
            double[] a = noktalar.get(i);
            double[] b = noktalar.get(i + 1);
            g2.drawLine(tx(a[0]), ty(a[1]), tx(b[0]), ty(b[1]));
        }
    }

    private static double[] noktaYoluUzerinde(List<double[]> yol, double oran) {
        if (yol.isEmpty()) return new double[]{0, 0};
        if (yol.size() == 1) return yol.get(0);
        double toplam = 0;
        double[] parcalar = new double[yol.size() - 1];
        for (int i = 0; i < parcalar.length; i++) {
            parcalar[i] = Math.hypot(yol.get(i + 1)[0] - yol.get(i)[0], yol.get(i + 1)[1] - yol.get(i)[1]);
            toplam += parcalar[i];
        }
        double hedef = Math.max(0.0, Math.min(1.0, oran)) * toplam;
        for (int i = 0; i < parcalar.length; i++) {
            if (hedef <= parcalar[i] || i == parcalar.length - 1) {
                double t = parcalar[i] <= 0.0001 ? 1.0 : Math.min(1.0, hedef / parcalar[i]);
                double[] a = yol.get(i);
                double[] b = yol.get(i + 1);
                return new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t};
            }
            hedef -= parcalar[i];
        }
        return yol.get(yol.size() - 1);
    }

    private double[] gorevHaritaKonumu(SimulasyonServisi.AktifGorev g, int siraIndex) {
        if (g.isYolBekliyor() && g.getBeklemeBolgesi() != null) {
            return new double[]{g.getBeklemeBolgesi().getX(), g.getBeklemeBolgesi().getY()};
        }
        if (g.getFaz() == SimulasyonServisi.Faz.SU_IKMALI && g.getOlay() != null) {
            double[] ormanPt = g.getOrmanMerkezi() != null ? g.getOrmanMerkezi() : olayKonumu(g.getOlay());
            double[] ikmalPt = g.getIkmalNoktasi() != null
                    ? g.getIkmalNoktasi()
                    : (ormanPt[1] < 260.0
                    ? new double[]{ormanPt[0], 24.0}
                    : new double[]{Math.min(840.0, ormanPt[0] - 55.0), 512.0});
            double p = g.ilerleme();
            if (p <= 0.42) {
                double t = p / 0.42;
                return new double[]{ormanPt[0] + (ikmalPt[0] - ormanPt[0]) * t,
                        ormanPt[1] + (ikmalPt[1] - ormanPt[1]) * t};
            }
            if (p <= 0.62) {
                return new double[]{ikmalPt[0], ikmalPt[1]};
            }
            double t = (p - 0.62) / 0.38;
            return new double[]{ikmalPt[0] + (ormanPt[0] - ikmalPt[0]) * t,
                    ikmalPt[1] + (ormanPt[1] - ikmalPt[1]) * t};
        }
        if (g.getOlay() != null && (g.getOlay().getTur() == OlayTuru.ORMAN_YANGINI
                || g.getOlay().getTur() == OlayTuru.KBRN_DENIZ_KAZASI)) {
            if (g.getFaz() == SimulasyonServisi.Faz.MUDAHALE) {
                double[] hedefPt = olayKonumu(g.getOlay());
                if (g.getEkip().getTur() == EkipTuru.YANGIN_UCAGI) {
                    double orbit = nabizFazi * 2.1 + siraIndex * 2.4;
                    return new double[]{hedefPt[0] + Math.cos(orbit) * 28.0, hedefPt[1] + Math.sin(orbit) * 16.0};
                }
                boolean disCevre = (g.getEkip().getTur() == EkipTuru.POLIS
                        || g.getEkip().getTur() == EkipTuru.AMBULANS);
                double rx = disCevre ? 34.0 : 23.0;
                double ry = disCevre ? 21.0 : 14.0;
                double aci = (disCevre ? -0.55 : 0.75) + (siraIndex % 6) * 1.05;
                return new double[]{hedefPt[0] + Math.cos(aci) * rx, hedefPt[1] + Math.sin(aci) * ry};
            }
            List<double[]> noktalar = gorevYoluNoktalari(g);
            if (!noktalar.isEmpty()) {
                return noktaYoluUzerinde(noktalar, g.ilerleme());
            }
        }
        double[] k = g.konum();
        if (g.getFaz() == SimulasyonServisi.Faz.MUDAHALE) {
            double dx = (((siraIndex % 3) - 1) * 16.0) / Math.max(0.25, olcek());
            double dy = 14.0 / Math.max(0.25, olcek());
            return new double[]{k[0] + dx, k[1] + dy};
        }
        return k;
    }

    private void cizTestRotasi(Graphics2D g2) {
        if (testRotasi == null || testRotasi.yol().isEmpty()) return;
        List<Bolge> yol = testRotasi.yol();
        Color altin = new Color(250, 204, 21);

        if (yol.size() >= 2) {
            g2.setColor(new Color(250, 204, 21, 95));
            g2.setStroke(new BasicStroke(10f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            cizYolParcalari(g2, yol);

            g2.setColor(altin);
            g2.setStroke(new BasicStroke(4.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            cizYolParcalari(g2, yol);
        }

        cizUcIsaretci(g2, yol.get(0), "A", altin);
        cizUcIsaretci(g2, yol.get(yol.size() - 1), "B", new Color(34, 197, 94));
    }

    private void cizUcIsaretci(Graphics2D g2, Bolge b, String harf, Color renk) {
        int cx = tx(b.getX()) - 16;
        int cy = ty(b.getY()) - 14;
        g2.setColor(renk);
        g2.fillOval(cx - 9, cy - 9, 18, 18);
        g2.setColor(Tema.LACIVERT_KOYU);
        g2.setStroke(new BasicStroke(1.6f));
        g2.drawOval(cx - 9, cy - 9, 18, 18);
        g2.setFont(new Font("Segoe UI", Font.BOLD, 10));
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(harf, cx - fm.stringWidth(harf) / 2, cy + fm.getAscent() / 2 - 1);
    }

    private void cizYolParcalari(Graphics2D g2, List<Bolge> yol) {
        for (int i = 0; i < yol.size() - 1; i++) {
            Bolge a = yol.get(i);
            Bolge b = yol.get(i + 1);
            g2.drawLine(tx(a.getX()), ty(a.getY()), tx(b.getX()), ty(b.getY()));
        }
    }

    private void cizBolgeler(Graphics2D g2) {
        boolean koyu = koyuTemaMi();
        Map<Integer, Integer> musaitSayisi = new HashMap<>();
        for (Ekip e : tumEkipler) {
            if (e.musaitMi()) {
                musaitSayisi.merge(e.getKonumBolge().getId(), 1, Integer::sum);
            }
        }
        Map<Integer, Integer> yikikSayisi = new HashMap<>();
        Map<Integer, Integer> agirSayisi = new HashMap<>();
        for (HasarliBina hb : hasarliBinalar) {
            if (hb.getBolge() == null || !hb.getDurum().aktifHasarMi()) continue;
            if (hb.getDurum() == BinaHasarDurumu.YIKIK) {
                yikikSayisi.merge(hb.getBolge().getId(), 1, Integer::sum);
            } else if (hb.getDurum() == BinaHasarDurumu.AGIR_HASARLI) {
                agirSayisi.merge(hb.getBolge().getId(), 1, Integer::sum);
            }
        }

        for (Bolge b : bolgeler) {
            int cx = tx(b.getX());
            int cy = ty(b.getY());
            boolean uzerinde = (b == uzerindekiBolge);
            int r = uzerinde ? 12 : 10;

            if (uzerinde) {
                g2.setColor(new Color(20, 184, 166, 95));
                g2.fillOval(cx - 18, cy - 18, 36, 36);
            }

            g2.setColor(new Color(0, 0, 0, koyu ? 105 : 35));
            g2.fillOval(cx - r + 1, cy - r + 2, r * 2, r * 2);

            g2.setColor(koyu ? new Color(13, 17, 23) : Color.WHITE);
            g2.fillOval(cx - r, cy - r, r * 2, r * 2);
            g2.setColor(uzerinde
                    ? Tema.TEAL
                    : (koyu ? new Color(148, 163, 184) : new Color(71, 85, 105)));
            g2.setStroke(new BasicStroke(uzerinde ? 2.5f : 1.9f));
            g2.drawOval(cx - r, cy - r, r * 2, r * 2);

            int musait = musaitSayisi.getOrDefault(b.getId(), 0);
            if (musait > 0) {
                g2.setColor(koyu ? new Color(74, 222, 128) : Tema.YESIL);
                g2.setFont(new Font("Segoe UI", Font.BOLD, 10));
                FontMetrics fm = g2.getFontMetrics();
                String s = String.valueOf(musait);
                g2.drawString(s, cx - fm.stringWidth(s) / 2, cy + fm.getAscent() / 2 - 1);
            }

            g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
            FontMetrics fm = g2.getFontMetrics();
            int tw = fm.stringWidth(b.getAd());
            g2.setColor(koyu ? new Color(13, 17, 23, 220) : new Color(255, 255, 255, 225));
            g2.fillRoundRect(cx - tw / 2 - 5, cy + r + 3, tw + 10, 16, 7, 7);
            g2.setColor(koyu ? new Color(241, 245, 249) : new Color(15, 23, 42));
            g2.drawString(b.getAd(), cx - tw / 2, cy + r + 14);

            // Genel gorunumde ilce bina hasar ozet hapi
            int yikik = yikikSayisi.getOrDefault(b.getId(), 0);
            int agir = agirSayisi.getOrDefault(b.getId(), 0);
            if (zoom < 1.85 && (yikik > 0 || agir > 0)) {
                String hasarMetin = yikik > 0 ? (yikik + " Yıkık") : (agir + " Ağır");
                Color hasarRenk = yikik > 0 ? Tema.KIRMIZI : Tema.TURUNCU;
                g2.setFont(new Font("Segoe UI", Font.BOLD, 9));
                int hw = g2.getFontMetrics().stringWidth(hasarMetin);
                int hx = cx - hw / 2 - 4;
                int hy = cy + r + 21;
                g2.setColor(new Color(hasarRenk.getRed(), hasarRenk.getGreen(), hasarRenk.getBlue(), 220));
                g2.fillRoundRect(hx, hy, hw + 8, 13, 6, 6);
                g2.setColor(Color.WHITE);
                g2.drawString(hasarMetin, hx + 4, hy + 10);
            }
        }
    }

    private void cizHastaneler(Graphics2D g2) {
        Map<Integer, Integer> sayac = new HashMap<>();
        for (Hastane h : hastaneler) {
            int sira = sayac.merge(h.getBolge().getId(), 1, Integer::sum) - 1;
            int hx = tx(h.getBolge().getX()) + 16 + sira * 15;
            int hy = ty(h.getBolge().getY()) - 8;

            Color c = h.musaitMi() ? Tema.TURKUAZ : Tema.KIRMIZI;
            g2.setColor(c);
            g2.fillRoundRect(hx - 7, hy - 7, 14, 14, 4, 4);
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(1.2f));
            g2.drawRoundRect(hx - 7, hy - 7, 14, 14, 4, 4);

            g2.setFont(new Font("Segoe UI", Font.BOLD, 9));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString("H", hx - fm.stringWidth("H") / 2, hy + fm.getAscent() / 2 - 1);
        }
    }

    /** Acil toplanma alanlarini cadir ikonu ve canli doluluk cubuguyla cizer. */
    private void cizToplanmaAlanlari(Graphics2D g2) {
        boolean koyu = koyuTemaMi();
        for (ToplanmaAlani ta : toplanmaAlanlari) {
            int ax = tx(ta.getHaritaX());
            int ay = ty(ta.getHaritaY());
            boolean uzerinde = (ta == uzerindekiToplanma);
            int r = uzerinde ? 10 : 8;

            if (uzerinde || ta.getDoluKisi() > 0) {
                g2.setColor(new Color(16, 185, 129, uzerinde ? 115 : 55));
                g2.fillOval(ax - r - 4, ay - r - 4, (r + 4) * 2, (r + 4) * 2);
            }

            // Cadir ucgeni
            Path2D cadir = new Path2D.Double();
            cadir.moveTo(ax, ay - r);
            cadir.lineTo(ax + r, ay + r - 1);
            cadir.lineTo(ax - r, ay + r - 1);
            cadir.closePath();
            g2.setColor(new Color(16, 185, 129));
            g2.fill(cadir);
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(uzerinde ? 1.8f : 1.2f));
            g2.draw(cadir);

            g2.setFont(new Font("Segoe UI", Font.BOLD, 8));
            g2.setColor(Tema.LACIVERT_KOYU);
            g2.drawString("T", ax - 2, ay + r - 3);

            // Doluluk cubugu
            if (ta.getDoluKisi() > 0 || uzerinde) {
                int bw = 24;
                int bh = 4;
                int bx = ax - bw / 2;
                int by = ay + r + 2;
                g2.setColor(koyu ? new Color(15, 23, 42, 220) : new Color(226, 232, 240, 230));
                g2.fillRoundRect(bx, by, bw, bh, 3, 3);
                int dolulukW = Math.max(2, (int) Math.round(bw * (ta.dolulukYuzdesi() / 100.0)));
                g2.setColor(ta.dolulukYuzdesi() >= 85 ? Tema.KIRMIZI : (ta.dolulukYuzdesi() >= 55 ? Tema.TURUNCU : Tema.YESIL));
                g2.fillRoundRect(bx, by, Math.min(bw, dolulukW), bh, 3, 3);
            }

            if (zoom >= 1.35 || uzerinde) {
                String ad = ta.getAd();
                if (ad.length() > 20 && !uzerinde) {
                    ad = ad.substring(0, 18) + "..";
                }
                g2.setFont(new Font("Segoe UI", Font.BOLD, 9));
                int tw = g2.getFontMetrics().stringWidth(ad);
                int lx = ax - tw / 2 - 4;
                int ly = ay - r - 17;
                g2.setColor(koyu ? new Color(11, 28, 24, 225) : new Color(255, 255, 255, 235));
                g2.fillRoundRect(lx, ly, tw + 8, 13, 5, 5);
                g2.setColor(new Color(52, 211, 153));
                g2.drawRoundRect(lx, ly, tw + 8, 13, 5, 5);
                g2.setColor(koyu ? Color.WHITE : Tema.LACIVERT_KOYU);
                g2.drawString(ad, lx + 4, ly + 10);
            }
        }
    }

    /** Firtina & Poyraz modunda harita uzerinde kuzeydogudan guneybatiya esen ruzgar akisi cizer. */
    private void cizHavaDurumuEfekti(Graphics2D g2) {
        if (baglam.getRotaHesaplayici().getOrtamKosulu() != OrtamKosulu.FIRTINA_POYRAZ) {
            return;
        }
        int w = getWidth();
        int h = getHeight();
        g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double kayma = (tsunamiFazi * 28.0) % 140.0;
        for (int row = 0; row < 6; row++) {
            for (int col = 0; col < 5; col++) {
                double bx = ((col * 220.0 + row * 70.0 - kayma * 1.4) % (w + 180)) - 60;
                if (bx < -80) bx += (w + 180);
                double by = ((row * 105.0 + kayma * 0.85) % (h + 120)) - 40;
                g2.setColor(new Color(186, 230, 253, 52));
                g2.drawLine((int) bx + 36, (int) by - 22, (int) bx, (int) by);
                g2.drawLine((int) bx + 22, (int) by - 17, (int) bx - 6, (int) by);
            }
        }
    }

    private void cizAktifOlaylar(Graphics2D g2) {
        Map<String, Integer> sayac = new HashMap<>();
        double nabiz = (Math.sin(nabizFazi) + 1.0) / 2.0;

        for (Olay o : aktifOlaylar) {
            int sira = sayac.merge(olayGrupAnahtari(o), 1, Integer::sum) - 1;
            double[] konum = olayKonumu(o);
            int cx = tx(konum[0]) + sira * 19;
            int cy = ty(konum[1]) - (o.getTur() == OlayTuru.ORMAN_YANGINI ? 24 : 18);
            Color renk = Tema.oncelikRengi(o.getOncelik());
            boolean vurgulu = (vurgulananOlayId != null && vurgulananOlayId == o.getId());

            double halka = (vurgulu ? 15 : 12) + nabiz * (vurgulu ? 18 : 14);
            int alpha = (int) ((1.0 - nabiz) * (vurgulu ? 235 : 185));
            g2.setColor(new Color(renk.getRed(), renk.getGreen(), renk.getBlue(), Math.max(25, alpha)));
            g2.setStroke(new BasicStroke(vurgulu ? 3f : 2.2f));
            g2.draw(new Ellipse2D.Double(cx - halka, cy - halka, halka * 2, halka * 2));

            int r = vurgulu ? 12 : 10;
            g2.setColor(renk);
            g2.fillOval(cx - r, cy - r, r * 2, r * 2);
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(vurgulu ? 2.4f : 1.8f));
            g2.drawOval(cx - r, cy - r, r * 2, r * 2);

            g2.setFont(new Font("Segoe UI", Font.BOLD, 10));
            String etiket = "!" + o.getId();
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(etiket, cx - fm.stringWidth(etiket) / 2, cy + fm.getAscent() / 2 - 1);
        }
    }

    private void cizHareketliEkipler(Graphics2D g2) {
        boolean koyu = koyuTemaMi();
        double s = olcek();
        List<SimulasyonServisi.AktifGorev> gorevler = baglam.getSimulasyonServisi().getAktifGorevler();
        if (takipEdilenEkipId != null && gorevler.stream().noneMatch(ag -> ag.getEkip().getId() == takipEdilenEkipId)) {
            takipEdilenEkipId = null;
        }
        List<Rectangle2D.Double> yerlesenEtiketler = new ArrayList<>();

        int i = 0;
        for (SimulasyonServisi.AktifGorev g : gorevler) {
            double[] pos = gorevHaritaKonumu(g, i);
            int cx = tx(pos[0]);
            int cy = ty(pos[1]);

            boolean takipEdilen = (takipEdilenEkipId != null && g.getEkip().getId() == takipEdilenEkipId);
            boolean nakil = (g.getFaz() == SimulasyonServisi.Faz.HASTANE_NAKLI);
            boolean suIkmali = (g.getFaz() == SimulasyonServisi.Faz.SU_IKMALI);
            boolean havaAraci = g.getEkip().havaAraciMi();
            boolean denizAraci = g.getEkip().denizAraciMi();
            boolean yanginUcagi = (g.getEkip().getTur() == EkipTuru.YANGIN_UCAGI);
            boolean yanginSondurme = (g.getEkip().getTur() == EkipTuru.ORMAN_ARAZOZU
                    || g.getEkip().getTur() == EkipTuru.ITFAIYE);
            boolean ormanPolisi = (g.getEkip().getTur() == EkipTuru.POLIS
                    && g.getOlay() != null && g.getOlay().getTur() == OlayTuru.ORMAN_YANGINI);
            boolean yolAcma = (g.getFaz() == SimulasyonServisi.Faz.YOL_ACMA);

            double ucakAcisi = 0.0;
            double hedefX = cx;
            double hedefY = cy;
            if (g.getOlay() != null) {
                double[] oKon = olayKonumu(g.getOlay());
                hedefX = tx(oKon[0]);
                hedefY = ty(oKon[1]);
            }
            if (yanginUcagi) {
                if (g.getFaz() == SimulasyonServisi.Faz.MUDAHALE) {
                    double orbit = nabizFazi * 2.1 + i * 2.4;
                    ucakAcisi = Math.atan2(16.0 * Math.cos(orbit), -28.0 * Math.sin(orbit));
                } else if (suIkmali) {
                    double[] ikmalPt = g.getIkmalNoktasi() != null
                            ? g.getIkmalNoktasi() : new double[]{pos[0], 24.0};
                    double[] ormanPt = g.getOrmanMerkezi() != null
                            ? g.getOrmanMerkezi() : (g.getOlay() != null ? olayKonumu(g.getOlay()) : pos);
                    double dxU = g.ilerleme() <= 0.5 ? (ikmalPt[0] - ormanPt[0]) : (ormanPt[0] - ikmalPt[0]);
                    double dyU = g.ilerleme() <= 0.5 ? (ikmalPt[1] - ormanPt[1]) : (ormanPt[1] - ikmalPt[1]);
                    ucakAcisi = Math.atan2(dyU, dxU);
                } else {
                    ucakAcisi = rotaUcusAcisi(g);
                }
            }
            i++;

            Color c = (nakil && !havaAraci && !denizAraci) ? Tema.TURKUAZ : Tema.ekipTuruRengi(g.getEkip().getTur());
            if (koyu || nakil || yolAcma || suIkmali) {
                g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), nakil || yolAcma || suIkmali ? 130 : 90));
                g2.fillOval(cx - 16, cy - 16, 32, 32);
            }

            if (takipEdilen) {
                double hR = 20 + ((Math.sin(nabizFazi * 2.4) + 1.0) / 2.0) * 6;
                g2.setColor(Tema.CAMGOBEGI);
                g2.setStroke(new BasicStroke(2.2f));
                g2.draw(new Ellipse2D.Double(cx - hR, cy - hR, hR * 2, hR * 2));
                g2.drawLine(cx - (int) hR - 4, cy, cx - 13, cy);
                g2.drawLine(cx + 13, cy, cx + (int) hR + 4, cy);
                g2.drawLine(cx, cy - (int) hR - 4, cx, cy - 13);
                g2.drawLine(cx, cy + 13, cx, cy + (int) hR + 4);
            }

            if (g.isYolBekliyor()) {
                double nabiz = 15 + ((Math.sin(nabizFazi * 2.2) + 1.0) / 2.0) * 6;
                g2.setColor(Tema.KIRMIZI);
                g2.setStroke(new BasicStroke(2.2f));
                g2.draw(new Ellipse2D.Double(cx - nabiz, cy - nabiz, nabiz * 2, nabiz * 2));
            } else if (yolAcma) {
                double nabiz = 15 + ((Math.sin(nabizFazi * 2.2) + 1.0) / 2.0) * 6;
                g2.setColor(Tema.SARI);
                g2.setStroke(new BasicStroke(2.0f));
                g2.draw(new Ellipse2D.Double(cx - nabiz, cy - nabiz, nabiz * 2, nabiz * 2));
            } else if (suIkmali && g.ilerleme() >= 0.34 && g.ilerleme() <= 0.68) {
                // Deniz yuzeyinden su alirken genisleyen turkuaz-beyaz su ikmal halkalari
                for (int w = 0; w < 2; w++) {
                    double wf = (nabizFazi * 0.55 + w * 0.5) % 1.0;
                    double wr = 11.0 + wf * 20.0;
                    g2.setColor(new Color(56, 189, 248, (int) ((1.0 - wf) * 210)));
                    g2.setStroke(new BasicStroke(2.2f));
                    g2.draw(new Ellipse2D.Double(cx - wr, cy - wr, wr * 2, wr * 2));
                }
            } else if (ormanPolisi && g.getFaz() == SimulasyonServisi.Faz.MUDAHALE) {
                double nabiz = 14 + ((Math.sin(nabizFazi * 2.4) + 1.0) / 2.0) * 5;
                g2.setColor(new Color(96, 165, 250, 215));
                g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                        6f, new float[]{4f, 4f}, 0f));
                g2.draw(new Ellipse2D.Double(cx - nabiz, cy - nabiz, nabiz * 2, nabiz * 2));
            }

            if (yanginUcagi) {
                if (g.getFaz() == SimulasyonServisi.Faz.MUDAHALE) {
                    cizHavadanSuBosaltma(g2, cx, cy, (int) Math.round(hedefX), (int) Math.round(hedefY), s);
                }
                cizYanginUcagiSimgesi(g2, cx, cy, ucakAcisi, c);
            } else if (g.getEkip().getTur() == EkipTuru.KESIF_IHA) {
                double aci = rotaUcusAcisi(g);
                Graphics2D dg = (Graphics2D) g2.create();
                dg.translate(cx, cy);
                dg.rotate(aci);
                dg.setColor(c);
                dg.setStroke(new BasicStroke(2.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                dg.drawLine(-10, -8, 4, 0);
                dg.drawLine(-10, 8, 4, 0);
                dg.drawLine(-7, 0, 9, 0);
                dg.setColor(Color.WHITE);
                dg.fillOval(-2, -2, 4, 4);
                dg.dispose();
            } else if (havaAraci) {
                double aci = nabizFazi * 4.5;
                int pr = 15;
                g2.setColor(new Color(224, 242, 254, 210));
                g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(cx - (int) (Math.cos(aci) * pr), cy - (int) (Math.sin(aci) * pr),
                            cx + (int) (Math.cos(aci) * pr), cy + (int) (Math.sin(aci) * pr));
                g2.drawLine(cx - (int) (Math.sin(aci) * pr), cy + (int) (Math.cos(aci) * pr),
                            cx + (int) (Math.sin(aci) * pr), cy - (int) (Math.cos(aci) * pr));

                g2.setColor(c);
                g2.fillOval(cx - 11, cy - 11, 22, 22);
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(1.8f));
                g2.drawOval(cx - 11, cy - 11, 22, 22);
            } else if (denizAraci) {
                // Sahil Guvenlik botu: deniz kopuk izi + elmas tekne govdesi
                g2.setColor(new Color(186, 230, 253, 195));
                g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(cx - 14, cy + 7, cx - 7, cy + 12);
                g2.drawLine(cx + 14, cy + 7, cx + 7, cy + 12);

                Path2D tekne = new Path2D.Double();
                tekne.moveTo(cx, cy - 13);
                tekne.lineTo(cx + 12, cy);
                tekne.lineTo(cx, cy + 12);
                tekne.lineTo(cx - 12, cy);
                tekne.closePath();
                g2.setColor(c);
                g2.fill(tekne);
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(1.7f));
                g2.draw(tekne);
            } else {
                if (yanginSondurme && g.getFaz() == SimulasyonServisi.Faz.MUDAHALE
                        && g.getOlay() != null && (g.getOlay().getTur() == OlayTuru.ORMAN_YANGINI
                        || g.getOlay().getTur() == OlayTuru.YANGIN)) {
                    g2.setColor(new Color(56, 189, 248, 220));
                    g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                            8f, new float[]{5f, 4f}, akisFazi % 9f));
                    g2.drawLine(cx, cy, (int) Math.round(hedefX), (int) Math.round(hedefY));
                }
                g2.setColor(c);
                g2.fillRoundRect(cx - 11, cy - 11, 22, 22, 8, 8);
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(1.6f));
                g2.drawRoundRect(cx - 11, cy - 11, 22, 22, 8, 8);

                // Aktif acil kara araclarinda cakar (kirmizi/mavi tepe lambasi)
                if (g.getFaz() == SimulasyonServisi.Faz.GIDIS
                        || g.getFaz() == SimulasyonServisi.Faz.MUDAHALE
                        || g.getFaz() == SimulasyonServisi.Faz.HASTANE_NAKLI
                        || g.getFaz() == SimulasyonServisi.Faz.ALTYAPI_ONARIM) {
                    boolean flas = Math.sin(nabizFazi * 6.0 + i) > 0;
                    g2.setColor(flas ? new Color(239, 68, 68) : new Color(59, 130, 246));
                    g2.fillOval(cx - 7, cy - 14, 5, 5);
                    g2.setColor(flas ? new Color(59, 130, 246) : new Color(239, 68, 68));
                    g2.fillOval(cx + 2, cy - 14, 5, 5);
                }
            }

            if (!yanginUcagi && g.getEkip().getTur() != EkipTuru.KESIF_IHA) {
                g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
                String harf = nakil ? "+" : String.valueOf(g.getEkip().getTur().getHarf());
                EkipTuru tur = g.getEkip().getTur();
                boolean koyuYazi = !nakil && (tur == EkipTuru.IS_MAKINESI || tur == EkipTuru.LOJISTIK_TIR
                        || tur == EkipTuru.HELIKOPTER || tur == EkipTuru.SU_ALTI_KURTARMA
                        || tur == EkipTuru.KBRN || tur == EkipTuru.ENERJI_ALTYAPI);
                g2.setColor(koyuYazi ? Tema.LACIVERT_KOYU : Color.WHITE);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(harf, cx - fm.stringWidth(harf) / 2, cy + fm.getAscent() / 2 - 1);
            }

            // Akilli cakisama onleyici kod etiketi yerlesimi
            g2.setFont(new Font("Segoe UI", Font.BOLD, 9));
            String kod = suIkmali ? (g.getEkip().getKod() + " • SU") : g.getEkip().getKod();
            int tw = g2.getFontMetrics().stringWidth(kod);
            int ew = tw + 8;
            int eh = 13;
            double[][] adaylar = {
                    {cx - ew / 2.0, cy - 26.0},
                    {cx - ew / 2.0, cy + 14.0},
                    {cx + 15.0, cy - 7.0},
                    {cx - 15.0 - ew, cy - 7.0},
                    {cx - ew / 2.0, cy - 41.0},
                    {cx - ew / 2.0, cy + 29.0},
                    {cx + 14.0, cy - 22.0},
                    {cx - 14.0 - ew, cy + 12.0}
            };
            Rectangle2D.Double secilen = new Rectangle2D.Double(adaylar[0][0], adaylar[0][1], ew, eh);
            int secilenIdx = 0;
            for (int idxA = 0; idxA < adaylar.length; idxA++) {
                Rectangle2D.Double aday = new Rectangle2D.Double(adaylar[idxA][0], adaylar[idxA][1], ew, eh);
                boolean cakisiyor = false;
                for (Rectangle2D.Double mevcut : yerlesenEtiketler) {
                    if (mevcut.intersects(aday)) {
                        cakisiyor = true;
                        break;
                    }
                }
                if (!cakisiyor) {
                    secilen = aday;
                    secilenIdx = idxA;
                    break;
                }
            }
            yerlesenEtiketler.add(secilen);
            if (secilenIdx >= 2) {
                g2.setColor(new Color(148, 163, 184, 150));
                g2.setStroke(new BasicStroke(1f));
                g2.drawLine(cx, cy, (int) Math.round(secilen.getCenterX()), (int) Math.round(secilen.getCenterY()));
            }
            int rx = (int) Math.round(secilen.x);
            int ry = (int) Math.round(secilen.y);
            g2.setColor(takipEdilen ? Tema.CAMGOBEGI : (koyu ? Color.WHITE : Tema.LACIVERT_KOYU));
            g2.fillRoundRect(rx, ry, ew, eh, 5, 5);
            g2.setColor(takipEdilen ? Tema.LACIVERT_KOYU : (koyu ? Tema.LACIVERT_KOYU : Color.WHITE));
            g2.drawString(kod, rx + 4, ry + 10);
        }
    }

    private double rotaUcusAcisi(SimulasyonServisi.AktifGorev g) {
        List<double[]> noktalar = gorevYoluNoktalari(g);
        if (noktalar.size() < 2) return 0.0;
        double[] bas = noktalar.get(0);
        double[] son = noktalar.get(noktalar.size() - 1);
        return Math.atan2(son[1] - bas[1], son[0] - bas[0]);
    }

    /** Ucak govdesi, genis kanatlar, kuyruk ve kanat ucu buhar izi cizer. */
    private void cizYanginUcagiSimgesi(Graphics2D g2, int cx, int cy, double aci, Color renk) {
        Graphics2D ug = (Graphics2D) g2.create();
        ug.translate(cx, cy);
        ug.rotate(aci);

        // Kanat ucu buhar izleri
        ug.setColor(new Color(224, 242, 254, 150));
        ug.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        ug.drawLine(-19, -11, -7, -11);
        ug.drawLine(-19, 11, -7, 11);

        Path2D ucak = new Path2D.Double();
        ucak.moveTo(14, 0);      // burun
        ucak.lineTo(4, 2.5);
        ucak.lineTo(-2, 13);     // sag kanat
        ucak.lineTo(-6, 13);
        ucak.lineTo(-3, 2.5);
        ucak.lineTo(-10, 2);
        ucak.lineTo(-13, 6);     // sag kuyruk
        ucak.lineTo(-15, 6);
        ucak.lineTo(-13, 0);
        ucak.lineTo(-15, -6);    // sol kuyruk
        ucak.lineTo(-13, -6);
        ucak.lineTo(-10, -2);
        ucak.lineTo(-3, -2.5);
        ucak.lineTo(-6, -13);    // sol kanat
        ucak.lineTo(-2, -13);
        ucak.lineTo(4, -2.5);
        ucak.closePath();

        ug.setColor(renk);
        ug.fill(ucak);
        ug.setColor(Color.WHITE);
        ug.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        ug.draw(ucak);
        ug.dispose();
    }

    /** Sortideki yangin ucagindan alevlere dogru su/kopuk bosaltma ve buhar halkasi animasyonu. */
    private void cizHavadanSuBosaltma(Graphics2D g2, int ucakX, int ucakY, int yanginX, int yanginY, double s) {
        // 1) Ucak karnindan alevlere dokulen su perdesi damlaciklari
        for (int k = 0; k < 6; k++) {
            double faz = (nabizFazi * 0.9 + k / 6.0) % 1.0;
            double sx = ucakX + (yanginX - ucakX) * faz + Math.sin(faz * 8.0 + k) * 3.0;
            double sy = ucakY + (yanginY - ucakY) * faz + Math.sin(faz * Math.PI) * 5.0;
            double r = (2.6 + (1.0 - Math.abs(faz - 0.5)) * 2.2) * Math.min(1.5, zoom);
            int alpha = (int) (220 * (1.0 - faz * 0.35));
            g2.setColor(k % 2 == 0 ? new Color(56, 189, 248, alpha) : new Color(240, 249, 255, alpha));
            g2.fill(new Ellipse2D.Double(sx - r, sy - r, r * 2, r * 2));
        }
        // 2) Yangin ustunde kopuk / su serpintisi seridi
        g2.setColor(new Color(186, 230, 253, 185));
        g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                6f, new float[]{4f, 4f}, akisFazi % 8f));
        g2.drawLine(ucakX, ucakY, yanginX, yanginY);

        // 3) Zeminde genisleyen su + beyaz buhar halkalari
        for (int b = 0; b < 2; b++) {
            double bFaz = (nabizFazi * 0.45 + b * 0.5) % 1.0;
            double br = (8.0 + bFaz * 18.0) * s;
            int ba = (int) ((1.0 - bFaz) * 195);
            g2.setColor(new Color(125, 211, 252, Math.max(0, ba)));
            g2.setStroke(new BasicStroke(2.0f));
            g2.draw(new Ellipse2D.Double(yanginX - br, yanginY - br, br * 2, br * 2));
        }
    }

    /** Sag ust kosede kuzey pusulasi. */
    private void cizPusula(Graphics2D g2) {
        boolean koyu = koyuTemaMi();
        int cx = Math.max(30, getWidth() - sagKenarBosluk - 30);
        int cy = 30;
        g2.setColor(koyu ? new Color(13, 17, 23, 210) : new Color(255, 255, 255, 215));
        g2.fillOval(cx - 18, cy - 18, 36, 36);
        g2.setColor(koyu ? new Color(56, 189, 248, 120) : new Color(203, 213, 225));
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawOval(cx - 18, cy - 18, 36, 36);

        int[] ox = {cx, cx - 4, cx + 4};
        int[] oy = {cy - 11, cy - 1, cy - 1};
        g2.setColor(Tema.KIRMIZI);
        g2.fillPolygon(ox, oy, 3);

        g2.setFont(new Font("Segoe UI", Font.BOLD, 9));
        g2.setColor(koyu ? new Color(226, 232, 240) : new Color(15, 23, 42));
        g2.drawString("K", cx - 3, cy + 12);
    }

    private void cizDurumRozetleri(Graphics2D g2) {
        int x = 18, y = ustKenarBosluk + 8;
        g2.setFont(new Font("Segoe UI", Font.BOLD, 11));

        DepremTatbikatiServisi.AktifTatbikat tatbikat = baglam.getDepremTatbikatiServisi().getAktifTatbikat();
        if (tatbikat != null) {
            String tMetin = String.format("DEPREM TATBİKATI: %s Mw %.1f",
                    tatbikat.plan().merkezUssu().getAd(), tatbikat.plan().buyukluk());
            x = rozetCiz(g2, x, y, tMetin, new Color(185, 28, 28, 235));
            if (tatbikat.sonArtciMs() > 0 && tatbikat.artciMerkez() != null
                    && (System.currentTimeMillis() - tatbikat.sonArtciMs()) < 9000) {
                String artciMetin = String.format("ARTÇI: %s Mw %.1f",
                        tatbikat.artciMerkez().getAd(), tatbikat.artciBuyukluk());
                x = rozetCiz(g2, x, y, artciMetin, new Color(234, 88, 12, 235));
            }
        }

        DepremTatbikatiServisi.AktifTsunami tsunami = baglam.getDepremTatbikatiServisi().getAktifTsunami();
        DepremTatbikatiServisi.YaklasanTsunami yaklasan =
                (tsunami == null) ? baglam.getDepremTatbikatiServisi().getYaklasanTsunami() : null;
        if (tsunami != null) {
            String tsMetin = String.format("TSUNAMİ ETKİSİ: %s (%.1f m • %d Kıyı)",
                    tsunami.kaynak().getKisaAd(), tsunami.dalgaMetre(), tsunami.etkilenenKiyilar().size());
            x = rozetCiz(g2, x, y, tsMetin, new Color(14, 116, 144, 240));
        } else if (yaklasan != null) {
            String ykMetin = String.format("TSUNAMİ UYARISI: %s • %d sn",
                    yaklasan.kaynak().getKisaAd(), (int) Math.ceil(yaklasan.kalanSn()));
            x = rozetCiz(g2, x, y, ykMetin, new Color(180, 83, 9, 235));
        }

        double bitisKalan = baglam.getDepremTatbikatiServisi().getBitisGeriSayimSn();
        if (bitisKalan > 0) {
            String bitisMetin = String.format("TATBİKAT BİTİYOR • %d sn", (int) Math.ceil(bitisKalan));
            x = rozetCiz(g2, x, y, bitisMetin, new Color(13, 148, 136, 238));
        }

        List<DepremTatbikatiServisi.AktifOrmanYangini> ormanYanginlari =
                baglam.getDepremTatbikatiServisi().getAktifOrmanYanginlari();
        if (!ormanYanginlari.isEmpty()) {
            DepremTatbikatiServisi.AktifOrmanYangini ilk = ormanYanginlari.get(0);
            String oyMetin = ormanYanginlari.size() == 1
                    ? String.format("ORMAN YANGINI: %s • %s (%d km/sa)",
                            ilk.orman().getAd(), kisaSebepEtiketi(ilk.sebep()), ilk.ruzgarKmSa())
                    : String.format("ORMAN YANGINI: %d Cephe Aktif (%s)",
                            ormanYanginlari.size(), kisaSebepEtiketi(ilk.sebep()));
            x = rozetCiz(g2, x, y, oyMetin, new Color(194, 65, 12, 240));
        }

        DepremTatbikatiServisi.TamamlananTatbikat tamam = baglam.getDepremTatbikatiServisi().getSonTamamlananTatbikat();
        if (tamam != null && tatbikat == null && tsunami == null
                && (System.currentTimeMillis() - tamam.bitisMs()) < 8000) {
            String tmmMetin = String.format("TATBİKAT TAMAMLANDI • %s (%d Olay, %d sn)",
                    tamam.ozet(), tamam.toplamOlay(), tamam.sureSn());
            x = rozetCiz(g2, x, y, tmmMetin, new Color(22, 163, 74, 240));
        }

        int kapali = baglam.getRotaHesaplayici().kapaliYolSayisi();
        if (kapali > 0) {
            x = rozetCiz(g2, x, y, kapali + " YOL KAPALI — Dinamik Dijkstra", new Color(220, 38, 38, 225));
        }
        OrtamKosulu ortam = baglam.getRotaHesaplayici().getOrtamKosulu();
        if (ortam == OrtamKosulu.YOGUN_TRAFIK) {
            x = rozetCiz(g2, x, y, "YOĞUN TRAFİK • Dijkstra Dinamik", new Color(217, 119, 6, 235));
        } else if (ortam == OrtamKosulu.FIRTINA_POYRAZ) {
            x = rozetCiz(g2, x, y, "POYRAZ 58 km/sa • Sıçrama Riski", new Color(194, 65, 12, 235));
        }
        if (takipEdilenEkipId != null) {
            for (SimulasyonServisi.AktifGorev ag : baglam.getSimulasyonServisi().getAktifGorevler()) {
                if (ag.getEkip().getId() == takipEdilenEkipId) {
                    x = rozetCiz(g2, x, y, "TAKİP: " + ag.getEkip().getKod() + " • " + ag.getFaz(),
                            new Color(2, 132, 199, 240));
                    break;
                }
            }
        }
        if (baglam.getSimulasyonServisi().isDuraklatildi()) {
            x = rozetCiz(g2, x, y, "SİMÜLASYON DURAKLATILDI", new Color(217, 119, 6, 235));
        }
        if (isiHaritasiAcik) {
            x = rozetCiz(g2, x, y, "ISI HARİTASI AKTİF", new Color(234, 88, 12, 215));
        }
        if (!baglam.getDepremTatbikatiServisi().getAktifBogazKazalari().isEmpty()) {
            x = rozetCiz(g2, x, y, "BOĞAZ KBRN • Trafik Durdu", new Color(161, 98, 7, 235));
        }
        if (baglam.getAltyapiServisi() != null && baglam.getAltyapiServisi().arizaBolgeSayisi() > 0) {
            x = rozetCiz(g2, x, y, "ALTYAPI: " + baglam.getAltyapiServisi().arizaBolgeSayisi() + " Arıza",
                    new Color(180, 83, 9, 235));
        }
        if (testRotasi != null) {
            rozetCiz(g2, x, y, String.format("ROTA TESTİ: %.1f km", testRotasi.mesafeKm()), new Color(202, 138, 4, 235));
        }
    }

    private int rozetCiz(Graphics2D g2, int x, int y, String metin, Color renk) {
        int tw = g2.getFontMetrics().stringWidth(metin);
        g2.setColor(renk);
        g2.fillRoundRect(x, y, tw + 18, 23, 11, 11);
        g2.setColor(Color.WHITE);
        g2.drawString(metin, x + 9, y + 15);
        return x + tw + 26;
    }

    /** Sag alt kosede cam efektli Zoom & Sifirlama HUD'i. */
    private void cizZoomKontrolu(Graphics2D g2) {
        boolean koyu = koyuTemaMi();
        int genislik = 148;
        int yukseklik = 30;
        int hx = Math.max(16, getWidth() - sagKenarBosluk - genislik - 14);
        int hy = getHeight() - yukseklik - 14;

        g2.setColor(koyu ? new Color(13, 17, 23, 225) : new Color(255, 255, 255, 235));
        g2.fillRoundRect(hx, hy, genislik, yukseklik, 10, 10);
        g2.setColor(koyu ? new Color(51, 65, 85) : Tema.KENARLIK);
        g2.setStroke(new BasicStroke(1f));
        g2.drawRoundRect(hx, hy, genislik, yukseklik, 10, 10);

        rectZoomEksi.setFrame(hx + 5, hy + 4, 24, 22);
        rectZoomArti.setFrame(hx + 77, hy + 4, 24, 22);
        rectZoomSifirla.setFrame(hx + 106, hy + 4, 36, 22);

        Color btnBg = koyu ? new Color(28, 36, 52) : new Color(241, 245, 249);
        Color btnFg = koyu ? new Color(241, 245, 249) : Tema.LACIVERT_KOYU;

        g2.setColor(btnBg);
        g2.fill(new RoundRectangle2D.Double(rectZoomEksi.x, rectZoomEksi.y, rectZoomEksi.width, rectZoomEksi.height, 6, 6));
        g2.fill(new RoundRectangle2D.Double(rectZoomArti.x, rectZoomArti.y, rectZoomArti.width, rectZoomArti.height, 6, 6));
        g2.setColor(Tema.TEAL_BUTON);
        g2.fill(new RoundRectangle2D.Double(rectZoomSifirla.x, rectZoomSifirla.y, rectZoomSifirla.width, rectZoomSifirla.height, 6, 6));

        g2.setFont(new Font("Segoe UI", Font.BOLD, 12));
        g2.setColor(btnFg);
        g2.drawString("-", (int) rectZoomEksi.x + 9, (int) rectZoomEksi.y + 15);
        g2.drawString("+", (int) rectZoomArti.x + 8, (int) rectZoomArti.y + 15);

        String pct = Math.round(zoom * 100) + "%";
        g2.setFont(new Font("Consolas", Font.BOLD, 11));
        g2.setColor(koyu ? new Color(45, 212, 191) : Tema.LACIVERT_KOYU);
        int pw = g2.getFontMetrics().stringWidth(pct);
        g2.drawString(pct, hx + 53 - pw / 2, hy + 19);

        g2.setFont(new Font("Segoe UI", Font.BOLD, 10));
        g2.setColor(Color.WHITE);
        g2.drawString("1:1", (int) rectZoomSifirla.x + 10, (int) rectZoomSifirla.y + 15);
    }

    private void cizLejant(Graphics2D g2) {
        boolean koyu = koyuTemaMi();
        int lx = 16;
        int tabanY = getHeight() - altKenarBosluk - 14;
        int lw = Math.min(Math.max(340, getWidth() - sagKenarBosluk - 190), 660);
        DepremTatbikatiServisi.AktifTsunami tsunami = baglam.getDepremTatbikatiServisi().getAktifTsunami();
        DepremTatbikatiServisi.YaklasanTsunami yaklasan =
                (tsunami == null) ? baglam.getDepremTatbikatiServisi().getYaklasanTsunami() : null;

        if (!lejantAcik) {
            if (tsunami != null || yaklasan != null) {
                cizTsunamiLejantSeridi(g2, lx, tabanY - 22, lw, koyu, tsunami, yaklasan);
            }
            return;
        }

        int lh = 70, ly = tabanY - lh;
        g2.setColor(koyu ? new Color(13, 17, 23, 224) : new Color(255, 255, 255, 240));
        g2.fillRoundRect(lx, ly, lw, lh, 10, 10);
        g2.setColor(koyu ? new Color(51, 65, 85) : new Color(203, 213, 225));
        g2.setStroke(new BasicStroke(1f));
        g2.drawRoundRect(lx, ly, lw, lh, 10, 10);

        EkipTuru[] satir1 = {
                EkipTuru.AMBULANS, EkipTuru.ITFAIYE, EkipTuru.ARAMA_KURTARMA,
                EkipTuru.POLIS, EkipTuru.LOJISTIK_TIR
        };
        EkipTuru[] satir2 = {
                EkipTuru.UMKE, EkipTuru.HELIKOPTER, EkipTuru.YANGIN_UCAGI,
                EkipTuru.ORMAN_ARAZOZU, EkipTuru.KESIF_IHA
        };
        EkipTuru[] satir3 = {
                EkipTuru.IS_MAKINESI, EkipTuru.SAHIL_GUVENLIK, EkipTuru.SU_ALTI_KURTARMA,
                EkipTuru.KBRN, EkipTuru.ENERJI_ALTYAPI
        };

        boolean dar = lw < 690;
        Graphics2D lg = (Graphics2D) g2.create();
        lg.clipRect(lx + 4, ly, lw - 8, lh);
        lg.setFont(new Font("Segoe UI", Font.BOLD, dar ? 9 : 10));
        int x = lx + 10;
        int y1 = ly + 15;
        for (EkipTuru t : satir1) {
            x = cizLejantOgesi(lg, x, y1, Tema.ekipTuruRengi(t),
                    dar ? kisaLejantEtiketi(t) : t.getHarf() + ": " + t.getEtiket(), false);
        }

        int x2 = lx + 10;
        int y2 = ly + 31;
        for (EkipTuru t : satir2) {
            x2 = cizLejantOgesi(lg, x2, y2, Tema.ekipTuruRengi(t),
                    dar ? kisaLejantEtiketi(t) : t.getHarf() + ": " + t.getEtiket(),
                    t == EkipTuru.HELIKOPTER || t == EkipTuru.YANGIN_UCAGI || t == EkipTuru.KESIF_IHA);
        }

        int x3 = lx + 10;
        int y3 = ly + 47;
        for (EkipTuru t : satir3) {
            x3 = cizLejantOgesi(lg, x3, y3, Tema.ekipTuruRengi(t),
                    dar ? kisaLejantEtiketi(t) : t.getHarf() + ": " + t.getEtiket(), false);
        }
        cizLejantOgesi(lg, x3, y3, Tema.TURKUAZ, "H: Hastane", false);

        lg.setFont(new Font("Segoe UI", Font.PLAIN, 9));
        lg.setColor(koyu ? new Color(148, 163, 184) : new Color(100, 116, 139));
        lg.drawString("Tekerlek: Yakınlaştır  •  Sürükle: Gez  •  Yola / Binaya / İlçeye tıkla", lx + 10, ly + 63);
        lg.dispose();

        if (tsunami != null || yaklasan != null) {
            cizTsunamiLejantSeridi(g2, lx, ly - 26, lw, koyu, tsunami, yaklasan);
        }
    }

    private String kisaLejantEtiketi(EkipTuru t) {
        return switch (t) {
            case AMBULANS -> "A: Ambulans";
            case ITFAIYE -> "İ: İtfaiye";
            case ARAMA_KURTARMA -> "K: Kurtarma";
            case POLIS -> "P: Polis";
            case LOJISTIK_TIR -> "T: AFAD TIR";
            case UMKE -> "U: UMKE";
            case HELIKOPTER -> "H: Helikopter";
            case IS_MAKINESI -> "M: İş Mak.";
            case SAHIL_GUVENLIK -> "S: Sahil Güv.";
            case SU_ALTI_KURTARMA -> "D: Dalgıç";
            case YANGIN_UCAGI -> "Y: Uçak";
            case ORMAN_ARAZOZU -> "O: Arazöz";
            case KESIF_IHA -> "Q: İHA";
            case KBRN -> "X: KBRN";
            case ENERJI_ALTYAPI -> "E: Altyapı";
        };
    }

    private void cizTsunamiLejantSeridi(Graphics2D g2, int lx, int y, int lw, boolean koyu,
                                        DepremTatbikatiServisi.AktifTsunami tsunami,
                                        DepremTatbikatiServisi.YaklasanTsunami yaklasan) {
        g2.setColor(koyu ? new Color(8, 38, 56, 228) : new Color(224, 242, 254, 238));
        g2.fillRoundRect(lx, y, lw, 22, 8, 8);
        g2.setColor(new Color(56, 189, 248, 175));
        g2.setStroke(new BasicStroke(1f));
        g2.drawRoundRect(lx, y, lw, 22, 8, 8);

        int cx = lx + 10;
        cizMiniDalgaSimgesi(g2, cx, y + 6, 14, Tema.CAMGOBEGI);
        cx += 20;
        g2.setFont(new Font("Segoe UI", Font.BOLD, 10));
        g2.setColor(koyu ? new Color(186, 230, 253) : new Color(14, 116, 144));
        g2.drawString("Dalga Cephesi", cx, y + 15);
        cx += g2.getFontMetrics().stringWidth("Dalga Cephesi") + 14;

        g2.setColor(new Color(14, 165, 233, 180));
        g2.fillOval(cx, y + 6, 10, 10);
        g2.setColor(new Color(56, 189, 248));
        g2.drawOval(cx, y + 6, 10, 10);
        cx += 15;
        g2.setColor(koyu ? new Color(226, 232, 240) : new Color(15, 23, 42));
        String alanEtiket = (tsunami != null) ? "Su Baskını Etki Alanı" : "Tehdit Altındaki Kıyı";
        g2.drawString(alanEtiket, cx, y + 15);
        cx += g2.getFontMetrics().stringWidth(alanEtiket) + 12;

        List<Bolge> kiyilar = (tsunami != null) ? tsunami.etkilenenKiyilar() : yaklasan.riskliKiyilar();
        if (!kiyilar.isEmpty() && cx + 80 < lx + lw) {
            String kiyiAdlari = "Etkilenen: " + kiyilar.stream()
                    .map(Bolge::getAd)
                    .collect(java.util.stream.Collectors.joining(", "));
            g2.setFont(new Font("Segoe UI", Font.PLAIN, 10));
            g2.setColor(koyu ? new Color(148, 163, 184) : new Color(100, 116, 139));
            FontMetrics fm = g2.getFontMetrics();
            int maxGen = lx + lw - cx - 10;
            while (kiyiAdlari.length() > 14 && fm.stringWidth(kiyiAdlari) > maxGen) {
                kiyiAdlari = kiyiAdlari.substring(0, kiyiAdlari.length() - 4) + "...";
            }
            g2.drawString(kiyiAdlari, cx, y + 15);
        }
    }

    private int cizLejantOgesi(Graphics2D g2, int x, int y, Color renk, String label, boolean daire) {
        g2.setColor(renk);
        if (daire) {
            g2.fillOval(x, y - 9, 11, 11);
        } else {
            g2.fillRoundRect(x, y - 9, 11, 11, 4, 4);
        }
        g2.setColor(koyuTemaMi() ? new Color(226, 232, 240) : new Color(15, 23, 42));
        g2.drawString(label, x + 15, y);
        return x + g2.getFontMetrics().stringWidth(label) + 20;
    }

    // ------------------------------------------------------------------
    //  Tiklama / Hover algilama
    // ------------------------------------------------------------------

    private SimulasyonServisi.AktifGorev ekipBul(int mx, int my) {
        int i = 0;
        for (SimulasyonServisi.AktifGorev g : baglam.getSimulasyonServisi().getAktifGorevler()) {
            double[] pos = gorevHaritaKonumu(g, i++);
            if (Math.hypot(mx - tx(pos[0]), my - ty(pos[1])) <= 16) return g;
        }
        return null;
    }

    private ToplanmaAlani toplanmaAlaniBul(int mx, int my) {
        if (!toplanmaAlaniAcik) return null;
        for (ToplanmaAlani ta : toplanmaAlanlari) {
            if (Math.hypot(mx - tx(ta.getHaritaX()), my - ty(ta.getHaritaY())) <= 13) return ta;
        }
        return null;
    }

    private Olay olayBul(int mx, int my) {
        Map<String, Integer> sayac = new HashMap<>();
        for (Olay o : aktifOlaylar) {
            int sira = sayac.merge(olayGrupAnahtari(o), 1, Integer::sum) - 1;
            double[] konum = olayKonumu(o);
            int cx = tx(konum[0]) + sira * 19;
            int cy = ty(konum[1]) - (o.getTur() == OlayTuru.ORMAN_YANGINI ? 24 : 18);
            if (Math.hypot(mx - cx, my - cy) <= 15) return o;
        }
        return null;
    }

    private HasarliBina binaBul(int mx, int my) {
        double yariCap = Math.max(9.0, 7.0 * Math.sqrt(zoom));
        HasarliBina enYakin = null;
        double minD = yariCap;
        for (HasarliBina hb : hasarliBinalar) {
            double d = Math.hypot(mx - tx(hb.getHaritaX()), my - ty(hb.getHaritaY()));
            if (d <= minD) {
                minD = d;
                enYakin = hb;
            }
        }
        return enYakin;
    }

    private Bolge bolgeBul(int mx, int my) {
        for (Bolge b : bolgeler) {
            if (Math.hypot(mx - tx(b.getX()), my - ty(b.getY())) <= 14) return b;
        }
        return null;
    }

    private Hastane hastaneBul(int mx, int my) {
        Map<Integer, Integer> sayac = new HashMap<>();
        for (Hastane h : hastaneler) {
            int sira = sayac.merge(h.getBolge().getId(), 1, Integer::sum) - 1;
            int hx = tx(h.getBolge().getX()) + 16 + sira * 15;
            int hy = ty(h.getBolge().getY()) - 8;
            if (Math.hypot(mx - hx, my - hy) <= 10) return h;
        }
        return null;
    }

    private BolgeBaglantisi yolBul(int mx, int my) {
        BolgeBaglantisi enYakin = null;
        double minMesafe = 9.0;
        for (BolgeBaglantisi b : baglantilar) {
            double d = Line2D.ptSegDist(
                    tx(b.bolge1().getX()), ty(b.bolge1().getY()),
                    tx(b.bolge2().getX()), ty(b.bolge2().getY()), mx, my);
            if (d < minMesafe) {
                minMesafe = d;
                enYakin = b;
            }
        }
        return enYakin;
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        if (zoomHudUzerindeMi(e.getX(), e.getY())) {
            return "Haritayı yakınlaştır, uzaklaştır veya 1:1 görünüme sıfırla";
        }
        int gorevIdx = 0;
        for (SimulasyonServisi.AktifGorev g : baglam.getSimulasyonServisi().getAktifGorevler()) {
            double[] k = gorevHaritaKonumu(g, gorevIdx++);
            if (Math.hypot(e.getX() - tx(k[0]), e.getY() - ty(k[1])) <= 16) {
                String beklemeNot = g.isYolBekliyor()
                        ? "<br><font color='#fb923c'><b>Kapalı yol nedeniyle bekliyor!</b></font>"
                        : "";
                if (g.yolAcmaGoreviMi()) {
                    return String.format("<html><b>%s (%s)</b><br>%s — %s%s<br>Kalan süre: %d sn<br>Rota: %s</html>",
                            g.getEkip().getKod(), g.getEkip().getTur(), g.getFaz(),
                            g.getHedefYol().gorunenAd(), beklemeNot, g.kalanSn(), g.getAktifRota());
                }
                String ekstra = (g.getFaz() == SimulasyonServisi.Faz.HASTANE_NAKLI && g.getNakilHastanesi() != null)
                        ? "<br>Hedef Hastane: <b>" + g.getNakilHastanesi().getAd() + "</b>"
                        : "";
                String koridor = g.getEkip().havaAraciMi()
                        ? " [HAVA KORİDORU]"
                        : (g.getEkip().denizAraciMi() ? " [DENİZ KORİDORU]" : "");
                return String.format("<html><b>%s (%s)%s</b><br>%s — Olay #%d (%s)%s%s<br>Kalan süre: %d sn<br>Rota: %s</html>",
                        g.getEkip().getKod(), g.getEkip().getTur(), koridor, g.getFaz(),
                        g.getOlay().getId(), g.getOlay().getBolge(), ekstra, beklemeNot, g.kalanSn(), g.getAktifRota());
            }
        }
        Olay o = olayBul(e.getX(), e.getY());
        if (o != null) {
            return String.format("<html><b>Olay #%d — %s (%s)</b><br>Bölge: %s | Durum: %s<br>%s<br><i>Detay için tıklayın</i></html>",
                    o.getId(), o.getTur(), o.getOncelik(), o.getBolge(), o.getDurum(), o.getAciklama());
        }
        HasarliBina hb = binaBul(e.getX(), e.getY());
        if (hb != null) {
            String renkHex = switch (hb.getDurum()) {
                case YIKIK -> "#ef4444";
                case AGIR_HASARLI -> "#f97316";
                case ORTA_HASARLI -> "#facc15";
                case TAHLIYE_EDILDI -> "#22c55e";
            };
            String olayNot = hb.getOlayId() != null ? (" | Olay #" + hb.getOlayId()) : "";
            return String.format("<html><b>%s</b> (%d Kat — %s)<br>Durum: <font color='%s'><b>%s</b></font><br>Tahmini Mahsur: <b>%d kişi</b>%s<br><i>İşlem & olay detayı için tıklayın</i></html>",
                    hb.getBinaAdi(), hb.getKatSayisi(),
                    hb.getBolge() != null ? hb.getBolge().getAd() : "-",
                    renkHex, hb.getDurum().getEtiket(), hb.getMahsurKisi(), olayNot);
        }
        Hastane h = hastaneBul(e.getX(), e.getY());
        if (h != null) {
            return String.format("<html><b>%s</b> (%s)<br>Acil Doluluk: <b>%d / %d</b> (Boş: %d)<br>Tel: %s</html>",
                    h.getAd(), h.getBolge(), h.getDoluYatak(), h.getToplamYatak(), h.bosYatak(), h.getTelefon());
        }
        ToplanmaAlani ta = toplanmaAlaniBul(e.getX(), e.getY());
        if (ta != null) {
            return String.format("<html><b>%s</b> (%s)<br>Doluluk: <b>%d / %d</b> (%%%d)<br>Kurulu Çadır: <b>%d</b><br><i>Çadır kurmak / odaklanmak için tıklayın</i></html>",
                    ta.getAd(), ta.getBolge() != null ? ta.getBolge().getAd() : "-",
                    ta.getDoluKisi(), ta.getKapasite(), ta.dolulukYuzdesi(), ta.getCadirSayisi());
        }
        Bolge b = bolgeBul(e.getX(), e.getY());
        if (b != null) {
            long musait = tumEkipler.stream().filter(ek -> ek.musaitMi() && ek.getKonumBolge().equals(b)).count();
            long merkez = tumEkipler.stream().filter(ek -> ek.getMerkezBolge().equals(b)).count();
            int gecmis = bolgeOlaySayilari.getOrDefault(b.getId(), 0);
            String tsunamiNot = "";
            DepremTatbikatiServisi.AktifTsunami aktifTsunami = baglam.getDepremTatbikatiServisi().getAktifTsunami();
            if (aktifTsunami != null && aktifTsunami.kiyiEtkileniyorMu(b.getId())) {
                tsunamiNot = String.format(
                        "<br><font color='#38bdf8'><b>TSUNAMİ ETKİ ALANI — Su Baskını (~%.1f m dalga)</b></font>",
                        aktifTsunami.kiyiDalgaYuksekligi(b));
            } else {
                DepremTatbikatiServisi.YaklasanTsunami yaklasan = baglam.getDepremTatbikatiServisi().getYaklasanTsunami();
                if (yaklasan != null && yaklasan.riskliKiyilar().stream().anyMatch(k -> k.getId() == b.getId())) {
                    tsunamiNot = String.format(
                            "<br><font color='#f59e0b'><b>TSUNAMİ TEHDİDİ — Dalga yaklaşıyor (~%d sn)</b></font>",
                            (int) Math.ceil(yaklasan.kalanSn()));
                }
            }
            String altyapiNot = "";
            if (baglam.getAltyapiServisi() != null) {
                AltyapiDurumu alt = baglam.getAltyapiServisi().durumGetir(b.getId());
                if (alt.herhangiArizaVarMi() || alt.isDogalgazVanasiKapali()) {
                    altyapiNot = "<br><font color='#fb923c'><b>ALTYAPI: " + alt.getSonOlayMesaji() + "</b></font>";
                }
            }
            return String.format("<html><b>%s</b> (Nüfus: %,d)<br>Müsait / Merkez Ekip: %d / %d<br>Kayıtlı Olay Sayısı: %d%s%s<br><i>Yakınlaştırma, İHA/SCADA & ihbar için tıklayın</i></html>",
                    b.getAd(), b.getNufus(), musait, merkez, gecmis, tsunamiNot, altyapiNot);
        }
        BolgeBaglantisi y = yolBul(e.getX(), e.getY());
        if (y != null) {
            boolean kapali = baglam.getRotaHesaplayici().yolKapaliMi(y);
            String durum = kapali ? "<font color='red'><b>KAPALI</b></font> (İş makinesi göndermek veya açmak için tıklayın)"
                                  : "<font color='green'><b>AÇIK</b></font> (Kapatmak için tıklayın)";
            return String.format("<html><b>%s</b> — %.1f km<br>Durum: %s</html>",
                    y.gorunenAd(), y.mesafeKm(), durum);
        }
        return null;
    }
}
