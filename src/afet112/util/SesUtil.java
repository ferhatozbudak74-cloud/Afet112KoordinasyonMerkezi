package afet112.util;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Harici ses dosyasi gerektirmeden saf Java (javax.sound.sampled) ile
 * 112 acil kritik uyari sesi ureten yardimci sinif.
 */
public final class SesUtil {

    private static volatile boolean acik = true;
    private static volatile boolean sesliAnonsAcik = true;
    private static volatile long sonAnonsZamaniMs = 0L;
    private static volatile Process aktifAnonsSureci;
    private static final ExecutorService ANONS_YURUTUCU = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "telsiz-tts-sirali");
        t.setDaemon(true);
        return t;
    });

    private SesUtil() {
    }

    public static boolean isAcik() {
        return acik;
    }

    public static void setAcik(boolean acik) {
        SesUtil.acik = acik;
        if (!acik) {
            aktifAnonsDurdur();
        }
    }

    public static boolean isSesliAnonsAcik() {
        return sesliAnonsAcik;
    }

    public static void setSesliAnonsAcik(boolean durum) {
        sesliAnonsAcik = durum;
        if (!durum) {
            aktifAnonsDurdur();
        }
    }

    public static void aktifAnonsDurdur() {
        Process p = aktifAnonsSureci;
        if (p != null && p.isAlive()) {
            p.destroyForcibly();
        }
        aktifAnonsSureci = null;
    }

    /** Kritik olay geldiginde arka plan thread'inde kisa iki tonlu 112 uyari sesi calar. */
    public static void kritikAlarmCal() {
        if (!acik) return;
        Thread t = new Thread(() -> {
            tonCal(880, 120, 0.28);
            bekle(55);
            tonCal(1175, 160, 0.28);
        }, "Alarm-Ses-Thread");
        t.setDaemon(true);
        t.start();
    }

    /** Yol kapatma/acma gibi aksiyonlar icin kisa yumusak tik sesi. */
    public static void bildirimSesiCal() {
        if (!acik) return;
        Thread t = new Thread(() -> tonCal(660, 75, 0.16), "Bildirim-Ses-Thread");
        t.setDaemon(true);
        t.start();
    }

    /** Deprem tatbikati basladiginda sismik uyari (dusuk sarsinti + acil ikaz) sesi calar. */
    public static void depremSesiCal() {
        if (!acik) return;
        Thread t = new Thread(() -> {
            tonCal(135, 240, 0.32);
            bekle(40);
            tonCal(740, 140, 0.25);
            bekle(45);
            tonCal(988, 180, 0.28);
        }, "Deprem-Ses-Thread");
        t.setDaemon(true);
        t.start();
    }

    /** Artci sarsinti kaydedildiginde kisa dusuk frekansli sarsinti + uyari tonu calar. */
    public static void artciSesiCal() {
        if (!acik) return;
        Thread t = new Thread(() -> {
            tonCal(120, 180, 0.26);
            bekle(40);
            tonCal(620, 120, 0.22);
        }, "Artci-Ses-Thread");
        t.setDaemon(true);
        t.start();
    }

    /** Marmara kiyi tsunami alarmi basladiginda inip cikan kiyi sireni calar. */
    public static void tsunamiSirenCal() {
        if (!acik) return;
        Thread t = new Thread(() -> {
            tonCal(520, 220, 0.28);
            bekle(35);
            tonCal(780, 260, 0.30);
            bekle(35);
            tonCal(520, 220, 0.26);
        }, "Tsunami-Siren-Thread");
        t.setDaemon(true);
        t.start();
    }

    /** Orman yangini alarmi basladiginda seri yuksek-alcak itfaiye sireni calar. */
    public static void yanginSirenCal() {
        if (!acik) return;
        Thread t = new Thread(() -> {
            tonCal(700, 140, 0.26);
            bekle(30);
            tonCal(940, 180, 0.28);
            bekle(30);
            tonCal(700, 150, 0.25);
        }, "Yangin-Siren-Thread");
        t.setDaemon(true);
        t.start();
    }

    /** Tatbikat basariyla tamamlandiginda yukselici bitis melodisi calar. */
    public static void tatbikatBitisSesiCal() {
        if (!acik) return;
        Thread t = new Thread(() -> {
            tonCal(587, 110, 0.22);
            bekle(30);
            tonCal(784, 120, 0.24);
            bekle(30);
            tonCal(1046, 180, 0.26);
        }, "Tatbikat-Bitis-Thread");
        t.setDaemon(true);
        t.start();
    }

    private static void tonCal(int frekansHz, int sureMs, double sesDuzeyi) {
        float ornekleme = 22050f;
        int ornekSayisi = (int) (ornekleme * sureMs / 1000.0);
        byte[] tampon = new byte[ornekSayisi];
        for (int i = 0; i < ornekSayisi; i++) {
            double aci = 2.0 * Math.PI * i * frekansHz / ornekleme;
            // Baslangic ve bitiste yumusak gecis (click sesini onler)
            double zarf = 1.0;
            int kenar = Math.min(200, ornekSayisi / 4);
            if (i < kenar) zarf = i / (double) kenar;
            else if (i > ornekSayisi - kenar) zarf = (ornekSayisi - i) / (double) kenar;
            tampon[i] = (byte) (Math.sin(aci) * 127.0 * sesDuzeyi * zarf);
        }
        AudioFormat format = new AudioFormat(ornekleme, 8, 1, true, false);
        try (SourceDataLine hat = AudioSystem.getSourceDataLine(format)) {
            hat.open(format);
            hat.start();
            hat.write(tampon, 0, tampon.length);
            hat.drain();
        } catch (Exception ignored) {
            // Ses cihazi olmayan sistemlerde sessizce devam et
        }
    }

    public static void kbrnSirenCal() {
        if (!acik) return;
        Thread t = new Thread(() -> {
            tonCal(920, 130, 0.28);
            bekle(45);
            tonCal(540, 130, 0.28);
            bekle(45);
            tonCal(920, 150, 0.30);
        }, "kbrn-siren");
        t.setDaemon(true);
        t.start();
    }

    /**
     * Windows OneCore yerlesik Turkce sesi (Microsoft Tolga tr-TR) ile telsiz anonsunu
     * net, sirali ve kesintisiz olarak seslendirir. Turkce ses paketi yoksa sessiz kalir;
     * eski SAPI5 Ingilizce sesiyle asla Turkce metin okumaz.
     */
    public static void telsizAnonsuOku(String metin) {
        if (!acik || !sesliAnonsAcik || metin == null || metin.isBlank()) {
            return;
        }
        long simdi = System.currentTimeMillis();
        if (simdi - sonAnonsZamaniMs < 3500L) {
            return;
        }
        String hazirMetin = telsizMetniTemizle(metin);
        if (hazirMetin.isEmpty()) {
            return;
        }
        sonAnonsZamaniMs = simdi;
        String b64 = Base64.getEncoder().encodeToString(hazirMetin.getBytes(StandardCharsets.UTF_8));

        ANONS_YURUTUCU.submit(() -> {
            bekle(450);
            if (!acik || !sesliAnonsAcik) {
                return;
            }
            Process p = null;
            try {
                String psKomut =
                        "Add-Type -AssemblyName System.Runtime.WindowsRuntime; "
                        + "$null = [Windows.Media.SpeechSynthesis.SpeechSynthesizer, Windows.Media.SpeechSynthesis, ContentType=WindowsRuntime]; "
                        + "$tr = [Windows.Media.SpeechSynthesis.SpeechSynthesizer]::AllVoices | Where-Object { $_.Language -like 'tr*' } | Select-Object -First 1; "
                        + "if (-not $tr) { exit 0 }; "
                        + "$txt = [System.Text.Encoding]::UTF8.GetString([System.Convert]::FromBase64String('" + b64 + "')); "
                        + "$synth = New-Object Windows.Media.SpeechSynthesis.SpeechSynthesizer; "
                        + "$synth.Voice = $tr; "
                        + "$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]; "
                        + "$op = $synth.SynthesizeTextToStreamAsync($txt); "
                        + "$stream = $asTask.MakeGenericMethod([Windows.Media.SpeechSynthesis.SpeechSynthesisStream]).Invoke($null, @($op)).GetAwaiter().GetResult(); "
                        + "$net = [System.IO.WindowsRuntimeStreamExtensions]::AsStreamForRead($stream); "
                        + "$ms = New-Object System.IO.MemoryStream; "
                        + "$net.CopyTo($ms); $ms.Position = 0; "
                        + "$pl = New-Object System.Media.SoundPlayer($ms); "
                        + "$pl.PlaySync(); "
                        + "$pl.Dispose(); $ms.Dispose(); $synth.Dispose()";

                p = new ProcessBuilder("powershell.exe", "-NoProfile", "-WindowStyle", "Hidden", "-Command", psKomut)
                        .redirectErrorStream(true)
                        .start();
                aktifAnonsSureci = p;
                p.waitFor(10, TimeUnit.SECONDS);
            } catch (Exception ignored) {
                // TTS ortami yoksa sessizce gec
            } finally {
                if (p != null && p.isAlive()) {
                    p.destroyForcibly();
                }
                if (aktifAnonsSureci == p) {
                    aktifAnonsSureci = null;
                }
            }
        });
    }

    private static String telsizMetniTemizle(String metin) {
        String s = metin.replaceAll("\\[[^\\]]+\\]\\s*", "")
                .replace('\'', ' ')
                .replace('"', ' ')
                .replace('\n', ' ')
                .replace("•", ", ")
                .replace("→", ", ")
                .replace("|", ", ");
        s = s.replaceAll("\\bKBRN\\b", "kimyasal tehlike")
                .replace("İGDAŞ", "İgdaş")
                .replace("SCADA", "uzaktan kontrol")
                .replaceAll("\\bGSM\\b", "iletişim")
                .replaceAll("\\bİHA\\b", "insansız hava aracı")
                .replaceAll("\\bIHA\\b", "insansız hava aracı")
                .replaceAll("\\bALT-?0?\\d+\\b", "altyapı ekibi")
                .replaceAll("\\s+", " ")
                .trim();
        return s.length() > 140 ? s.substring(0, 140).trim() : s;
    }

    private static void bekle(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}
