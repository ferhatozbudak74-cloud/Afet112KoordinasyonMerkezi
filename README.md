# 112 Afet Kriz Koordinasyon & Ekip Yönlendirme Merkezi

İstanbul ölçekli gerçek zamanlı afet simülasyonu, dinamik ekip yönlendirme ve kriz yönetim merkezi projesi. Harici görsel/web çerçevesi kullanmadan **saf Java 17**, **Swing `Graphics2D`**, **gömülü HTTP istemci-sunucu (`HttpServer` + `HttpClient`)** ve **MySQL 8.x (JDBC)** üzerinde geliştirilmiştir.

---

## Öne Çıkan Özellikler

- **Canlı İnteraktif İstanbul Haritası (`Uydu`, `Radar 360° Süpürme`, `Aydınlık`):**
  - Yakınlaştırma / gezme (`Zoom & Pan`), 15 ilçe, 8 hastane (`H`), 8 acil toplanma alanı (`T`), 6 gerçek İstanbul orman kuşağı ve hasarlı/yıkık bina ikonları.
  - Yola tıklayarak anında yol/köprü kapatıp açma; araçların hareket halindeyken canlı **Dijkstra** rotasına sapması.
  - **Ortam Şeridi (`Normal`, `Yoğun Trafik`, `Fırtına & Poyraz`):** Trafik ve rüzgarın kenar maliyetlerine ve yangın sıçramasına canlı etkisi.
- **Çoklu Afet Tatbikatları & Sinematik Katmanlar:**
  - **Deprem Tatbikatı:** Sismik zayıflama modeli, BFS bağlantılılık kontrollü yol kapatma, otomatik artçı sarsıntı ve zincirleme **Marmara Tsunami** dalgası.
  - **Orman Yangını:** Kundaklama, mangal, cam şişe, yıldırım ve anız sebeplerine göre polimorfik ekip seçimi; Yangın Uçağı `SU_IKMALI` (Karadeniz/Marmara'dan su alma) döngüsü.
  - **İstanbul Boğazı Gemi Kazası & KBRN:** Boğaz gemi trafiğinin durdurulması, petrol/kimyasal yayılımı ve turuncu deniz bariyeri.
  - **Keşif İHA (FLIR) & Enerji/Doğalgaz/GSM Altyapı SCADA:** Termal tarama konisi, büyük depremlerde elektrik/GSM kesintisi ve uzaktan İGDAŞ vana kapatma + `ALTYAPI_ONARIM`.
- **7 Senaryolu Sürpriz "Kriz Komutanı" Karar Kartları (A/B):** Tatbikat sırasında beklenmedik olaylar için 2 seçenekli acil karar pencereleri çıkar; seçimlerin saha akışını ve tatbikat sonu **Operasyon Karnesi** puanını etkiler.
- **Vatandaş "112 Acil" Web & Telefon Simülatörü:** Gömülü `VatandasSunucuServisi` (`http://localhost:8112/`) üzerinden tarayıcıdan veya masaüstü telefon simülatöründen gerçek `POST /api/ihbar` ve `GET /api/durum/{id}` takibi.
- **Türkçe Sesli Telsiz Anonsu:** Windows yerleşik `Windows.Media.SpeechSynthesis` (`Microsoft Tolga tr-TR`) ile kritik telsiz anonsları.

---

## OOP, Mimari & Veritabanı Yapısı

- **Polimorfizm & Kalıtım:**
  - Soyut `Ekip` sınıfından türeyen **15 uzman ekip türü** (67 saha birimi).
  - Soyut `Olay` sınıfından türeyen **8 olay türü** (`DEPREM`, `YANGIN`, `TRAFIK_KAZASI`, `SEL`, `SAGLIK`, `TSUNAMI`, `ORMAN_YANGINI`, `KBRN_DENIZ_KAZASI`).
- **Tasarım Desenleri:** Singleton (`VeritabaniBaglantisi`), Factory (`EkipFabrikasi`, `OlayFabrikasi`), DAO (`TemelDao`), Observer (`SimulasyonDinleyici`), Dependency Injection (`UygulamaBaglami`), State Machine (`EkipDurumu`, `SimulasyonServisi.Faz`).
- **MySQL 8.x:** **11 ilişkisel InnoDB tablo**, `VIEW` (`v_olay_ozet`), **2 `TRIGGER`** (`trg_olay_eklendi`, `trg_olay_durum_log`), **`STORED PROCEDURE`** (`sp_bolge_ozet` + `CallableStatement`), `SHA-256` şifreleme (`SifreUtil`).

---

## Kurulum ve Çalıştırma (Eclipse + MySQL)

1. **Veritabanını Oluşturun:**
   MySQL Workbench üzerinde [`veritabani/afet112.sql`](veritabani/afet112.sql) dosyasını açıp çalıştırın (`afet112` şemasını, tabloları, trigger'ları ve örnek verileri kurar).
2. **Bağlantı Dosyasını Hazırlayın:**
   [`src/db.properties.example`](src/db.properties.example) dosyasını `src/db.properties` adıyla kopyalayın ve kendi MySQL kullanıcı adı/şifrenizi yazın.
3. **Eclipse ile Çalıştırın:**
   - **File → Import → Existing Projects into Workspace** ile proje klasörünü açın.
   - `lib/` klasöründeki MySQL JDBC sürücüsünün Build Path'e ekli olduğundan emin olun.
   - `afet112.Main` sınıfını çalıştırın.

### Hazır Giriş Hesapları
| Rol | Kullanıcı Adı | Şifre | Yetki |
|---|---|---|---|
| **Yönetici** | `admin` | `admin123` | Tüm ekranlar + Kullanıcı yönetimi |
| **Operatör** | `operator` | `112112` | Saha operasyon, harita, ihbar ve tatbikatlar |

---

## Proje Dokümanları
- Kurulum adımları: [`KURULUM_ECLIPSE.md`](KURULUM_ECLIPSE.md)
- UML & ER diyagramları: [`PROJE_MIMARI_DIYAGRAMLAR.md`](PROJE_MIMARI_DIYAGRAMLAR.md)
- 5 dakikalık canlı sunum rehberi: [`PROJE_SUNUM_REHBERI.md`](PROJE_SUNUM_REHBERI.md)
