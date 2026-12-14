package afet112.gui;

import afet112.model.OlayTuru;
import afet112.model.OncelikSeviyesi;
import afet112.service.UygulamaBaglami;
import afet112.service.VatandasSunucuServisi;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Vatandas "112 Acil" Akilli Telefon Simulatöru (Client-Server mimarisi).
 * Yerlesik VatandasSunucuServisi HTTP/REST endpoint'lerine (GET /api/bolgeler,
 * POST /api/ihbar, GET /api/durum/{id}) gercek java.net.http.HttpClient ile baglanir.
 */
public class VatandasIhbarSimDialog extends JDialog {

    private record BolgeSecim(int id, String ad) {
        @Override
        public String toString() {
            return ad;
        }
    }

    private final UygulamaBaglami baglam;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final JComboBox<BolgeSecim> cmbBolge = new JComboBox<>();
    private final JComboBox<OlayTuru> cmbTur = new JComboBox<>(OlayTuru.values());
    private final JComboBox<OncelikSeviyesi> cmbOncelik = new JComboBox<>(OncelikSeviyesi.values());
    private final JTextField txtAd = new JTextField("Elif Yılmaz");
    private final JTextField txtTel = new JTextField("0532 112 00 42");
    private final JSpinner spnKisi = new JSpinner(new SpinnerNumberModel(4, 1, 50, 1));
    private final JTextArea txtAciklama = new JTextArea(2, 20);
    private final JLabel lblSunucuAdres = new JLabel();
    private final JTextArea txtDurum = new JTextArea(4, 24);
    private Timer takipTimer;
    private volatile int sonOlayId = -1;

    public VatandasIhbarSimDialog(JFrame sahip, UygulamaBaglami baglam) {
        this(sahip, baglam, true);
    }

    public VatandasIhbarSimDialog(JFrame sahip, UygulamaBaglami baglam, boolean otomatikYukle) {
        super(sahip, "Vatandaş 112 Mobil & Web İhbar Simülatörü", false);
        this.baglam = baglam;

        setSize(430, 710);
        setLocationRelativeTo(sahip);
        setLayout(new BorderLayout(8, 8));
        getContentPane().setBackground(new Color(8, 12, 22));

        // Akilli telefon cercevesi
        JPanel telefon = new JPanel(new BorderLayout(8, 8));
        telefon.setBackground(Tema.KART);
        telefon.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEmptyBorder(10, 12, 10, 12),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(51, 65, 85), 3),
                        BorderFactory.createEmptyBorder(10, 12, 10, 12))));

        // Ust notch & durum bar
        JPanel ust = new JPanel(new BorderLayout(8, 4));
        ust.setOpaque(false);
        JLabel notch = new JLabel("112 VATANDAŞ ACİL PORTALI", SwingConstants.CENTER);
        notch.setFont(Tema.KALIN);
        notch.setForeground(Color.WHITE);
        notch.setOpaque(true);
        notch.setBackground(Tema.KIRMIZI);
        notch.setBorder(BorderFactory.createEmptyBorder(7, 10, 7, 10));

        JPanel agSatir = new JPanel(new BorderLayout(6, 0));
        agSatir.setOpaque(false);
        lblSunucuAdres.setFont(new java.awt.Font("Consolas", java.awt.Font.PLAIN, 11));
        lblSunucuAdres.setForeground(Tema.TEAL);
        lblSunucuAdres.setText("Ağ: " + sunucuTabanUrl());
        JButton btnTarayici = Tema.ikincilButon("Tarayıcıda Aç");
        btnTarayici.setFont(Tema.KUCUK_KALIN);
        btnTarayici.addActionListener(e -> tarayicidaAc());
        agSatir.add(lblSunucuAdres, BorderLayout.CENTER);
        agSatir.add(btnTarayici, BorderLayout.EAST);

        ust.add(notch, BorderLayout.NORTH);
        ust.add(agSatir, BorderLayout.SOUTH);
        telefon.add(ust, BorderLayout.NORTH);

        // Form alani
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 3, 4, 3);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;

        satir(form, g, 0, "İlçe / Konum", cmbBolge);
        satir(form, g, 1, "Acil Durum Türü", cmbTur);
        satir(form, g, 2, "Öncelik", cmbOncelik);
        satir(form, g, 3, "Vatandaş Ad Soyad", txtAd);
        satir(form, g, 4, "Telefon", txtTel);
        satir(form, g, 5, "Etkilenen Kişi", spnKisi);

        cmbOncelik.setSelectedItem(OncelikSeviyesi.KRITIK);
        txtAciklama.setText("Binada mahsur kalanlar ve acil sağlık ihtiyacı var, lütfen ekip gönderin.");
        txtAciklama.setLineWrap(true);
        txtAciklama.setWrapStyleWord(true);
        txtAciklama.setBackground(Tema.KART_YUZEY);
        txtAciklama.setForeground(Tema.METIN);
        txtAciklama.setFont(Tema.KUCUK);
        txtAciklama.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        g.gridx = 0; g.gridy = 6; g.gridwidth = 2;
        JLabel lAcik = new JLabel("Konum & Olay Notu");
        lAcik.setFont(Tema.KUCUK_KALIN);
        lAcik.setForeground(Tema.METIN_IKINCIL);
        form.add(lAcik, g);
        g.gridy = 7;
        form.add(Tema.kaydirma(txtAciklama), g);

        JButton btnGonder = Tema.buton("112 ACİL İHBAR GÖNDER (HTTP POST)", Tema.KIRMIZI, Color.WHITE);
        btnGonder.setPreferredSize(new Dimension(120, 38));
        btnGonder.addActionListener(e -> ihbarGonderAsync());
        g.gridy = 8;
        form.add(btnGonder, g);

        telefon.add(form, BorderLayout.CENTER);

        // Alt canli takip karti
        txtDurum.setEditable(false);
        txtDurum.setLineWrap(true);
        txtDurum.setWrapStyleWord(true);
        txtDurum.setBackground(new Color(10, 18, 32));
        txtDurum.setForeground(Tema.TEAL);
        txtDurum.setFont(new java.awt.Font("Consolas", java.awt.Font.PLAIN, 11));
        txtDurum.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Tema.KENARLIK, 1),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)));
        txtDurum.setText("Canlı durum takibi: İhbar gönderildiğinde /api/durum/{id} üzerinden gelen ekipler burada görünür.");
        telefon.add(Tema.kaydirma(txtDurum), BorderLayout.SOUTH);

        add(telefon, BorderLayout.CENTER);

        // Varsayilan bolgeleri doldur; ardindan HTTP GET /api/bolgeler ile senkronla
        if (baglam.getBolgeDao() != null) {
            baglam.getBolgeDao().tumunuGetir()
                    .forEach(b -> cmbBolge.addItem(new BolgeSecim(b.getId(), b.getAd())));
        }
        if (otomatikYukle) {
            bolgeleriSunucudanYukleAsync();
        }
    }

    private void satir(JPanel p, GridBagConstraints g, int y, String etiket, java.awt.Component comp) {
        g.gridwidth = 1; g.gridy = y; g.gridx = 0; g.weightx = 0.35;
        JLabel l = new JLabel(etiket);
        l.setFont(Tema.KUCUK_KALIN);
        l.setForeground(Tema.METIN_IKINCIL);
        p.add(l, g);
        g.gridx = 1; g.weightx = 0.65;
        comp.setFont(Tema.KUCUK);
        p.add(comp, g);
    }

    private String sunucuTabanUrl() {
        VatandasSunucuServisi srv = baglam.getVatandasSunucuServisi();
        if (srv != null && srv.calisiyorMu()) {
            return "http://localhost:" + srv.getAktifPort();
        }
        return "http://localhost:" + VatandasSunucuServisi.VARSAYILAN_PORT;
    }

    private void bolgeleriSunucudanYukleAsync() {
        VatandasSunucuServisi srv = baglam.getVatandasSunucuServisi();
        if (srv == null || !srv.calisiyorMu()) return;
        String url = sunucuTabanUrl() + "/api/bolgeler";
        Thread t = new Thread(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(url)).GET().build();
                HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if (res.statusCode() == 200) {
                    List<BolgeSecim> liste = new ArrayList<>();
                    Matcher m = Pattern.compile("\\{\"id\":(\\d+),\"ad\":\"([^\"]+)\"\\}").matcher(res.body());
                    while (m.find()) {
                        liste.add(new BolgeSecim(Integer.parseInt(m.group(1)), m.group(2)));
                    }
                    if (!liste.isEmpty()) {
                        SwingUtilities.invokeLater(() -> {
                            cmbBolge.removeAllItems();
                            liste.forEach(cmbBolge::addItem);
                        });
                    }
                }
            } catch (Exception ignored) {
            }
        }, "vatandas-bolgeler-http");
        t.setDaemon(true);
        t.start();
    }

    private void ihbarGonderAsync() {
        BolgeSecim bolge = (BolgeSecim) cmbBolge.getSelectedItem();
        OlayTuru tur = (OlayTuru) cmbTur.getSelectedItem();
        OncelikSeviyesi oncelik = (OncelikSeviyesi) cmbOncelik.getSelectedItem();
        if (bolge == null || tur == null || oncelik == null) return;

        String jsonBody = String.format(
                "{\"bolgeId\":%d,\"tur\":\"%s\",\"oncelik\":\"%s\",\"ihbarEden\":\"%s\",\"telefon\":\"%s\",\"etkilenenKisi\":%d,\"aciklama\":\"%s\"}",
                bolge.id(), tur.name(), oncelik.name(),
                kacis(txtAd.getText()), kacis(txtTel.getText()),
                (Integer) spnKisi.getValue(), kacis(txtAciklama.getText()));
        String url = sunucuTabanUrl() + "/api/ihbar";
        txtDurum.setText("HTTP POST /api/ihbar gönderiliyor...");

        Thread t = new Thread(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                        .header("Content-Type", "application/json; charset=UTF-8")
                        .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                        .build();
                HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                SwingUtilities.invokeLater(() -> yanitiIsle(res.statusCode(), res.body()));
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> txtDurum.setText("Sunucuya bağlanılamadı: " + ex.getMessage()));
            }
        }, "vatandas-ihbar-post");
        t.setDaemon(true);
        t.start();
    }

    private void yanitiIsle(int kod, String govde) {
        if (kod != 201 && kod != 200) {
            txtDurum.setText("HTTP " + kod + " Hata: " + govde);
            return;
        }
        Matcher mId = Pattern.compile("\"id\":(\\d+)").matcher(govde);
        Matcher mMsg = Pattern.compile("\"mesaj\":\"([^\"]*)\"").matcher(govde);
        int id = mId.find() ? Integer.parseInt(mId.group(1)) : -1;
        String msg = mMsg.find() ? mMsg.group(1) : "İhbar alındı";
        sonOlayId = id;
        txtDurum.setText("[HTTP 201 OK] İhbar #" + id + "\n" + msg + "\nCanlı ekip takibi başlatılıyor...");

        if (id > 0) {
            takibiBaslat(id);
        }
    }

    private void takibiBaslat(int olayId) {
        if (takipTimer != null) {
            takipTimer.stop();
        }
        takipTimer = new Timer(1400, e -> durumSorgulaAsync(olayId));
        takipTimer.start();
        durumSorgulaAsync(olayId);
    }

    private void durumSorgulaAsync(int olayId) {
        String url = sunucuTabanUrl() + "/api/durum/" + olayId;
        Thread t = new Thread(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(url)).GET().build();
                HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if (res.statusCode() == 200) {
                    String ozet = durumMetniBiçimle(olayId, res.body());
                    SwingUtilities.invokeLater(() -> txtDurum.setText(ozet));
                }
            } catch (Exception ignored) {
            }
        }, "vatandas-durum-poll");
        t.setDaemon(true);
        t.start();
    }

    private String durumMetniBiçimle(int id, String json) {
        Matcher mDurum = Pattern.compile("\"durum\":\"([^\"]*)\"").matcher(json);
        Matcher mSayi = Pattern.compile("\"ekipSayisi\":(\\d+)").matcher(json);
        Matcher mEta = Pattern.compile("\"tahminiVarisSn\":(\\d+)").matcher(json);
        String durum = mDurum.find() ? mDurum.group(1) : "-";
        String sayi = mSayi.find() ? mSayi.group(1) : "0";
        String eta = mEta.find() ? mEta.group(1) : "0";

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("İhbar #%d | Durum: %s%nSahada: %s ekip | Tahmini Varış: %s sn%n",
                id, durum, sayi, eta));
        Matcher me = Pattern.compile("\\{\"kod\":\"([^\"]+)\",\"tur\":\"([^\"]+)\",\"faz\":\"([^\"]+)\",\"kalanSn\":(\\d+),\"yuzde\":(\\d+)\\}")
                .matcher(json);
        while (me.find()) {
            sb.append(String.format("• %s (%s) — %s (%%%s)%n",
                    me.group(1), me.group(2), me.group(3), me.group(5)));
        }
        return sb.toString().trim();
    }

    private void tarayicidaAc() {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(URI.create(sunucuTabanUrl() + "/"));
            }
        } catch (Exception ex) {
            txtDurum.setText("Tarayıcı açılamadı: " + sunucuTabanUrl() + "/");
        }
    }

    private static String kacis(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").trim();
    }

    @Override
    public void dispose() {
        if (takipTimer != null) {
            takipTimer.stop();
        }
        super.dispose();
    }
}
