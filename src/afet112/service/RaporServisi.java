package afet112.service;

import afet112.dao.GorevlendirmeDao;
import afet112.dao.HastaneDao;
import afet112.dao.IstatistikDao;
import afet112.dao.OlayDao;
import afet112.model.Gorevlendirme;
import afet112.model.Hastane;
import afet112.model.olay.Olay;
import afet112.util.ZamanUtil;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Dosya I/O servisi: olay ve gun sonu raporlarini .txt veya .csv olarak disari aktarir.
 * UTF-8 BOM ekleyerek Excel'de Turkce karakterlerin bozulmamasini saglar.
 */
public class RaporServisi {

    private final OlayDao olayDao;
    private final GorevlendirmeDao gorevDao;
    private final IstatistikDao istatistikDao;
    private final HastaneDao hastaneDao;

    public RaporServisi(OlayDao olayDao, GorevlendirmeDao gorevDao, IstatistikDao istatistikDao, HastaneDao hastaneDao) {
        this.olayDao = olayDao;
        this.gorevDao = gorevDao;
        this.istatistikDao = istatistikDao;
        this.hastaneDao = hastaneDao;
    }

    /** Tek bir olayin detayli metin raporunu dosyaya yazar. */
    public void tekOlayRaporuYaz(Olay olay, Path hedef) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append(olay.raporOlustur());
        sb.append("\n--- ATANAN EKİPLER ---\n");
        List<Gorevlendirme> gorevler = gorevDao.olayaGoreGetir(olay.getId());
        if (gorevler.isEmpty()) {
            sb.append("Henüz ekip atanmamış.\n");
        } else {
            for (Gorevlendirme g : gorevler) {
                sb.append(String.format("• %-8s (%-14s) | Mesafe: %5.1f km | Atama: %s | Varış: %s | Bitiş: %s%n",
                        g.getEkipKodu(), g.getEkipTuru(), g.getMesafeKm(),
                        ZamanUtil.tarihSaat(g.getAtamaZamani()),
                        ZamanUtil.tarihSaat(g.getVarisZamani()),
                        ZamanUtil.tarihSaat(g.getTamamlanmaZamani())));
            }
        }
        Files.writeString(hedef, sb.toString(), StandardCharsets.UTF_8);
    }

    /** Gun sonu genel ozet ve istatistik raporunu .txt olarak yazar. */
    public void gunSonuRaporuYaz(Path hedef) throws IOException {
        IstatistikDao.GenelOzet ozet = istatistikDao.genelOzet();
        StringBuilder sb = new StringBuilder();
        sb.append("====================================================================\n");
        sb.append("     112 AFET KRİZ KOORDİNASYON MERKEZİ - GENEL DURUM RAPORU\n");
        sb.append("     Rapor Tarihi: ").append(ZamanUtil.tarihSaat(LocalDateTime.now())).append('\n');
        sb.append("====================================================================\n\n");

        sb.append("1. GENEL ÖZET\n");
        sb.append("--------------------------------------------------------------------\n");
        sb.append(String.format("Toplam Olay         : %d%n", ozet.toplamOlay()));
        sb.append(String.format("Aktif Olay          : %d%n", ozet.aktifOlay()));
        sb.append(String.format("Tamamlanan Olay     : %d%n", ozet.tamamlanan()));
        sb.append(String.format("İptal Edilen Olay   : %d%n", ozet.iptal()));
        sb.append(String.format("Bugünkü Olay        : %d%n", ozet.bugunkuOlay()));
        sb.append(String.format("Toplam Görevlendirme: %d%n", ozet.toplamGorev()));
        sb.append(String.format("Ort. Kapanış Süresi : %.1f dakika%n%n", ozet.ortKapanisDk()));

        sb.append("2. OLAY TÜRÜ DAĞILIMI\n");
        sb.append("--------------------------------------------------------------------\n");
        for (Map.Entry<String, Integer> e : istatistikDao.olayTuruDagilimi().entrySet()) {
            sb.append(String.format("  %-22s : %d%n", e.getKey(), e.getValue()));
        }

        sb.append("\n3. EN ÇOK OLAY YAŞANAN BÖLGELER\n");
        sb.append("--------------------------------------------------------------------\n");
        for (Map.Entry<String, Integer> e : istatistikDao.bolgeDagilimi(10).entrySet()) {
            sb.append(String.format("  %-22s : %d%n", e.getKey(), e.getValue()));
        }

        sb.append("\n4. EKİP TÜRÜ PERFORMANSI\n");
        sb.append("--------------------------------------------------------------------\n");
        sb.append(String.format("  %-18s %8s %14s %14s%n", "Ekip Türü", "Görev", "Ort. Varış(dk)", "Ort. Mesafe"));
        for (IstatistikDao.EkipTuruPerformansi p : istatistikDao.ekipTuruPerformansi()) {
            sb.append(String.format("  %-18s %8d %14.1f %11.1f km%n",
                    p.tur(), p.gorevSayisi(), p.ortVarisDk(), p.ortMesafeKm()));
        }

        sb.append("\n5. OLAY LİSTESİ\n");
        sb.append("--------------------------------------------------------------------\n");
        for (Olay o : olayDao.tumunuGetir()) {
            sb.append(String.format("#%-4d | %-14s | %-7s | %-12s | %-18s | %s%n",
                    o.getId(), o.getTur(), o.getOncelik(), o.getBolge(), o.getDurum(),
                    ZamanUtil.tarihSaat(o.getOlusturmaZamani())));
        }

        Files.writeString(hedef, sb.toString(), StandardCharsets.UTF_8);
    }

    /** Tum olaylari Excel uyumlu CSV dosyasi olarak disari aktarir. */
    public void olaylariCsvYaz(Path hedef) throws IOException {
        try (BufferedWriter w = Files.newBufferedWriter(hedef, StandardCharsets.UTF_8)) {
            w.write('\uFEFF'); // Excel'in UTF-8 Turkce karakterleri dogru acmasi icin BOM
            w.write("ID;Tür;Öncelik;Bölge;Durum;Etkilenen Kişi;İhbar Eden;Telefon;Oluşturma;Kapanış;Açıklama");
            w.newLine();
            for (Olay o : olayDao.tumunuGetir()) {
                w.write(String.join(";",
                        String.valueOf(o.getId()),
                        csvTemizle(o.getTur().getEtiket()),
                        csvTemizle(o.getOncelik().getEtiket()),
                        csvTemizle(o.getBolge().getAd()),
                        csvTemizle(o.getDurum().getEtiket()),
                        String.valueOf(o.getEtkilenenKisi()),
                        csvTemizle(o.getIhbarEden()),
                        csvTemizle(o.getTelefon()),
                        ZamanUtil.tarihSaat(o.getOlusturmaZamani()),
                        ZamanUtil.tarihSaat(o.getKapanisZamani()),
                        csvTemizle(o.getAciklama())));
                w.newLine();
            }
        }
    }

    /** Tarayicida acilip PDF olarak yazdirilabilen sik HTML5 kriz raporu uretir. */
    public void htmlRaporYaz(Path hedef) throws IOException {
        IstatistikDao.GenelOzet ozet = istatistikDao.genelOzet();
        Map<String, Integer> turler = istatistikDao.olayTuruDagilimi();
        Map<String, Integer> bolgeler = istatistikDao.bolgeDagilimi(8);
        List<IstatistikDao.EkipTuruPerformansi> ekipPerf = istatistikDao.ekipTuruPerformansi();
        List<Hastane> hastaneler = hastaneDao.tumunuGetir();
        List<Olay> olaylar = olayDao.tumunuGetir();

        StringBuilder h = new StringBuilder();
        h.append("""
                <!DOCTYPE html>
                <html lang="tr">
                <head>
                <meta charset="UTF-8">
                <title>112 Afet Kriz Koordinasyon Raporu</title>
                <style>
                  body { font-family: 'Segoe UI', Arial, sans-serif; background: #f1f5f9; color: #0f172a; margin: 0; padding: 24px; }
                  .container { max-width: 1080px; margin: auto; background: #fff; border-radius: 12px; box-shadow: 0 4px 24px rgba(15,23,42,.08); overflow: hidden; }
                  .header { background: #0f172a; color: #fff; padding: 24px 30px; display: flex; justify-content: space-between; align-items: center; }
                  .badge112 { background: #dc2626; color: #fff; font-weight: 800; font-size: 22px; padding: 8px 16px; border-radius: 8px; margin-right: 14px; }
                  .btn-print { background: #2563eb; color: #fff; border: none; padding: 10px 18px; border-radius: 8px; font-weight: 600; cursor: pointer; }
                  .content { padding: 26px 30px; }
                  .kpis { display: grid; grid-template-columns: repeat(4, 1fr); gap: 14px; margin-bottom: 24px; }
                  .kpi { border: 1px solid #cbd5e1; border-top: 4px solid #2563eb; border-radius: 8px; padding: 14px; }
                  .kpi.red { border-top-color: #dc2626; } .kpi.green { border-top-color: #16a34a; } .kpi.purple { border-top-color: #7c3aed; }
                  .kpi-title { font-size: 11px; font-weight: 700; color: #64748b; text-transform: uppercase; }
                  .kpi-val { font-size: 26px; font-weight: 800; margin-top: 4px; }
                  .grid2 { display: grid; grid-template-columns: 1fr 1fr; gap: 20px; margin-bottom: 24px; }
                  .card { border: 1px solid #e2e8f0; border-radius: 10px; padding: 16px; }
                  h2 { font-size: 16px; margin: 0 0 12px; color: #0f172a; border-bottom: 2px solid #f1f5f9; padding-bottom: 6px; }
                  .bar-row { display: flex; align-items: center; margin: 7px 0; font-size: 13px; }
                  .bar-label { width: 130px; font-weight: 600; }
                  .bar-track { flex: 1; background: #e2e8f0; height: 14px; border-radius: 7px; overflow: hidden; margin: 0 10px; }
                  .bar-fill { height: 100%; background: #2563eb; border-radius: 7px; }
                  .bar-fill.red { background: #dc2626; } .bar-fill.green { background: #16a34a; } .bar-fill.amber { background: #d97706; }
                  table { width: 100%; border-collapse: collapse; font-size: 13px; margin-bottom: 22px; }
                  th { background: #f8fafc; text-align: left; padding: 9px 10px; border-bottom: 2px solid #cbd5e1; color: #334155; }
                  td { padding: 8px 10px; border-bottom: 1px solid #e2e8f0; }
                  .pill { display: inline-block; padding: 2px 8px; border-radius: 12px; font-size: 11px; font-weight: 700; }
                  .p-KRITIK { background: #fee2e2; color: #dc2626; } .p-YUKSEK { background: #ffedd5; color: #ea580c; }
                  .p-ORTA { background: #fef9c3; color: #a16207; } .p-DUSUK { background: #dbeafe; color: #2563eb; }
                  @media print { body { background: #fff; padding: 0; } .container { box-shadow: none; } .btn-print { display: none; } }
                </style>
                </head>
                <body><div class="container">
                """);

        h.append("<div class='header'><div style='display:flex;align-items:center'><span class='badge112'>112</span>"
               + "<div><div style='font-size:19px;font-weight:800'>AFET KRİZ KOORDİNASYON MERKEZİ</div>"
               + "<div style='font-size:12px;color:#94a3b8'>Yönetici Durum & Analiz Raporu — "
               + ZamanUtil.tarihSaat(LocalDateTime.now()) + "</div></div></div>"
               + "<button class='btn-print' onclick='window.print()'>Yazdır / PDF Kaydet</button></div><div class='content'>");

        h.append("<div class='kpis'>")
         .append(kpiHtml("Toplam Olay", String.valueOf(ozet.toplamOlay()), ""))
         .append(kpiHtml("Aktif Olay", String.valueOf(ozet.aktifOlay()), "red"))
         .append(kpiHtml("Tamamlanan Olay", String.valueOf(ozet.tamamlanan()), "green"))
         .append(kpiHtml("Ort. Kapanış Süresi", String.format("%.1f dk", ozet.ortKapanisDk()), "purple"))
         .append("</div>");

        h.append("<div class='grid2'><div class='card'><h2>Olay Türü Dağılımı</h2>")
         .append(barListHtml(turler, "red"))
         .append("</div><div class='card'><h2>En Çok Olay Yaşanan Bölgeler</h2>")
         .append(barListHtml(bolgeler, ""))
         .append("</div></div>");

        h.append("<h2>Hastane Acil Servis Kapasiteleri</h2><table><thead><tr>"
               + "<th>Hastane</th><th>Bölge</th><th>Doluluk</th><th>Boş Yatak</th><th>Telefon</th></tr></thead><tbody>");
        for (Hastane hs : hastaneler) {
            int yuzde = hs.dolulukYuzdesi();
            String renk = yuzde >= 85 ? "red" : (yuzde >= 60 ? "amber" : "green");
            h.append("<tr><td><b>").append(htmlTemizle(hs.getAd())).append("</b></td><td>")
             .append(htmlTemizle(hs.getBolge().getAd())).append("</td><td style='width:220px'>"
                     + "<div class='bar-row'><div class='bar-track'><div class='bar-fill ").append(renk)
             .append("' style='width:").append(yuzde).append("%'></div></div><span>")
             .append(hs.getDoluYatak()).append("/").append(hs.getToplamYatak()).append("</span></div></td><td>")
             .append(hs.bosYatak()).append("</td><td>").append(htmlTemizle(hs.getTelefon())).append("</td></tr>");
        }
        h.append("</tbody></table>");

        h.append("<h2>Ekip Türüne Göre Müdahale Performansı</h2><table><thead><tr>"
               + "<th>Ekip Türü</th><th>Toplam Görev</th><th>Ort. Varış (dk)</th><th>Ort. Mesafe (km)</th></tr></thead><tbody>");
        for (IstatistikDao.EkipTuruPerformansi p : ekipPerf) {
            h.append("<tr><td><b>").append(htmlTemizle(p.tur().getEtiket())).append("</b></td><td>")
             .append(p.gorevSayisi()).append("</td><td>").append(String.format("%.1f", p.ortVarisDk()))
             .append("</td><td>").append(String.format("%.1f km", p.ortMesafeKm())).append("</td></tr>");
        }
        h.append("</tbody></table>");

        h.append("<h2>Olay Kayıtları</h2><table><thead><tr>"
               + "<th>#</th><th>Tür</th><th>Öncelik</th><th>Bölge</th><th>Durum</th><th>Tarih</th><th>Açıklama</th></tr></thead><tbody>");
        for (Olay o : olaylar) {
            h.append("<tr><td>#").append(o.getId()).append("</td><td>")
             .append(htmlTemizle(o.getTur().getEtiket())).append("</td><td><span class='pill p-")
             .append(o.getOncelik().name()).append("'>").append(htmlTemizle(o.getOncelik().getEtiket()))
             .append("</span></td><td>").append(htmlTemizle(o.getBolge().getAd())).append("</td><td>")
             .append(htmlTemizle(o.getDurum().getEtiket())).append("</td><td>")
             .append(ZamanUtil.tarihSaat(o.getOlusturmaZamani())).append("</td><td>")
             .append(htmlTemizle(o.getAciklama())).append("</td></tr>");
        }
        h.append("</tbody></table></div></div></body></html>");

        Files.writeString(hedef, h.toString(), StandardCharsets.UTF_8);
    }

    /** Tatbikat operasyon karnesini tek sayfalik yazdirilabilir HTML5 rapor olarak yazar. */
    public void karneHtmlYaz(DepremTatbikatiServisi.OperasyonKarnesi karne, Path hedef) throws IOException {
        if (karne == null) {
            throw new IllegalArgumentException("Kaydedilecek operasyon karnesi bulunamadı.");
        }
        String notRenk = switch (karne.harfNotu()) {
            case "A+" -> "#10b981";
            case "A" -> "#0ea5e9";
            case "B+" -> "#eab308";
            case "B" -> "#f97316";
            default -> "#ef4444";
        };
        StringBuilder h = new StringBuilder();
        h.append("""
                <!DOCTYPE html>
                <html lang="tr">
                <head>
                <meta charset="UTF-8">
                <title>112 Operasyon Karnesi</title>
                <style>
                  body { font-family: 'Segoe UI', Arial, sans-serif; background: #0b111e; color: #f1f5f9; margin: 0; padding: 28px; }
                  .card { max-width: 820px; margin: auto; background: #10192a; border: 1px solid #1f2e48; border-radius: 14px; padding: 28px; }
                  .hero { display: flex; justify-content: space-between; align-items: center; border-bottom: 1px solid #1f2e48; padding-bottom: 20px; margin-bottom: 22px; }
                  .grade { width: 84px; height: 84px; border-radius: 50%; display: flex; align-items: center; justify-content: center; font-size: 34px; font-weight: 800; color: #fff; }
                  .grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 14px; margin-bottom: 20px; }
                  .metric { background: #0c1422; border: 1px solid #1f2e48; border-radius: 10px; padding: 14px; }
                  .m-lbl { font-size: 11px; color: #94a3b8; text-transform: uppercase; font-weight: 700; }
                  .m-val { font-size: 22px; font-weight: 800; margin-top: 6px; color: #38bdf8; }
                  .note { background: #0c1422; border-left: 4px solid #38bdf8; padding: 14px 16px; border-radius: 8px; line-height: 1.5; }
                  .btn { background: #2563eb; color: #fff; border: none; padding: 10px 16px; border-radius: 8px; font-weight: 700; cursor: pointer; margin-top: 18px; }
                  @media print { body { background: #fff; color: #0f172a; } .card { background: #fff; border-color: #cbd5e1; } .metric, .note { background: #f8fafc; border-color: #cbd5e1; } .btn { display: none; } }
                </style>
                </head>
                <body><div class="card">
                """);
        h.append("<div class='hero'><div>"
               + "<div style='font-size:12px;color:#38bdf8;font-weight:700;letter-spacing:1px'>112 AFET KRİZ KOORDİNASYON MERKEZİ</div>"
               + "<h1 style='margin:6px 0 4px;font-size:24px'>Operasyon Karnesi: ").append(htmlTemizle(karne.senaryoAdi())).append("</h1>"
               + "<div style='font-size:13px;color:#94a3b8'>Rapor Zamanı: ").append(ZamanUtil.tarihSaat(LocalDateTime.now()))
               .append(" • Toplam Süre: ").append(karne.toplamSureSn()).append(" sn • Puan: <b>")
               .append(karne.basariPuani()).append("/100</b></div></div>"
               + "<div class='grade' style='background:").append(notRenk).append("'>")
               .append(htmlTemizle(karne.harfNotu())).append("</div></div>");

        h.append("<div class='grid'>")
         .append(karneKutuHtml("Çözülen Olay", karne.cozulenOlay() + " / " + karne.toplamOlay()))
         .append(karneKutuHtml("Kurtarılan / Etkilenen", karne.kurtarilanKisi() + " kişi"))
         .append(karneKutuHtml("Tahliye Edilen Bina", karne.tahliyeBina() + " bina"))
         .append(karneKutuHtml("Görev Alan Ekip", karne.gorevAlanEkipSayisi() + " birim"))
         .append(karneKutuHtml("Ort. Varış Süresi", String.format("%.1f sn", karne.ortVarisSn())))
         .append(karneKutuHtml("En Hızlı Birim", karne.enHizliEkip()))
         .append("</div>");

        h.append("<div class='note'><b>Değerlendirme:</b> ").append(htmlTemizle(karne.yorum()))
         .append("<br><span style='color:#94a3b8;font-size:12px'>Toplam Katedilen Saha Mesafesi: ")
         .append(String.format("%.1f km", karne.toplamMesafeKm())).append("</span></div>");
        h.append("<button class='btn' onclick='window.print()'>Yazdır / PDF Kaydet</button>");
        h.append("</div></body></html>");
        Files.writeString(hedef, h.toString(), StandardCharsets.UTF_8);
    }

    private String karneKutuHtml(String baslik, String deger) {
        return "<div class='metric'><div class='m-lbl'>" + htmlTemizle(baslik)
             + "</div><div class='m-val'>" + htmlTemizle(deger) + "</div></div>";
    }

    private String kpiHtml(String baslik, String deger, String sinif) {
        return "<div class='kpi " + sinif + "'><div class='kpi-title'>" + baslik
             + "</div><div class='kpi-val'>" + deger + "</div></div>";
    }

    private String barListHtml(Map<String, Integer> veri, String renkSinifi) {
        int max = veri.values().stream().mapToInt(Integer::intValue).max().orElse(1);
        if (max == 0) max = 1;
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : veri.entrySet()) {
            int y = (int) Math.round((e.getValue() * 100.0) / max);
            sb.append("<div class='bar-row'><span class='bar-label'>").append(htmlTemizle(e.getKey()))
              .append("</span><div class='bar-track'><div class='bar-fill ").append(renkSinifi)
              .append("' style='width:").append(y).append("%'></div></div><b>").append(e.getValue()).append("</b></div>");
        }
        return sb.toString();
    }

    private String htmlTemizle(String s) {
        if (s == null) return "-";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private String csvTemizle(String s) {
        if (s == null) return "";
        String temiz = s.replace("\r", " ").replace("\n", " ").replace("\"", "\"\"");
        return temiz.contains(";") ? "\"" + temiz + "\"" : temiz;
    }
}
