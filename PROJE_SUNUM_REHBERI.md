# 112 Afet Kriz Koordinasyon Merkezi — 5 Dakikalık Sunum Rehberi

Bu rehber, 5 dakikalık canlı demoda jüri / öğretim üyesi karşısında en yüksek etkiyi bırakacak şekilde hazırlanmıştır. Uygulama içinde sağ üstteki mor **`5 Dk Sunum`** butonuna basarak bu akıştaki tüm sahneleri kronometre eşliğinde **tek tıkla** oynatabilirsin.

---

## Dakika Dakika Sunum Akışı (Toplam 5:00)

### 0:00 – 0:45 | Giriş & OOP Mimarisi
- **Açılış:** *"Projemiz İstanbul ölçekli bir 112 Afet Kriz Koordinasyon ve Ekip Yönlendirme Merkezi. Java 17, Swing Graphics2D ve MySQL 8.x üzerinde MVC/Service/DAO katmanlarıyla geliştirildi."*
- **Göster:** Giriş ekranından tek tıkla **Yönetici** olarak gir. Sol komuta menüsünü, üstteki 5 canlı KPI kartını ve İstanbul Uydu Haritasını (6 gerçek orman kuşağı, 8 hastane `H`, 8 toplanma alanı `T` çadırları) kısaca tanıt.

### 0:45 – 1:30 | Sahne 1: Dinamik Dijkstra, Köprü Kapanması & Canlı Trafik
- **`5 Dk Sunum` → `Kadıköy İhbarı Aç`:** İhbarın öncelik kuyruğuna (`PriorityQueue`) alındığını ve `Dijkstra` algoritmasıyla en yakın ekibin 15 Temmuz Köprüsü üzerinden yönlendirildiğini göster.
- **Tıkla → `15 Temmuz Köprüsünü Kapat`:** Araç hareket halindeyken köprüyü kapat; aracın anında Avrasya Tüneli alternatif rotasına saptığını telsizdeki `[ROTA DEĞİŞTİ]` loguyla göster.
- **Tıkla → `Yoğun Trafik Aç`:** Harita altındaki/üstündeki `Ortam: Yoğun Trafik` modu ile E-5, TEM ve 15 Temmuz kenar ağırlıklarının **x2.2** artarak Dijkstra maliyetlerini canlı değiştirdiğini vurgula.

### 1:30 – 2:45 | Sahne 2: Hızlı Deprem + Tsunami + Toplanma & Operasyon Karnesi
- **Tıkla → `Kadıköy Mw 7.0 Deprem + Tsunami Başlat (2x)`** veya **`Boğaz KBRN Kazası`:**
  - Sismik zayıflama modeliyle yıkık/ağır hasarlı binaların haritada işaretlendiğini,
  - Mw >= 6.4 sarsıntıda **Enerji / Doğalgaz / GSM Altyapı** kesintisi & İGDAŞ uzaktan vana kapatmayı + **Keşif İHA** FLIR termal taramasını,
  - `4 sn` sonra ekrana gelen 2 seçenekli **Kriz Komutanı Karar Kartını** (A/B kararı Karnede +puan verir),
  - Yolların **BFS bağlantılılık kontrolü** ile güvenli kapatılıp iş makinelerinin gönderildiğini ve **Boğaz KBRN** kazasında deniz trafiğinin durup bariyer serildiğini,
  - `3.5 sn` sonra Marmara'dan kıyı ilçelerine vuran **Tsunami dalga animasyonunu**,
  - Üst çubuktan **Vatandaş 112** telefon simülatörünü açıp gömülü HTTP sunucu (`localhost:8112`) üzerinden gerçek `POST /api/ihbar` atmayı göster!
- **Bitiş Şovu:** Tatbikat otomatik bitince **Operasyon Karnesi** penceresi açılır (A+ / A notu, ortalama varış süresi, kurtarılan kişi). Sol menüden **Toplanma Alanları** sekmesine geçip tahliye edilen vatandaşların çadır alanlarına yerleştiğini göster.

### 2:45 – 4:00 | Sahne 3: Kundaklama Orman Yangını + Denizden Su İkmali + Poyraz
- **Tıkla → `Poyraz + Belgrad Kundaklama Başlat (2x)`:**
  - Sebep `KUNDAKLAMA` olduğu için `OrmanYanginiOlayi`'nın polimorfik olarak **Polis** ekibini de otomatik eklediğini,
  - **Yangın Uçağının** 1. sorti sonrası **`SU_IKMALI` (Karadeniz üzerinden 6.000 L amfibik su alma)** animasyonunu yapıp 2. sortiye döndüğünü,
  - `Fırtına & Poyraz (58 km/sa)` nedeniyle yangının ~5.5 sn sonra komşu Şamlar Ormanına sıçradığını,
  - Ağır görevden dönen birimlerin kısa süreli **`BAKIMDA`** durumuna geçip otomatik `MUSAIT` olduğunu göster.

### 4:00 – 5:00 | Sahne 4: MySQL Trigger, Stored Procedure & Raporlama
- **Tıkla → `MySQL Trigger Logları`:** Bir olaya çift tıkla ve **Olay Zaman Çizelgesi** sekmesini aç. *"Bu satırları Java yazmadı, MySQL `trg_olay_eklendi` ve `trg_olay_durum_log` trigger'ları doğrudan veritabanında üretti"* diye canlı kanıtla.
- **Tıkla → `Kadıköy Stored Proc`:** `sp_bolge_ozet` prosedürünün `CallableStatement` ile nasıl çağrıldığını göster.
- **Kapanış:** `İstatistik & Rapor` veya Operasyon Karnesi üzerinden **HTML / PDF Rapor** çıktısını açıp sunumu bitir.

---

## Hoca Sorarsa Hangi Sınıf / Tablo? (Hızlı Cevap Kartı)

| Konu / Soru | Projedeki Tam Karşılığı |
|---|---|
| **Soyutlama & Kalıtım** | `Ekip` (abstract) → 15 alt sınıf (`KesifIhaEkibi`, `KbrnEkibi`, `EnerjiAltyapiEkibi`, `YanginUcagiEkibi`...); `Olay` (abstract) → 8 alt sınıf (`DepremOlayi`, `TsunamiOlayi`, `OrmanYanginiOlayi`, `KbrnDenizKazasiOlayi`...); `TemelDao` (abstract) |
| **Arayüzler (Interface)** | `Yonlendirilebilir`, `Raporlanabilir`, `Dao<T, ID>`, `SimulasyonDinleyici`, `SatirEslestirici<R>` |
| **Polimorfizm** | `Olay.gerekliEkipler()` (ör. `OrmanYanginiOlayi` kundaklama ise `POLIS`, `KbrnDenizKazasiOlayi` `KBRN` + `SAHIL_GUVENLIK` + `KESIF_IHA` ister), `Ekip.hastaNakliYaparMi()`, `Ekip.karayolundanBagimsizMi()`, `Ekip.mudahaleBitisMesaji()` |
| **Tasarım Desenleri** | **Singleton:** `VeritabaniBaglantisi` • **Factory:** `EkipFabrikasi`, `OlayFabrikasi` • **DAO:** 11 tablo (`toplanma_alanlari` dahil) • **Observer:** `SimulasyonDinleyici` • **DI:** `UygulamaBaglami` • **State Machine:** `EkipDurumu` ve `SimulasyonServisi.Faz` (`SU_IKMALI`, `ALTYAPI_ONARIM` dahil) |
| **Client-Server & Ses (TTS)** | `VatandasSunucuServisi`: JDK gömülü `com.sun.net.httpserver.HttpServer` (`/` mobil HTML, `/api/bolgeler`, `/api/ihbar`, `/api/durum/{id}`) + `VatandasIhbarSimDialog` (`java.net.http.HttpClient`); `SesUtil.telsizAnonsuOku` Windows OneCore WinRT (`Microsoft Tolga tr-TR`) Türkçe seslendirme; `KrizKararServisi` (7 sürpriz A/B karar kartı) |
| **Veri Yapıları & Algoritmalar** | **Graf + Dinamik Ağırlıklı Dijkstra (`O((V+E) log V)`):** `RotaHesaplayici` (kapalı yollar + `OrtamKosulu` trafik/fırtına katsayıları) • **Kısıtlı Dijkstra:** `HastaneServisi` (boş yataklı en yakın hastane) • **PriorityQueue:** `YonlendirmeServisi` (acil triyaj) • **BFS:** `DepremTatbikatiServisi.grafBagliMi()` (yol kapatmada graf kopmazlığı) |
| **Multithreading & Eşzamanlılık** | `SimulasyonServisi` (`ScheduledExecutorService`, `synchronized(kilit)`, `CopyOnWriteArrayList`, `ConcurrentHashMap`) ve `SwingUtilities.invokeLater` ile EDT güvenliği |
| **SQL / MySQL 8.x Özellikleri** | 11 ilişkisel InnoDB tablo (`FOREIGN KEY`, `CHECK`), `VIEW` (`v_olay_ozet`), 2 `TRIGGER` (`trg_olay_eklendi`, `trg_olay_durum_log`), `STORED PROCEDURE` (`sp_bolge_ozet` + `CallableStatement`), otomatik şema güncelleme (`SemaGuncelleyici`), SHA-256 şifreleme (`SifreUtil`) |
| **Dosya I/O** | `RaporServisi`: `.txt`, UTF-8 BOM'lu `.csv` (Excel uyumlu) ve yazdırılabilir HTML5 Kriz Raporu / Operasyon Karnesi |
