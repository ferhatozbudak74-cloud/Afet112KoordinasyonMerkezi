# 112 Afet Kriz Koordinasyon Merkezi — Mimari & Diyagramlar

Bu dokümandaki Mermaid diyagramlarını GitHub'da, VS Code'da, Notion'da veya [mermaid.live](https://mermaid.live) üzerinde PNG/SVG görsele çevirip proje raporuna ve sunum slaytlarına ekleyebilirsin.

---

## 1. UML Sınıf Diyagramı (OOP, Kalıtım, Polimorfizm & Tasarım Desenleri)

```mermaid
classDiagram
    direction TB

    class Yonlendirilebilir {
        <<interface>>
        +musaitMi() boolean
        +goreveAta(Olay) void
        +olayYerineVar() void
        +gorevBitir() void
        +merkezeDon() void
    }

    class Raporlanabilir {
        <<interface>>
        +raporOlustur() String
    }

    class Ekip {
        <<abstract>>
        -int id
        -String kod
        -Bolge merkezBolge
        -Bolge konumBolge
        -EkipDurumu durum
        +getTur()* EkipTuru
        +getHizKatsayisi()* double
        +getEkipmanBilgisi()* String
        +hastaNakliYaparMi() boolean
        +havaAraciMi() boolean
        +denizAraciMi() boolean
        +yolAcabilirMi() boolean
        +bakimaAl() void
        +bakimdanCikar() void
    }

    class AmbulansEkibi
    class ItfaiyeEkibi
    class AramaKurtarmaEkibi
    class PolisEkibi
    class AfadLojistikTirEkibi
    class UmkeEkibi
    class HelikopterEkibi
    class IsMakinesiEkibi
    class SahilGuvenlikEkibi
    class SuAltiKurtarmaEkibi
    class YanginUcagiEkibi
    class OrmanArazozEkibi
    class KesifIhaEkibi
    class KbrnEkibi
    class EnerjiAltyapiEkibi
    class EkipFabrikasi {
        <<Factory>>
        +olustur(EkipTuru, int, String, Bolge) Ekip
    }

    Yonlendirilebilir <|.. Ekip
    Raporlanabilir <|.. Ekip
    Ekip <|-- AmbulansEkibi
    Ekip <|-- ItfaiyeEkibi
    Ekip <|-- AramaKurtarmaEkibi
    Ekip <|-- PolisEkibi
    Ekip <|-- AfadLojistikTirEkibi
    Ekip <|-- UmkeEkibi
    Ekip <|-- HelikopterEkibi
    Ekip <|-- IsMakinesiEkibi
    Ekip <|-- SahilGuvenlikEkibi
    Ekip <|-- SuAltiKurtarmaEkibi
    Ekip <|-- YanginUcagiEkibi
    Ekip <|-- OrmanArazozEkibi
    Ekip <|-- KesifIhaEkibi
    Ekip <|-- KbrnEkibi
    Ekip <|-- EnerjiAltyapiEkibi
    EkipFabrikasi ..> Ekip : uretir

    class Olay {
        <<abstract>>
        -int id
        -OncelikSeviyesi oncelik
        -Bolge bolge
        -OlayDurumu durum
        -int etkilenenKisi
        +getTur()* OlayTuru
        +gerekliEkipler()* List~EkipTuru~
        +getGuvenlikTalimati()* String
        +mudahaleSuresiSn() int
        +compareTo(Olay) int
    }

    class DepremOlayi
    class YanginOlayi
    class TrafikKazasiOlayi
    class SelOlayi
    class SaglikOlayi
    class TsunamiOlayi
    class OrmanYanginiOlayi {
        -YanginSebebi sebep
        +gerekliEkipler() List~EkipTuru~
    }
    class KbrnDenizKazasiOlayi {
        +gerekliEkipler() List~EkipTuru~
    }
    class OlayFabrikasi {
        <<Factory>>
        +olustur(OlayTuru) Olay
    }

    Raporlanabilir <|.. Olay
    Olay <|-- DepremOlayi
    Olay <|-- YanginOlayi
    Olay <|-- TrafikKazasiOlayi
    Olay <|-- SelOlayi
    Olay <|-- SaglikOlayi
    Olay <|-- TsunamiOlayi
    Olay <|-- OrmanYanginiOlayi
    Olay <|-- KbrnDenizKazasiOlayi
    OlayFabrikasi ..> Olay : uretir

    class AltyapiDurumu
    class KrizKarari
    class AltyapiServisi
    class KrizKararServisi
    class VatandasSunucuServisi {
        <<HttpServer>>
        +baslat(int) int
        +durdur() void
    }

    class OrtamKosulu {
        <<enumeration>>
        NORMAL
        YOGUN_TRAFIK
        FIRTINA_POYRAZ
    }
    class IstanbulOrmani {
        <<enumeration>>
        BELGRAD
        SAMLAR
        BEYKOZ
        ALEMDAG
        AYDOS
        OMERLI
    }
    class YanginSebebi {
        <<enumeration>>
        KUNDAKLAMA
        MANGAL_PIKNIK
        CAM_SISE
        ANIZ_SIGARA
        YILDIRIM
    }
    class HasarliBina
    class ToplanmaAlani

    OrmanYanginiOlayi --> YanginSebebi
    OrmanYanginiOlayi ..> IstanbulOrmani

    class Dao~T, ID~ {
        <<interface>>
        +tumunuGetir() List~T~
        +idIleGetir(ID) Optional~T~
        +ekle(T) T
        +guncelle(T) void
        +sil(ID) void
    }

    class TemelDao {
        <<abstract>>
        #sorgula(String, SatirEslestirici, Object...) List
        #calistir(String, Object...) int
        #ekleVeIdAl(String, Object...) int
    }

    Dao <|.. EkipDao
    Dao <|.. OlayDao
    Dao <|.. HastaneDao
    Dao <|.. ToplanmaAlaniDao
    TemelDao <|-- EkipDao
    TemelDao <|-- OlayDao
    TemelDao <|-- HastaneDao
    TemelDao <|-- HasarliBinaDao
    TemelDao <|-- ToplanmaAlaniDao
    TemelDao <|-- OlayLogDao
    TemelDao <|-- IstatistikDao
```

---

## 2. Veritabanı ER Diyagramı (11 İlişkisel Tablo + View + 2 Trigger + Stored Procedure)

```mermaid
erDiagram
    BOLGELER ||--o{ BOLGE_BAGLANTILARI : "bolge1_id / bolge2_id"
    BOLGELER ||--o{ EKIPLER : "merkez / konum"
    BOLGELER ||--o{ HASTANELER : "bulunur"
    BOLGELER ||--o{ TOPLANMA_ALANLARI : "hizmet_verir"
    BOLGELER ||--o{ OLAYLAR : "gerceklesir"
    BOLGELER ||--o{ HASARLI_BINALAR : "konumlanir"
    EKIPLER ||--o{ PERSONEL : "calisir"
    KULLANICILAR ||--o{ OLAYLAR : "kaydeder"
    OLAYLAR ||--o{ GOREVLENDIRMELER : "atanir"
    EKIPLER ||--o{ GOREVLENDIRMELER : "gorev_alir"
    HASTANELER ||--o{ GOREVLENDIRMELER : "nakil_edilir"
    OLAYLAR ||--o{ OLAY_LOGLARI : "MySQL Trigger"
    OLAYLAR ||--o{ HASARLI_BINALAR : "deprem_enkazi"

    BOLGELER {
        int id PK
        varchar ad UK
        int x
        int y
        int nufus
    }
    BOLGE_BAGLANTILARI {
        int bolge1_id PK,FK
        int bolge2_id PK,FK
        decimal mesafe_km
        varchar aciklama
        tinyint kapali
    }
    HASTANELER {
        int id PK
        varchar ad UK
        int bolge_id FK
        int toplam_yatak
        int dolu_yatak
        varchar telefon
    }
    TOPLANMA_ALANLARI {
        int id PK
        varchar ad UK
        int bolge_id FK
        decimal harita_x
        decimal harita_y
        int kapasite
        int dolu_kisi
        int cadir_sayisi
    }
    HASARLI_BINALAR {
        int id PK
        int olay_id FK
        int bolge_id FK
        varchar bina_adi
        int kat_sayisi
        decimal harita_x
        decimal harita_y
        varchar durum
        int mahsur_kisi
    }
    EKIPLER {
        int id PK
        varchar kod UK
        varchar tur
        int merkez_bolge_id FK
        int konum_bolge_id FK
        varchar durum
        tinyint aktif
    }
    PERSONEL {
        int id PK
        varchar ad_soyad
        varchar unvan
        varchar telefon
        int ekip_id FK
    }
    KULLANICILAR {
        int id PK
        varchar kullanici_adi UK
        char sifre_hash
        varchar ad_soyad
        varchar rol
    }
    OLAYLAR {
        int id PK
        varchar tur
        varchar oncelik
        int bolge_id FK
        int etkilenen_kisi
        varchar durum
        datetime olusturma_zamani
        datetime kapanis_zamani
        int kaydeden_id FK
    }
    GOREVLENDIRMELER {
        int id PK
        int olay_id FK
        int ekip_id FK
        int hastane_id FK
        datetime atama_zamani
        datetime varis_zamani
        datetime tamamlanma_zamani
        decimal mesafe_km
    }
    OLAY_LOGLARI {
        int id PK
        int olay_id FK
        varchar eski_durum
        varchar yeni_durum
        datetime degisim_zamani
        varchar not_metni
    }
```

---

## 3. Ekip Durum Makinesi (State Diagram)

```mermaid
stateDiagram-v2
    [*] --> MUSAIT
    MUSAIT --> BAKIMDA : Manuel bakim veya agir gorev donusu
    BAKIMDA --> MUSAIT : bakimdanCikar() (~4.5 sn otomatik)
    MUSAIT --> GOREVE_GIDIYOR : goreveAta(Olay) / yolGorevineCik()
    GOREVE_GIDIYOR --> OLAY_YERINDE : olayYerineVar()
    OLAY_YERINDE --> SU_IKMALI : Yangin Ucagi 1. sorti sonrasi (Denizden 6.000 L ikmal)
    SU_IKMALI --> OLAY_YERINDE : 2. sortiyle yangina donus
    OLAY_YERINDE --> HASTANEYE_NAKL : Ambulans / Helikopter + Yarali (Kisitli Dijkstra)
    HASTANEYE_NAKL --> DONUYOR : Hasta teslim edildi
    OLAY_YERINDE --> DONUYOR : Diger ekipler (gorevBitir)
    DONUYOR --> BAKIMDA : Agir afet / 2 gorev tamamlama (~4.5 sn)
    DONUYOR --> MUSAIT : Standart donus + Kuyruk kontrolu
```

---

## 4. Acil İhbar → Ağırlıklı Dijkstra → Toplanma Alanı & Trigger Akışı (Sequence Diagram)

```mermaid
sequenceDiagram
    participant Op as Operatör (GUI)
    participant OS as OlayServisi
    participant YS as YonlendirmeServisi
    participant RH as RotaHesaplayici (Dijkstra)
    participant SS as SimulasyonServisi (Thread)
    participant TA as ToplanmaAlaniServisi
    participant DB as MySQL (JDBC + Trigger)

    Op->>OS: ihbarKaydet(...)
    OS->>DB: INSERT olaylar (trg_olay_eklendi -> olay_loglari)
    Op->>YS: yonlendir(olay)
    YS->>RH: dijkstra(olay.bolge) [kapali yol + OrtamKosulu agirliklari]
    RH-->>YS: En hizli rotalar
    YS->>DB: UPDATE ekipler + INSERT gorevlendirmeler
    YS->>SS: gorevBaslat(ekip, olay, rota)
    SS->>DB: GIDIS -> OLAY_YERINDE (trg_olay_durum_log)
    alt Yangin Ucagi ve Orman Yangini
        SS->>SS: 1. Sorti -> SU_IKMALI (Karadeniz/Marmara) -> 2. Sorti
    else AFAD Lojistik TIR
        SS->>TA: lojistikCadirKur(+50 cadir, +250 kapasite)
    end
    SS->>TA: vatandasTahliyeEt(bolge, etkilenen)
    TA->>DB: UPDATE toplanma_alanlari SET dolu_kisi = LEAST(...)
    SS->>DB: DONUYOR -> BAKIMDA (~4.5 sn) -> MUSAIT
    SS->>YS: bekleyenleriYonlendir() [PriorityQueue]
```
