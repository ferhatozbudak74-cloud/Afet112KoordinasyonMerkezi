# 112 Afet Kriz Koordinasyon & Ekip Yönlendirme Merkezi

MySQL Workbench + Eclipse (Java Swing + JDBC) kurulum ve çalıştırma rehberi.

---

## 1. MySQL Veritabanını Kurma (MySQL Workbench)

1. **MySQL Workbench**'i açın ve yerel sunucunuza bağlanın (`Local instance MySQL...`).
2. Üst menüden **File → Open SQL Script...** tıklayın.
3. Proje klasöründeki `veritabani/afet112.sql` dosyasını seçin.
4. Üstteki **yıldırım (Execute)** ikonuna basın (`Ctrl+Shift+Enter`).
5. Sol taraftaki **Schemas** bölümünü yenileyin; `afet112` veritabanı (7 tablo + 1 view + örnek veriler) oluşmuş olacaktır.

---

## 2. Veritabanı Şifresini Ayarlama

`src/db.properties` dosyasını açıp MySQL kullanıcı adı ve şifrenizi yazın:

```properties
db.url=jdbc:mysql://localhost:3306/afet112?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Istanbul&characterEncoding=UTF-8
db.kullanici=root
db.sifre=SIZIN_MYSQL_SIFRENIZ
```

---

## 3. MySQL JDBC Sürücüsünü (Connector/J) İndirme

1. https://dev.mysql.com/downloads/connector/j/ adresine gidin.
2. **Select Operating System** kısmından **Platform Independent** seçin ve `.zip` dosyasını indirin ("No thanks, just start my download" diyerek giriş yapmadan indirebilirsiniz).
3. İnen ZIP içindeki `mysql-connector-j-9.x.x.jar` (veya `8.x.x.jar`) dosyasını projenin `lib/` klasörüne kopyalayın.

---

## 4. Eclipse'te Projeyi Açma ve Çalıştırma

1. Eclipse'i açın.
2. **File → Import → General → Existing Projects into Workspace** seçin.
3. **Select root directory** olarak bu proje klasörünü (`Afet112KoordinasyonMerkezi`) seçin ve **Finish**'e basın.
4. Package Explorer'da projeye sağ tıklayıp **Refresh (`F5`)** yapın.
5. `lib/` klasörünün altındaki `mysql-connector-j-....jar` dosyasına sağ tıklayın → **Build Path → Add to Build Path**.
6. `src/afet112/Main.java` dosyasına sağ tıklayın → **Run As → Java Application**.

> **Not:** Eclipse'te kırmızı hata görürseniz proje üzerinde sağ tık → **Properties → Java Compiler** kısmında Compiler compliance level'ın **17 veya üzeri** (bilgisayarınızda JDK 27 yüklü) olduğundan emin olun.

---

## 5. Hazır Giriş Hesapları

| Rol | Kullanıcı Adı | Şifre | Yetki |
|---|---|---|---|
| **Yönetici** | `admin` | `admin123` | Tüm ekranlar + Kullanıcı Yönetimi |
| **Operatör** | `operator` | `112112` | İhbar, Yönlendirme, Ekip, İstatistik |

*(Giriş ekranındaki "Yönetici Doldur" / "Operatör Doldur" butonlarıyla tek tıkla doldurabilirsiniz.)*

---

## 6. Sunumda Hocaya Anlatabileceğin Teknik Özellikler

- **Katmanlı Mimari:** `model` / `dao` / `db` / `service` / `exception` / `util` / `gui`
- **OOP & Kalıtım & Polimorfizm:**
  - `Ekip` (abstract) → `AmbulansEkibi`, `ItfaiyeEkibi`, `AramaKurtarmaEkibi`, `PolisEkibi`
  - `Olay` (abstract) → `DepremOlayi`, `YanginOlayi`, `TrafikKazasiOlayi`, `SelOlayi`, `SaglikOlayi`
  - Her olay türü `gerekliEkipler()`, `temelMudahaleSuresiSn()` ve `getGuvenlikTalimati()` metodunu polimorfik uygular.
- **Tasarım Desenleri:** Singleton (`VeritabaniBaglantisi`), Factory (`EkipFabrikasi`, `OlayFabrikasi`), DAO (`TemelDao`, `Dao<T, ID>`), Observer (`SimulasyonDinleyici`), Template Method (`Olay.mudahaleSuresiSn()`).
- **Algoritma & Veri Yapıları:**
  - **Dinamik Dijkstra En Kısa Yol Algoritması** (`RotaHesaplayici`): İstanbul ilçelerini graf olarak modeller. Haritada herhangi bir köprü/tünel/yola tıklayıp kapattığınızda Dijkstra anında alternatif en kısa rotayı hesaplar.
  - **PriorityQueue (Triyaj):** Müsait ekip olmadığında olayları öncelik puanına ve saatine göre kuyrukta bekletir; ekip merkeze döndüğünde otomatik yönlendirir.
- **Multithreading & Ses:** `SimulasyonServisi` arka plan thread'inde (`ScheduledExecutorService`) ekiplerin gidiş, müdahale ve dönüş fazlarını gerçek zamanlı simüle eder. `SesUtil` saf Java (`javax.sound.sampled`) ile kritik ihbarlarda 112 uyarı sesi üretir.
- **Veritabanı & SQL (İleri Seviye):**
  - 8 ilişkisel tablo (`bolgeler`, `bolge_baglantilari`, `kullanicilar`, `ekipler`, `personel`, `olaylar`, `gorevlendirmeler`, `olay_loglari`), 1 `VIEW` (`v_olay_ozet`).
  - **MySQL Trigger (`trg_olay_eklendi`, `trg_olay_durum_log`):** Olay durum geçişlerini otomatik olarak `olay_loglari` tablosuna yazar.
  - **MySQL Stored Procedure (`sp_bolge_ozet`) + `CallableStatement`:** İlçe bazlı istatistik özetini prosedür üzerinden çeker.
  - Tüm sorgularda `PreparedStatement`, SHA-256 şifre hashleme, `JOIN` + `GROUP BY` + `AVG` + `SUM` + `TIMESTAMPDIFF`.
- **Özel İstisnalar (Custom Exceptions):** `MusaitEkipYokException`, `GecersizVeriException`, `KimlikDogrulamaException`, `VeritabaniException`.
- **Dosya I/O:** Gün sonu metin raporu (`.txt`), tek olay raporu (`.txt`) ve Excel uyumlu (UTF-8 BOM) `.csv` dışa aktarma.
- **Canlı Demo Özelliği:**
  - Üst bardaki **"Deprem Tatbikatı"** butonuyla tek tıkla 6 eş zamanlı olay başlatıp tüm ekiplerin ve triyaj kuyruğunun çalışmasını canlı gösterebilirsiniz.
  - Haritada bir köprüye/yola tıklayarak kapatıp yeni ihbarlarda rotanın nasıl değiştiğini gösterebilirsiniz.
  - Haritada bir ilçeye tıklayarak o ilçede hızlı ihbar açabilir veya Stored Procedure özetini görebilirsiniz.
