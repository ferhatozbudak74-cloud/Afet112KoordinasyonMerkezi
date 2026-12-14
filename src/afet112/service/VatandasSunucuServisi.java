package afet112.service;

import afet112.dao.BolgeDao;
import afet112.exception.GecersizVeriException;
import afet112.exception.MusaitEkipYokException;
import afet112.model.Bolge;
import afet112.model.OlayTuru;
import afet112.model.OncelikSeviyesi;
import afet112.model.olay.Olay;
import afet112.util.SesUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.BindException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Harici kutuphane gerektirmeden JDK yerlesik com.sun.net.httpserver uzerinden calisan
 * "112 Vatandas Acil Ihbar Web/REST Sunucusu" (Client-Server mimarisi).
 * <p>
 * Endpoint'ler:
 *   GET  /                 -> Mobil uyumlu Turkce Vatandas 112 web arayuzu
 *   GET  /api/bolgeler     -> Ilce listesi (JSON)
 *   POST /api/ihbar        -> Canli ihbar olusturur ve Dijkstra ile otomatik ekip sevk eder
 *   GET  /api/durum/{id}   -> Ilgili ihbarin durumunu ve gelen ekiplerin ETA bilgisini doner
 */
public class VatandasSunucuServisi {

    public static final int VARSAYILAN_PORT = 8112;

    private final BolgeDao bolgeDao;
    private final OlayServisi olayServisi;
    private final YonlendirmeServisi yonlendirmeServisi;
    private final SimulasyonServisi simulasyonServisi;
    private final Map<Integer, Olay> takipOlaylari = new ConcurrentHashMap<>();

    private HttpServer sunucu;
    private ExecutorService havuz;
    private volatile int aktifPort = -1;
    private volatile Runnable ihbarDinleyici;

    public VatandasSunucuServisi(BolgeDao bolgeDao, OlayServisi olayServisi,
                                 YonlendirmeServisi yonlendirmeServisi,
                                 SimulasyonServisi simulasyonServisi) {
        this.bolgeDao = bolgeDao;
        this.olayServisi = olayServisi;
        this.yonlendirmeServisi = yonlendirmeServisi;
        this.simulasyonServisi = simulasyonServisi;
    }

    public void setIhbarDinleyici(Runnable ihbarDinleyici) {
        this.ihbarDinleyici = ihbarDinleyici;
    }

    public synchronized int baslat(int tercihPort) {
        if (sunucu != null) {
            return aktifPort;
        }
        int port = tercihPort;
        try {
            sunucu = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        } catch (BindException be) {
            try {
                sunucu = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            } catch (IOException ex) {
                throw new IllegalStateException("Vatandaş 112 HTTP sunucusu başlatılamadı", ex);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Vatandaş 112 HTTP sunucusu başlatılamadı", e);
        }

        aktifPort = sunucu.getAddress().getPort();
        havuz = Executors.newFixedThreadPool(4, r -> {
            Thread t = new Thread(r, "Vatandas-112-HTTP");
            t.setDaemon(true);
            return t;
        });
        sunucu.setExecutor(havuz);
        sunucu.createContext("/", this::kokIstek);
        sunucu.createContext("/api/bolgeler", this::bolgelerIstek);
        sunucu.createContext("/api/ihbar", this::ihbarIstek);
        sunucu.createContext("/api/durum", this::durumIstek);
        sunucu.start();

        if (simulasyonServisi != null) {
            simulasyonServisi.gunluk("[AĞ SUNUCUSU] Vatandaş 112 Portalı aktif → http://localhost:" + aktifPort + "/");
        }
        return aktifPort;
    }

    public synchronized void durdur() {
        if (sunucu != null) {
            sunucu.stop(0);
            sunucu = null;
        }
        if (havuz != null) {
            havuz.shutdownNow();
            havuz = null;
        }
        aktifPort = -1;
    }

    public boolean calisiyorMu() {
        return sunucu != null && aktifPort > 0;
    }

    public int getAktifPort() {
        return aktifPort;
    }

    public String getYerelAdres() {
        return calisiyorMu() ? "http://localhost:" + aktifPort + "/" : "Kapalı";
    }

    private void kokIstek(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            yanitGonder(ex, 405, "application/json; charset=UTF-8", "{\"hata\":\"Yalnızca GET desteklenir\"}");
            return;
        }
        yanitGonder(ex, 200, "text/html; charset=UTF-8", mobilWebSayfasiHtml());
    }

    private void bolgelerIstek(HttpExchange ex) throws IOException {
        List<Bolge> liste = new ArrayList<>(bolgeDao != null ? bolgeDao.tumunuGetir() : List.of());
        liste.sort(Comparator.comparingInt(Bolge::getId));
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < liste.size(); i++) {
            Bolge b = liste.get(i);
            if (i > 0) sb.append(',');
            sb.append("{\"id\":").append(b.getId())
              .append(",\"ad\":\"").append(jsonKacis(b.getAd())).append("\"}");
        }
        sb.append(']');
        yanitGonder(ex, 200, "application/json; charset=UTF-8", sb.toString());
    }

    private void ihbarIstek(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            yanitGonder(ex, 405, "application/json; charset=UTF-8", "{\"hata\":\"Yalnızca POST desteklenir\"}");
            return;
        }
        String govde = govdeOku(ex.getRequestBody());
        Map<String, String> alanlar = govdeCoze(govde);

        OlayTuru tur = turCoze(alanlar.get("tur"));
        OncelikSeviyesi oncelik = oncelikCoze(alanlar.get("oncelik"));
        int bolgeId = sayiCoze(alanlar.get("bolgeId"), 1);
        int etkilenen = Math.max(0, sayiCoze(alanlar.get("etkilenenKisi"), 2));
        String ihbarEden = bosDegilse(alanlar.get("ihbarEden"), "Vatandaş Mobil 112");
        String telefon = bosDegilse(alanlar.get("telefon"), "0532-112-0000");
        String aciklama = bosDegilse(alanlar.get("aciklama"),
                "Vatandaş mobil portalından acil yardım çağrısı.");

        Bolge bolge = bolgeDao != null ? bolgeDao.bolgeGetir(bolgeId) : null;
        if (bolge == null && bolgeDao != null) {
            List<Bolge> tum = bolgeDao.tumunuGetir();
            if (!tum.isEmpty()) bolge = tum.get(0);
        }
        if (bolge == null) {
            yanitGonder(ex, 400, "application/json; charset=UTF-8", "{\"ok\":false,\"hata\":\"Geçerli bölge bulunamadı\"}");
            return;
        }

        Olay olay;
        try {
            olay = olayServisi.ihbarKaydet(tur, oncelik, bolge, "[VATANDAŞ 112 WEB] " + aciklama,
                    ihbarEden, telefon, etkilenen, null, true);
        } catch (GecersizVeriException gv) {
            yanitGonder(ex, 400, "application/json; charset=UTF-8",
                    "{\"ok\":false,\"hata\":\"" + jsonKacis(gv.getMessage()) + "\"}");
            return;
        }
        takipOlaylari.put(olay.getId(), olay);

        int atananSayi = 0;
        String durumBilgi = "Ekipler yönlendiriliyor...";
        if (yonlendirmeServisi != null) {
            try {
                YonlendirmeServisi.YonlendirmeSonucu sonuc = yonlendirmeServisi.yonlendir(olay);
                atananSayi = sonuc.atamalar().size();
                durumBilgi = atananSayi > 0
                        ? atananSayi + " ekip yola çıktı!"
                        : "Çağrı öncelik kuyruğuna alındı.";
            } catch (MusaitEkipYokException e) {
                durumBilgi = "Tüm ekipler sahada — çağrı öncelik kuyruğunda.";
            }
        }
        if (simulasyonServisi != null) {
            simulasyonServisi.gunluk(String.format("[VATANDAŞ 112] #%d %s (%s) — %s (%s)",
                    olay.getId(), tur.getEtiket(), bolge.getAd(), ihbarEden, durumBilgi));
            simulasyonServisi.durumDegistiBildir();
        }
        SesUtil.telsizAnonsuOku("Vatandaş 112 ihbarı: " + bolge.getAd() + ", " + tur.getEtiket());

        Runnable dinleyici = ihbarDinleyici;
        if (dinleyici != null) {
            dinleyici.run();
        }

        String json = String.format(
                "{\"ok\":true,\"id\":%d,\"bolge\":\"%s\",\"tur\":\"%s\",\"durum\":\"%s\",\"atananEkip\":%d,\"mesaj\":\"%s\"}",
                olay.getId(),
                jsonKacis(bolge.getAd()),
                jsonKacis(tur.getEtiket()),
                jsonKacis(olay.getDurum().toString()),
                atananSayi,
                jsonKacis(durumBilgi));
        yanitGonder(ex, 201, "application/json; charset=UTF-8", json);
    }

    private void durumIstek(HttpExchange ex) throws IOException {
        String yol = ex.getRequestURI().getPath();
        String[] parca = yol.split("/");
        int olayId = parca.length > 0 ? sayiCoze(parca[parca.length - 1], -1) : -1;
        if (olayId <= 0) {
            yanitGonder(ex, 400, "application/json; charset=UTF-8", "{\"hata\":\"Geçersiz olay ID\"}");
            return;
        }

        Optional<Olay> bulunan = olayServisi != null ? olayServisi.idIleGetir(olayId) : Optional.empty();
        Olay olay = bulunan.orElse(takipOlaylari.get(olayId));
        if (olay == null) {
            yanitGonder(ex, 404, "application/json; charset=UTF-8", "{\"hata\":\"Olay bulunamadı\"}");
            return;
        }

        List<SimulasyonServisi.AktifGorev> gorevler = new ArrayList<>();
        if (simulasyonServisi != null) {
            for (SimulasyonServisi.AktifGorev g : simulasyonServisi.getAktifGorevler()) {
                if (g.getOlay() != null && g.getOlay().getId() == olayId) {
                    gorevler.add(g);
                }
            }
        }

        int minVaris = Integer.MAX_VALUE;
        StringBuilder ekipArr = new StringBuilder("[");
        for (int i = 0; i < gorevler.size(); i++) {
            SimulasyonServisi.AktifGorev g = gorevler.get(i);
            int kalan = g.kalanSn();
            if (g.getFaz() == SimulasyonServisi.Faz.GIDIS) {
                minVaris = Math.min(minVaris, kalan);
            }
            if (i > 0) ekipArr.append(',');
            ekipArr.append("{\"kod\":\"").append(jsonKacis(g.getEkip().getKod()))
                   .append("\",\"tur\":\"").append(jsonKacis(g.getEkip().getTur().getEtiket()))
                   .append("\",\"faz\":\"").append(jsonKacis(g.getFaz().toString()))
                   .append("\",\"kalanSn\":").append(kalan)
                   .append(",\"yuzde\":").append((int) Math.round(g.ilerleme() * 100))
                   .append('}');
        }
        ekipArr.append(']');

        int eta = minVaris == Integer.MAX_VALUE ? 0 : minVaris;
        String json = String.format(
                "{\"id\":%d,\"durum\":\"%s\",\"bolge\":\"%s\",\"ekipSayisi\":%d,\"tahminiVarisSn\":%d,\"ekipler\":%s}",
                olay.getId(),
                jsonKacis(olay.getDurum().toString()),
                jsonKacis(olay.getBolge() != null ? olay.getBolge().getAd() : "-"),
                gorevler.size(),
                eta,
                ekipArr);
        yanitGonder(ex, 200, "application/json; charset=UTF-8", json);
    }

    private static void yanitGonder(HttpExchange ex, int kod, String contentType, String govde) throws IOException {
        byte[] veri = govde.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.sendResponseHeaders(kod, veri.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(veri);
        }
    }

    private static String govdeOku(InputStream is) throws IOException {
        return new String(is.readAllBytes(), StandardCharsets.UTF_8);
    }

    private static Map<String, String> govdeCoze(String ham) {
        Map<String, String> m = new HashMap<>();
        if (ham == null || ham.isBlank()) return m;
        String trimmed = ham.trim();
        if (trimmed.startsWith("{")) {
            Matcher strM = Pattern.compile("\"([^\"]+)\"\\s*:\\s*\"((?:\\\\.|[^\"])*)\"").matcher(trimmed);
            while (strM.find()) {
                m.put(strM.group(1), strM.group(2).replace("\\\"", "\""));
            }
            Matcher numM = Pattern.compile("\"([^\"]+)\"\\s*:\\s*(-?\\d+)").matcher(trimmed);
            while (numM.find()) {
                m.putIfAbsent(numM.group(1), numM.group(2));
            }
        } else {
            for (String kv : trimmed.split("&")) {
                String[] p = kv.split("=", 2);
                if (p.length == 2) {
                    m.put(URLDecoder.decode(p[0], StandardCharsets.UTF_8),
                          URLDecoder.decode(p[1], StandardCharsets.UTF_8));
                }
            }
        }
        return m;
    }

    private static OlayTuru turCoze(String s) {
        if (s == null || s.isBlank()) return OlayTuru.DEPREM;
        try {
            return OlayTuru.valueOf(s.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return OlayTuru.DEPREM;
        }
    }

    private static OncelikSeviyesi oncelikCoze(String s) {
        if (s == null || s.isBlank()) return OncelikSeviyesi.KRITIK;
        try {
            return OncelikSeviyesi.valueOf(s.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return OncelikSeviyesi.KRITIK;
        }
    }

    private static int sayiCoze(String s, int varsayilan) {
        if (s == null || s.isBlank()) return varsayilan;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return varsayilan;
        }
    }

    private static String bosDegilse(String s, String v) {
        return (s == null || s.isBlank()) ? v : s.trim();
    }

    private static String jsonKacis(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "");
    }

    private static String mobilWebSayfasiHtml() {
        return """
                <!DOCTYPE html>
                <html lang="tr">
                <head>
                  <meta charset="UTF-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1.0">
                  <title>112 Acil Vatandaş İhbar Portalı</title>
                  <style>
                    body { margin:0; font-family: 'Segoe UI', sans-serif; background:#0b1120; color:#e2e8f0; display:flex; justify-content:center; padding:16px; }
                    .phone { width:100%; max-width:420px; background:#111827; border:1px solid #1e293b; border-radius:24px; padding:20px; box-shadow:0 20px 50px rgba(0,0,0,0.5); }
                    .hdr { display:flex; align-items:center; gap:12px; margin-bottom:16px; }
                    .badge { background:#e11d48; color:#fff; font-weight:800; padding:8px 12px; border-radius:10px; font-size:18px; }
                    h1 { margin:0; font-size:17px; }
                    p.sub { margin:2px 0 0; font-size:12px; color:#94a3b8; }
                    label { display:block; font-size:12px; font-weight:600; color:#94a3b8; margin:10px 0 4px; }
                    select, input, textarea { width:100%; box-sizing:border-box; padding:10px 12px; border-radius:10px; border:1px solid #334155; background:#0f172a; color:#f8fafc; font-size:14px; }
                    button { width:100%; margin-top:16px; padding:13px; border:none; border-radius:12px; background:#e11d48; color:#fff; font-size:15px; font-weight:700; cursor:pointer; }
                    button:hover { background:#be123c; }
                    .status { margin-top:16px; padding:12px; border-radius:12px; background:#0f172a; border:1px solid #1e293b; font-size:13px; display:none; }
                    .pill { display:inline-block; padding:2px 8px; border-radius:999px; background:#14b8a622; color:#2dd4bf; font-weight:600; font-size:11px; }
                  </style>
                </head>
                <body>
                  <div class="phone">
                    <div class="hdr">
                      <div class="badge">112</div>
                      <div><h1>Vatandaş Acil Yardım Portalı</h1><p class="sub">İstanbul Afet Kriz Koordinasyon Ağına Canlı Bağlı</p></div>
                    </div>
                    <form id="ihbarForm">
                      <label>İlçe / Konum</label>
                      <select id="bolgeId"></select>
                      <label>Acil Durum Türü</label>
                      <select id="tur">
                        <option value="DEPREM">Deprem / Enkaz</option>
                        <option value="YANGIN">Bina Yangını</option>
                        <option value="ORMAN_YANGINI">Orman Yangını</option>
                        <option value="KBRN_DENIZ_KAZASI">Boğaz / KBRN Sızıntısı</option>
                        <option value="SAGLIK">Acil Sağlık</option>
                        <option value="TRAFIK_KAZASI">Trafik Kazası</option>
                        <option value="SEL">Sel / Su Baskını</option>
                        <option value="TSUNAMI">Tsunami</option>
                      </select>
                      <label>Öncelik</label>
                      <select id="oncelik">
                        <option value="KRITIK">KRİTİK (Can Tehlikesi)</option>
                        <option value="YUKSEK">YÜKSEK</option>
                        <option value="ORTA">ORTA</option>
                      </select>
                      <label>Ad Soyad</label>
                      <input id="ihbarEden" value="Elif Yılmaz" required>
                      <label>Telefon</label>
                      <input id="telefon" value="05321120001">
                      <label>Etkilenen Kişi Sayısı</label>
                      <input id="etkilenenKisi" type="number" value="4" min="1">
                      <label>Olay Açıklaması</label>
                      <textarea id="aciklama" rows="2">Konumumda acil müdahale gerekiyor, lütfen ekip yönlendirin.</textarea>
                      <button type="submit">ACİL İHBAR GÖNDER</button>
                    </form>
                    <div id="statusBox" class="status"></div>
                  </div>
                  <script>
                    fetch('/api/bolgeler').then(r=>r.json()).then(list=>{
                      const s=document.getElementById('bolgeId');
                      list.forEach(b=>{ const o=document.createElement('option'); o.value=b.id; o.textContent=b.ad; s.appendChild(o); });
                    });
                    let timer=null;
                    document.getElementById('ihbarForm').addEventListener('submit', async e=>{
                      e.preventDefault();
                      const body={
                        bolgeId: document.getElementById('bolgeId').value,
                        tur: document.getElementById('tur').value,
                        oncelik: document.getElementById('oncelik').value,
                        ihbarEden: document.getElementById('ihbarEden').value,
                        telefon: document.getElementById('telefon').value,
                        etkilenenKisi: document.getElementById('etkilenenKisi').value,
                        aciklama: document.getElementById('aciklama').value
                      };
                      const res=await fetch('/api/ihbar',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(body)});
                      const data=await res.json();
                      const box=document.getElementById('statusBox');
                      box.style.display='block';
                      box.innerHTML='<span class="pill">İHBAR #'+data.id+'</span> '+data.mesaj;
                      if(timer) clearInterval(timer);
                      timer=setInterval(async ()=>{
                        const dr=await fetch('/api/durum/'+data.id);
                        const d=await dr.json();
                        const ekipHtml=(d.ekipler||[]).map(x=>'• <b>'+x.kod+'</b> ('+x.faz+' — %'+x.yuzde+')').join('<br>');
                        box.innerHTML='<span class="pill">#'+d.id+' '+d.durum+'</span><br>Sahada: '+d.ekipSayisi+' ekip | Tahmini Varış: '+d.tahminiVarisSn+' sn<br>'+ekipHtml;
                      }, 1500);
                    });
                  </script>
                </body>
                </html>
                """;
    }
}
