-- =====================================================================
--  112 AFET KRIZ KOORDINASYON & EKIP YONLENDIRME MERKEZI
--  MySQL 8.x veritabani kurulum scripti
--  MySQL Workbench'te: File > Open SQL Script > bu dosya > Simsek (Execute) ikonuna bas
-- =====================================================================

DROP DATABASE IF EXISTS afet112;
CREATE DATABASE afet112 CHARACTER SET utf8mb4 COLLATE utf8mb4_turkish_ci;
USE afet112;

-- ---------------------------------------------------------------------
-- 1) BOLGELER  (haritadaki dugumler - graf yapisi)
-- ---------------------------------------------------------------------
CREATE TABLE bolgeler (
    id      INT AUTO_INCREMENT PRIMARY KEY,
    ad      VARCHAR(50)  NOT NULL UNIQUE,
    x       INT          NOT NULL,          -- harita koordinati (0-1000)
    y       INT          NOT NULL,          -- harita koordinati (0-600)
    nufus   INT          NOT NULL DEFAULT 0
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 2) BOLGE BAGLANTILARI  (graf kenarlari - Dijkstra icin)
-- ---------------------------------------------------------------------
CREATE TABLE bolge_baglantilari (
    bolge1_id  INT           NOT NULL,
    bolge2_id  INT           NOT NULL,
    mesafe_km  DECIMAL(5,1)  NOT NULL,
    aciklama   VARCHAR(60)   NULL,
    kapali     TINYINT(1)    NOT NULL DEFAULT 0, -- canli yol/kopru kapatma
    PRIMARY KEY (bolge1_id, bolge2_id),
    CONSTRAINT fk_bag_b1 FOREIGN KEY (bolge1_id) REFERENCES bolgeler(id) ON DELETE CASCADE,
    CONSTRAINT fk_bag_b2 FOREIGN KEY (bolge2_id) REFERENCES bolgeler(id) ON DELETE CASCADE,
    CONSTRAINT chk_mesafe CHECK (mesafe_km > 0)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 3) KULLANICILAR (sifreler SHA-256 ile hashlenmis olarak tutulur)
-- ---------------------------------------------------------------------
CREATE TABLE kullanicilar (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    kullanici_adi    VARCHAR(30)  NOT NULL UNIQUE,
    sifre_hash       CHAR(64)     NOT NULL,
    ad_soyad         VARCHAR(60)  NOT NULL,
    rol              VARCHAR(20)  NOT NULL,
    olusturma_zamani DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_rol CHECK (rol IN ('YONETICI','OPERATOR'))
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 4) EKIPLER
-- ---------------------------------------------------------------------
CREATE TABLE ekipler (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    kod              VARCHAR(20)  NOT NULL UNIQUE,
    tur              VARCHAR(20)  NOT NULL,
    merkez_bolge_id  INT          NOT NULL,
    konum_bolge_id   INT          NOT NULL,
    durum            VARCHAR(20)  NOT NULL DEFAULT 'MUSAIT',
    aktif            TINYINT(1)   NOT NULL DEFAULT 1,      -- soft delete
    CONSTRAINT fk_ekip_merkez FOREIGN KEY (merkez_bolge_id) REFERENCES bolgeler(id),
    CONSTRAINT fk_ekip_konum  FOREIGN KEY (konum_bolge_id)  REFERENCES bolgeler(id),
    CONSTRAINT chk_ekip_tur   CHECK (tur IN ('AMBULANS','ITFAIYE','ARAMA_KURTARMA','POLIS','LOJISTIK_TIR','UMKE','HELIKOPTER','IS_MAKINESI','SAHIL_GUVENLIK','SU_ALTI_KURTARMA','YANGIN_UCAGI','ORMAN_ARAZOZU','KESIF_IHA','KBRN','ENERJI_ALTYAPI')),
    CONSTRAINT chk_ekip_durum CHECK (durum IN ('MUSAIT','GOREVE_GIDIYOR','OLAY_YERINDE','HASTANEYE_NAKL','DONUYOR','BAKIMDA'))
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 4b) HASTANELER (Acil servis yatak kapasitesi - kisitli Dijkstra nakli)
-- ---------------------------------------------------------------------
CREATE TABLE hastaneler (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    ad           VARCHAR(80) NOT NULL UNIQUE,
    bolge_id     INT         NOT NULL,
    toplam_yatak INT         NOT NULL DEFAULT 20,
    dolu_yatak   INT         NOT NULL DEFAULT 0,
    telefon      VARCHAR(20) NULL,
    CONSTRAINT fk_hastane_bolge FOREIGN KEY (bolge_id) REFERENCES bolgeler(id),
    CONSTRAINT chk_yatak CHECK (toplam_yatak > 0 AND dolu_yatak >= 0 AND dolu_yatak <= toplam_yatak)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 5) PERSONEL
-- ---------------------------------------------------------------------
CREATE TABLE personel (
    id        INT AUTO_INCREMENT PRIMARY KEY,
    ad_soyad  VARCHAR(60)  NOT NULL,
    unvan     VARCHAR(40)  NOT NULL,
    telefon   VARCHAR(15)  NULL,
    ekip_id   INT          NULL,
    CONSTRAINT fk_personel_ekip FOREIGN KEY (ekip_id) REFERENCES ekipler(id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 6) OLAYLAR (ihbarlar)
-- ---------------------------------------------------------------------
CREATE TABLE olaylar (
    id                INT AUTO_INCREMENT PRIMARY KEY,
    tur               VARCHAR(20)   NOT NULL,
    oncelik           VARCHAR(10)   NOT NULL,
    bolge_id          INT           NOT NULL,
    aciklama          VARCHAR(500)  NULL,
    ihbar_eden        VARCHAR(60)   NULL,
    telefon           VARCHAR(15)   NULL,
    etkilenen_kisi    INT           NOT NULL DEFAULT 0,
    durum             VARCHAR(20)   NOT NULL DEFAULT 'BEKLEMEDE',
    olusturma_zamani  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    kapanis_zamani    DATETIME      NULL,
    kaydeden_id       INT           NULL,
    CONSTRAINT fk_olay_bolge     FOREIGN KEY (bolge_id)    REFERENCES bolgeler(id),
    CONSTRAINT fk_olay_kullanici FOREIGN KEY (kaydeden_id) REFERENCES kullanicilar(id) ON DELETE SET NULL,
    CONSTRAINT chk_olay_tur      CHECK (tur IN ('DEPREM','YANGIN','TRAFIK_KAZASI','SEL','SAGLIK','TSUNAMI','ORMAN_YANGINI','KBRN_DENIZ_KAZASI')),
    CONSTRAINT chk_olay_oncelik  CHECK (oncelik IN ('KRITIK','YUKSEK','ORTA','DUSUK')),
    CONSTRAINT chk_olay_durum    CHECK (durum IN ('BEKLEMEDE','YONLENDIRILDI','MUDAHALE_EDILIYOR','TAMAMLANDI','IPTAL')),
    CONSTRAINT chk_etkilenen     CHECK (etkilenen_kisi >= 0)
) ENGINE=InnoDB;

CREATE INDEX idx_olay_durum ON olaylar(durum);
CREATE INDEX idx_olay_zaman ON olaylar(olusturma_zamani);

-- ---------------------------------------------------------------------
-- 7) GOREVLENDIRMELER (hangi ekip hangi olaya ne zaman atandi)
-- ---------------------------------------------------------------------
CREATE TABLE gorevlendirmeler (
    id                 INT AUTO_INCREMENT PRIMARY KEY,
    olay_id            INT           NOT NULL,
    ekip_id            INT           NOT NULL,
    atama_zamani       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    varis_zamani       DATETIME      NULL,
    tamamlanma_zamani  DATETIME      NULL,
    mesafe_km          DECIMAL(6,1)  NOT NULL DEFAULT 0,
    hastane_id         INT           NULL,
    CONSTRAINT fk_gorev_olay    FOREIGN KEY (olay_id)    REFERENCES olaylar(id)    ON DELETE CASCADE,
    CONSTRAINT fk_gorev_ekip    FOREIGN KEY (ekip_id)    REFERENCES ekipler(id),
    CONSTRAINT fk_gorev_hastane FOREIGN KEY (hastane_id) REFERENCES hastaneler(id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 8) OLAY LOGLARI (MySQL Trigger tarafindan otomatik doldurulur)
-- ---------------------------------------------------------------------
CREATE TABLE olay_loglari (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    olay_id        INT          NOT NULL,
    eski_durum     VARCHAR(20)  NULL,
    yeni_durum     VARCHAR(20)  NOT NULL,
    degisim_zamani DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    not_metni      VARCHAR(200) NULL,
    CONSTRAINT fk_log_olay FOREIGN KEY (olay_id) REFERENCES olaylar(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 9) HASARLI BINALAR (Deprem sonrasi uydu haritasi & enkaz takibi)
-- ---------------------------------------------------------------------
CREATE TABLE hasarli_binalar (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    olay_id       INT           NULL,
    bolge_id      INT           NOT NULL,
    bina_adi      VARCHAR(80)   NOT NULL,
    kat_sayisi    INT           NOT NULL DEFAULT 5,
    harita_x      DECIMAL(7,2)  NOT NULL,
    harita_y      DECIMAL(7,2)  NOT NULL,
    durum         VARCHAR(20)   NOT NULL DEFAULT 'ORTA_HASARLI',
    mahsur_kisi   INT           NOT NULL DEFAULT 0,
    kayit_zamani  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_bina_olay  FOREIGN KEY (olay_id)  REFERENCES olaylar(id)  ON DELETE SET NULL,
    CONSTRAINT fk_bina_bolge FOREIGN KEY (bolge_id) REFERENCES bolgeler(id),
    CONSTRAINT chk_bina_durum CHECK (durum IN ('YIKIK','AGIR_HASARLI','ORTA_HASARLI','TAHLIYE_EDILDI'))
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 10) TOPLANMA ALANLARI (Afet sonrasi vatandas tahliye & cadir kapasitesi)
-- ---------------------------------------------------------------------
CREATE TABLE toplanma_alanlari (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    ad            VARCHAR(80)  NOT NULL UNIQUE,
    bolge_id      INT          NOT NULL,
    harita_x      DECIMAL(7,2) NOT NULL,
    harita_y      DECIMAL(7,2) NOT NULL,
    kapasite      INT          NOT NULL DEFAULT 300,
    dolu_kisi     INT          NOT NULL DEFAULT 0,
    cadir_sayisi  INT          NOT NULL DEFAULT 10,
    CONSTRAINT fk_toplanma_bolge FOREIGN KEY (bolge_id) REFERENCES bolgeler(id),
    CONSTRAINT chk_toplanma_kap  CHECK (kapasite > 0 AND dolu_kisi >= 0 AND dolu_kisi <= kapasite AND cadir_sayisi >= 0)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- VIEW: olay ozet listesi (JOIN + alt sorgu ornegi)
-- ---------------------------------------------------------------------
CREATE VIEW v_olay_ozet AS
SELECT  o.id,
        o.tur,
        o.oncelik,
        o.durum,
        b.ad AS bolge_adi,
        o.etkilenen_kisi,
        o.olusturma_zamani,
        o.kapanis_zamani,
        (SELECT COUNT(*) FROM gorevlendirmeler g WHERE g.olay_id = o.id) AS ekip_sayisi,
        TIMESTAMPDIFF(MINUTE, o.olusturma_zamani, o.kapanis_zamani)       AS toplam_sure_dk
FROM    olaylar o
JOIN    bolgeler b ON b.id = o.bolge_id;

-- ---------------------------------------------------------------------
-- TRIGGERLAR: Olay eklendiginde veya durumu degistiginde otomatik log
-- ---------------------------------------------------------------------
DELIMITER //
CREATE TRIGGER trg_olay_eklendi
AFTER INSERT ON olaylar
FOR EACH ROW
BEGIN
    INSERT INTO olay_loglari (olay_id, eski_durum, yeni_durum, not_metni)
    VALUES (NEW.id, NULL, NEW.durum, CONCAT('Yeni ihbar kaydı (Öncelik: ', NEW.oncelik, ')'));
END//

CREATE TRIGGER trg_olay_durum_log
AFTER UPDATE ON olaylar
FOR EACH ROW
BEGIN
    IF OLD.durum <> NEW.durum THEN
        INSERT INTO olay_loglari (olay_id, eski_durum, yeni_durum, not_metni)
        VALUES (NEW.id, OLD.durum, NEW.durum, 'Durum değişikliği (MySQL Trigger)');
    END IF;
END//

-- ---------------------------------------------------------------------
-- STORED PROCEDURE: Bolge bazli detayli istatistik ozeti (CallableStatement)
-- ---------------------------------------------------------------------
CREATE PROCEDURE sp_bolge_ozet(IN p_bolge_id INT)
BEGIN
    SELECT
        b.ad AS bolge_adi,
        b.nufus,
        COUNT(o.id) AS toplam_olay,
        COALESCE(SUM(o.durum IN ('BEKLEMEDE','YONLENDIRILDI','MUDAHALE_EDILIYOR')), 0) AS aktif_olay,
        COALESCE(SUM(o.durum = 'TAMAMLANDI'), 0) AS tamamlanan_olay,
        COALESCE(SUM(o.etkilenen_kisi), 0) AS toplam_etkilenen,
        COALESCE(AVG(CASE WHEN o.durum = 'TAMAMLANDI'
            THEN TIMESTAMPDIFF(SECOND, o.olusturma_zamani, o.kapanis_zamani) END) / 60, 0) AS ort_sure_dk,
        (SELECT COUNT(*) FROM ekipler e WHERE e.merkez_bolge_id = b.id AND e.aktif = 1) AS merkez_ekip_sayisi
    FROM bolgeler b
    LEFT JOIN olaylar o ON o.bolge_id = b.id
    WHERE b.id = p_bolge_id
    GROUP BY b.id, b.ad, b.nufus;
END//
DELIMITER ;

-- =====================================================================
--                         ORNEK VERILER
-- =====================================================================

-- Bolgeler (Istanbul ilceleri - koordinatlar sematik haritaya gore)
INSERT INTO bolgeler (id, ad, x, y, nufus) VALUES
 (1,  'Sarıyer',     470,  60, 345000),
 (2,  'Başakşehir',  170, 150, 503000),
 (3,  'Şişli',       400, 200, 266000),
 (4,  'Beşiktaş',    480, 235, 176000),
 (5,  'Beyoğlu',     420, 290, 225000),
 (6,  'Fatih',       360, 350, 368000),
 (7,  'Bakırköy',    230, 395, 220000),
 (8,  'Esenyurt',     60, 290, 983000),
 (9,  'Üsküdar',     575, 290, 524000),
 (10, 'Ümraniye',    690, 185, 726000),
 (11, 'Kadıköy',     600, 395, 482000),
 (12, 'Ataşehir',    725, 310, 416000),
 (13, 'Maltepe',     770, 430, 515000),
 (14, 'Kartal',      860, 480, 474000),
 (15, 'Pendik',      945, 535, 741000);

-- Baglantilar (cift yonlu kabul edilir)
INSERT INTO bolge_baglantilari (bolge1_id, bolge2_id, mesafe_km, aciklama) VALUES
 (8, 2, 15.0, 'TEM'),
 (8, 7, 22.0, 'E-5'),
 (2, 3, 18.0, 'TEM'),
 (2, 7, 17.0, 'Basin Ekspres'),
 (2, 1, 25.0, 'Kuzey Marmara'),
 (7, 6, 12.0, 'Kennedy Cad.'),
 (6, 5,  4.0, 'Galata Koprusu'),
 (6, 3,  7.0, 'Vatan Cad.'),
 (3, 5,  5.0, NULL),
 (3, 4,  5.0, NULL),
 (5, 4,  4.0, 'Dolmabahce'),
 (3, 1, 14.0, 'Buyukdere Cad.'),
 (4, 1, 12.0, 'Sahil Yolu'),
 (4, 9,  7.0, '15 Temmuz Sehitler Koprusu'),
 (1, 10, 14.0, 'FSM Koprusu'),
 (6, 11, 10.0, 'Avrasya Tuneli'),
 (9, 10,  9.0, NULL),
 (9, 11,  6.0, NULL),
 (9, 12, 10.0, NULL),
 (10, 12, 7.0, NULL),
 (11, 12, 8.0, NULL),
 (11, 13, 10.0, 'E-5'),
 (12, 13, 9.0, NULL),
 (13, 14, 7.0, 'E-5'),
 (14, 15, 8.0, 'E-5');

-- Kullanicilar  (admin / admin123   -   operator / 112112)
INSERT INTO kullanicilar (kullanici_adi, sifre_hash, ad_soyad, rol) VALUES
 ('admin',    '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'Sistem Yöneticisi', 'YONETICI'),
 ('operator', 'c899ed0bd28dd27b2db3326cdba134627a4f32ee642ce52a03e3b71a62b4b029', 'Ayşe Yılmaz',       'OPERATOR');

-- Hastaneler (Istanbul acil servisleri)
INSERT INTO hastaneler (ad, bolge_id, toplam_yatak, dolu_yatak, telefon) VALUES
 ('İstanbul Tıp Fakültesi (Çapa)',      6,  35, 22, '02124142000'),
 ('Başakşehir Çam ve Sakura Şehir',     2,  50, 18, '02129096000'),
 ('Şişli Hamidiye Etfal EAH',           3,  25, 19, '02123735000'),
 ('Bakırköy Dr. Sadi Konuk EAH',        7,  30, 16, '02124147171'),
 ('Haydarpaşa Numune EAH',              9,  28, 17, '02165423232'),
 ('Göztepe Prof. Dr. Süleyman Yalçın', 11,  32, 14, '02166065200'),
 ('Ümraniye Eğitim ve Araştırma',      10,  26, 12, '02166321818'),
 ('Kartal Dr. Lütfi Kırdar Şehir',     14,  40, 15, '02164583000');

-- Acil Toplanma Alanlari (8 gercek Istanbul merkezi)
INSERT INTO toplanma_alanlari (ad, bolge_id, harita_x, harita_y, kapasite, dolu_kisi, cadir_sayisi) VALUES
 ('Yenikapı Etkinlik Alanı',       6, 340.00, 384.00, 500, 0, 20),
 ('Maçka Demokrasi Parkı',         4, 456.00, 220.00, 300, 0, 12),
 ('Ataköy Olimpiyat Parkı',        7, 204.00, 378.00, 400, 0, 15),
 ('Başakşehir Millet Bahçesi',     2, 145.00, 172.00, 450, 0, 18),
 ('Yoğurtçu Parkı Toplanma Alanı',11, 626.00, 378.00, 350, 0, 14),
 ('Maltepe Orhangazi Şehir Parkı',13, 748.00, 452.00, 600, 0, 25),
 ('Ümraniye Millet Bahçesi',      10, 715.00, 166.00, 350, 0, 14),
 ('Kartal Sahil Toplanma Alanı',  14, 838.00, 502.00, 400, 0, 16);

-- Ekipler
INSERT INTO ekipler (id, kod, tur, merkez_bolge_id, konum_bolge_id) VALUES
 (1,  'AMB-01',  'AMBULANS',       11, 11),
 (2,  'AMB-02',  'AMBULANS',        4,  4),
 (3,  'AMB-03',  'AMBULANS',        6,  6),
 (4,  'AMB-04',  'AMBULANS',        7,  7),
 (5,  'AMB-05',  'AMBULANS',       10, 10),
 (6,  'AMB-06',  'AMBULANS',        8,  8),
 (7,  'AMB-07',  'AMBULANS',       14, 14),
 (8,  'ITF-01',  'ITFAIYE',         3,  3),
 (9,  'ITF-02',  'ITFAIYE',         9,  9),
 (10, 'ITF-03',  'ITFAIYE',         2,  2),
 (11, 'ITF-04',  'ITFAIYE',        13, 13),
 (12, 'ITF-05',  'ITFAIYE',         6,  6),
 (13, 'AFAD-01', 'ARAMA_KURTARMA', 12, 12),
 (14, 'AFAD-02', 'ARAMA_KURTARMA',  7,  7),
 (15, 'AFAD-03', 'ARAMA_KURTARMA',  1,  1),
 (16, 'POL-01',  'POLIS',           5,  5),
 (17, 'POL-02',  'POLIS',          11, 11),
 (18, 'POL-03',  'POLIS',           8,  8),
 (19, 'POL-04',  'POLIS',          15, 15),
 (20, 'POL-05',  'POLIS',           3,  3),
 (21, 'TIR-01',  'LOJISTIK_TIR',    2,  2),
 (22, 'TIR-02',  'LOJISTIK_TIR',   14, 14),
 (23, 'UMKE-01', 'UMKE',            6,  6),
 (24, 'UMKE-02', 'UMKE',           11, 11),
 (25, 'HEL-01',  'HELIKOPTER',      2,  2),
 (26, 'HEL-02',  'HELIKOPTER',     15, 15),
 (27, 'VINC-01', 'IS_MAKINESI',     7,  7),
 (28, 'VINC-02', 'IS_MAKINESI',    10, 10),
 (29, 'SG-01',   'SAHIL_GUVENLIK',  6,  6),
 (30, 'SG-02',   'SAHIL_GUVENLIK', 11, 11),
 (31, 'SG-03',   'SAHIL_GUVENLIK', 15, 15),
 (32, 'DAL-01',  'SU_ALTI_KURTARMA', 7, 7),
 (33, 'DAL-02',  'SU_ALTI_KURTARMA', 14, 14),
 (34, 'AMB-08',  'AMBULANS',         13, 13),
 (35, 'AMB-09',  'AMBULANS',          1,  1),
 (36, 'AMB-10',  'AMBULANS',          3,  3),
 (37, 'ITF-06',  'ITFAIYE',           7,  7),
 (38, 'ITF-07',  'ITFAIYE',          15, 15),
 (39, 'AFAD-04', 'ARAMA_KURTARMA',    6,  6),
 (40, 'AFAD-05', 'ARAMA_KURTARMA',   11, 11),
 (41, 'AFAD-06', 'ARAMA_KURTARMA',    2,  2),
 (42, 'AFAD-07', 'ARAMA_KURTARMA',   14, 14),
 (43, 'POL-06',  'POLIS',             7,  7),
 (44, 'TIR-03',  'LOJISTIK_TIR',     10, 10),
 (45, 'TIR-04',  'LOJISTIK_TIR',      7,  7),
 (46, 'UMKE-03', 'UMKE',              4,  4),
 (47, 'UMKE-04', 'UMKE',             14, 14),
 (48, 'HEL-03',  'HELIKOPTER',        1,  1),
 (49, 'HEL-04',  'HELIKOPTER',       12, 12),
 (50, 'VINC-03', 'IS_MAKINESI',       9,  9),
 (51, 'SG-04',   'SAHIL_GUVENLIK',    7,  7),
 (52, 'SG-05',   'SAHIL_GUVENLIK',    4,  4),
 (53, 'DAL-03',  'SU_ALTI_KURTARMA', 11, 11),
 (54, 'DAL-04',  'SU_ALTI_KURTARMA',  6,  6),
 (55, 'UCAK-01', 'YANGIN_UCAGI',      1,  1),
 (56, 'UCAK-02', 'YANGIN_UCAGI',      2,  2),
 (57, 'UCAK-03', 'YANGIN_UCAGI',     15, 15),
 (58, 'ARZ-01',  'ORMAN_ARAZOZU',     1,  1),
 (59, 'ARZ-02',  'ORMAN_ARAZOZU',     2,  2),
 (60, 'ARZ-03',  'ORMAN_ARAZOZU',    10, 10),
 (61, 'ARZ-04',  'ORMAN_ARAZOZU',    14, 14),
 (62, 'IHA-01',  'KESIF_IHA',         3,  3),
 (63, 'IHA-02',  'KESIF_IHA',         8,  8),
 (64, 'KBRN-01', 'KBRN',              5,  5),
 (65, 'KBRN-02', 'KBRN',              7,  7),
 (66, 'ALT-01',  'ENERJI_ALTYAPI',    4,  4),
 (67, 'ALT-02',  'ENERJI_ALTYAPI',    9,  9);

-- Personel
INSERT INTO personel (ad_soyad, unvan, telefon, ekip_id) VALUES
 ('Dr. Mehmet Kaya',     'Doktor',           '05321112233', 1),
 ('Elif Demir',          'Paramedik',        '05331112234', 1),
 ('Burak Şahin',         'Paramedik',        '05341112235', 2),
 ('Zeynep Arslan',       'Acil Tıp Teknisyeni','05351112236', 2),
 ('Dr. Ahmet Çelik',     'Doktor',           '05361112237', 3),
 ('Fatma Öztürk',        'Paramedik',        '05371112238', 3),
 ('Can Aydın',           'Paramedik',        '05381112239', 4),
 ('Merve Koç',           'Paramedik',        '05391112240', 5),
 ('Emre Yıldız',         'Acil Tıp Teknisyeni','05301112241', 6),
 ('Seda Aksoy',          'Paramedik',        '05421112242', 7),
 ('Hakan Polat',         'İtfaiye Amiri',    '05431112243', 8),
 ('Murat Erdoğan',       'İtfaiye Eri',      '05441112244', 8),
 ('Serkan Güneş',        'İtfaiye Eri',      '05451112245', 8),
 ('Volkan Kurt',         'İtfaiye Amiri',    '05461112246', 9),
 ('Onur Özkan',          'İtfaiye Eri',      '05471112247', 9),
 ('Tolga Bulut',         'İtfaiye Amiri',    '05481112248', 10),
 ('Kemal Taş',           'İtfaiye Eri',      '05491112249', 11),
 ('Cem Doğan',           'İtfaiye Eri',      '05501112250', 12),
 ('Gökhan Acar',         'Arama Kurtarma Uzmanı','05511112251', 13),
 ('Deniz Yalçın',        'Arama Kurtarma Uzmanı','05521112252', 13),
 ('Barış Kılıç',         'Arama Kurtarma Uzmanı','05531112253', 14),
 ('Ece Turan',           'Arama Kurtarma Uzmanı','05541112254', 15),
 ('Komiser Ali Yavuz',   'Komiser',          '05551112255', 16),
 ('Selin Çetin',         'Polis Memuru',     '05561112256', 16),
 ('Okan Aslan',          'Polis Memuru',     '05571112257', 17),
 ('İrem Kara',           'Polis Memuru',     '05581112258', 18),
 ('Kerem Uçar',          'Polis Memuru',     '05591112259', 19),
 ('Ömer Sezer',          'Polis Memuru',     '05601112260', 20),
 ('Nazlı Erkan',         'Paramedik',        '05611112261', NULL),
 ('Selim Karahan',       'AFAD Lojistik Şefi','05531112261', 21),
 ('Yusuf Tekin',         'Ağır Vasıta Operatörü','05531112262', 21),
 ('İbrahim Çetin',       'AFAD Lojistik Uzmanı','05531112263', 22),
 ('Dr. Deniz Yılmaz',    'UMKE Sorumlu Hekimi','05541112264', 23),
 ('Büşra Kılıç',         'UMKE Paramedik',   '05541112265', 23),
 ('Dr. Kerem Özdemir',   'UMKE Travma Uzmanı','05541112266', 24),
 ('Kpt. Barış Korkmaz',  'Hava Ambulans Pilotu','05551112267', 25),
 ('Dr. Melis Arı',       'Uçuş Hekimi',      '05551112268', 25),
 ('Kpt. Oğuzhan Şen',    'Hava Ambulans Pilotu','05551112269', 26),
 ('Hasan Güler',         'Ağır Vinç Operatörü','05561112270', 27),
 ('Ramazan Yalçın',      'Ekskavatör Operatörü','05561112271', 28),
 ('Kd. Bçvş. Tarık Aydın','Sahil Güvenlik Bot Kaptanı','05571112272', 29),
 ('Furkan Koç',          'Deniz Kurtarma Uzmanı','05571112273', 29),
 ('Bçvş. Cemil Demirci', 'Sahil Güvenlik Bot Kaptanı','05571112274', 30),
 ('Astsb. Mert Yıldırım','Sahil Güvenlik Uzmanı','05571112275', 31),
 ('Kaan Soylu',          'Kurbağa Adam / Başdalgıç','05581112276', 32),
 ('Eren Çakır',          'Su Altı Kurtarma Dalgıcı','05581112277', 32),
 ('Uğur Kılıç',          'Su Altı Arama Kurtarma','05581112278', 33),
 ('Dr. Yasemin Kurt',    'Acil Tıp Hekimi',    '05321112279', 34),
 ('Emrah Akın',          'Paramedik',          '05321112280', 35),
 ('Pınar Güngör',        'Paramedik',          '05321112281', 36),
 ('Sinan Balcı',         'İtfaiye Çavuşu',     '05431112282', 37),
 ('Gökhan Toprak',       'İtfaiye Eri',        '05431112283', 38),
 ('Alper Karaca',        'Enkaz Kurtarma Uzmanı','05511112284', 39),
 ('Cihan Özcan',         'Arama Kurtarma Ekip Lideri','05511112285', 40),
 ('Serdar Yüksel',       'Arama Kurtarma Uzmanı','05511112286', 41),
 ('Berkay Tunç',         'Kentsel Arama Kurtarma','05511112287', 42),
 ('Komiser Yiğit Şimşek','Trafik Kriz Koordinatörü','05551112288', 43),
 ('Orhan Bayram',        'AFAD Lojistik Operatörü','05531112289', 44),
 ('Metin Sönmez',        'AFAD Lojistik Uzmanı','05531112290', 45),
 ('Dr. Arda Koçak',      'UMKE Sorumlu Hekimi','05541112291', 46),
 ('Buse Aktaş',          'UMKE Paramedik',     '05541112292', 47),
 ('Kpt. Hakan Altun',    'Hava Ambulans Pilotu','05551112293', 48),
 ('Dr. Çağla Erol',      'Hava Kurtarma Hekimi','05551112294', 49),
 ('Şahin Özer',          'Ağır İş Makinesi Operatörü','05561112295', 50),
 ('Bçvş. Onur Tektaş',   'Sahil Güvenlik Bot Kaptanı','05571112296', 51),
 ('Astsb. Emre Baş',     'Boğaz SAR Kurtarma', '05571112297', 52),
 ('Tuna Demirtaş',       'Su Altı Kurtarma Dalgıcı','05581112298', 53),
 ('Batuhan Er',          'Su Altı Arama Uzmanı','05581112299', 54),
 ('Kpt. Koray Demirci',  'OGM Yangın Uçağı Pilotu','05591112301', 55),
 ('İrem Tunç',           'Hava Atış Koordinatörü','05591112302', 55),
 ('Kpt. Levent Aksoy',   'OGM Amfibik Pilot',  '05591112303', 56),
 ('Kpt. Kemal Arslan',   'OGM Yangın Uçağı Pilotu','05591112304', 57),
 ('Hasan Taş',           'OGM Arazöz Şefi',    '05591112305', 58),
 ('Ömer Yıldız',         'Orman Yangın İşçisi','05591112306', 58),
 ('Mustafa Kurt',        'OGM Arazöz Operatörü','05591112307', 59),
 ('Rıza Karahan',        'OGM Arazöz Şefi',    '05591112308', 60),
 ('Fatih Yalçın',        'OGM Arazöz Operatörü','05591112309', 61),
 ('Selçuk Baydar',       'İHA Uçuş Lideri',    '05591112310', 62),
 ('Büşra Aydın',         'FLIR Termal Analist','05591112311', 63),
 ('Dr. Turgay Şen',      'KBRN Kimya Uzmanı',  '05591112312', 64),
 ('Hale Tekin',          'Hazmat Müdahale Şefi','05591112313', 65),
 ('İbrahim Çelik',       'İGDAŞ / BEDAŞ Şefi', '05591112314', 66),
 ('Mert Aksoy',          'Mobil GSM Teknisyeni','05591112315', 67);

-- ---------------------------------------------------------------------
-- Gecmis (tamamlanmis) olaylar - istatistik ekrani bos gorunmesin diye
-- ---------------------------------------------------------------------
SET @t = NOW() - INTERVAL 6 DAY - INTERVAL 5 HOUR;
INSERT INTO olaylar (tur, oncelik, bolge_id, aciklama, ihbar_eden, telefon, etkilenen_kisi, durum, olusturma_zamani, kapanis_zamani, kaydeden_id)
VALUES ('YANGIN','YUKSEK',3,'Apartman 3. katta mutfak yangını, dumandan etkilenenler var','Hasan Er','05051234567',3,'TAMAMLANDI',@t, @t + INTERVAL 52 MINUTE, 2);
SET @o = LAST_INSERT_ID();
INSERT INTO gorevlendirmeler (olay_id, ekip_id, atama_zamani, varis_zamani, tamamlanma_zamani, mesafe_km) VALUES
 (@o, 8,  @t + INTERVAL 1 MINUTE, @t + INTERVAL 6 MINUTE,  @t + INTERVAL 50 MINUTE, 2.0),
 (@o, 20, @t + INTERVAL 1 MINUTE, @t + INTERVAL 5 MINUTE,  @t + INTERVAL 30 MINUTE, 2.0),
 (@o, 2,  @t + INTERVAL 1 MINUTE, @t + INTERVAL 9 MINUTE,  @t + INTERVAL 40 MINUTE, 5.0);

SET @t = NOW() - INTERVAL 5 DAY - INTERVAL 2 HOUR;
INSERT INTO olaylar (tur, oncelik, bolge_id, aciklama, ihbar_eden, telefon, etkilenen_kisi, durum, olusturma_zamani, kapanis_zamani, kaydeden_id)
VALUES ('TRAFIK_KAZASI','ORTA',7,'E-5 üzerinde iki araç çarpıştı','Selim Ak','05069876543',2,'TAMAMLANDI',@t, @t + INTERVAL 35 MINUTE, 2);
SET @o = LAST_INSERT_ID();
INSERT INTO gorevlendirmeler (olay_id, ekip_id, atama_zamani, varis_zamani, tamamlanma_zamani, mesafe_km) VALUES
 (@o, 4,  @t + INTERVAL 1 MINUTE, @t + INTERVAL 7 MINUTE,  @t + INTERVAL 30 MINUTE, 2.0),
 (@o, 18, @t + INTERVAL 2 MINUTE, @t + INTERVAL 20 MINUTE, @t + INTERVAL 35 MINUTE, 22.0);

SET @t = NOW() - INTERVAL 4 DAY - INTERVAL 7 HOUR;
INSERT INTO olaylar (tur, oncelik, bolge_id, aciklama, ihbar_eden, telefon, etkilenen_kisi, durum, olusturma_zamani, kapanis_zamani, kaydeden_id)
VALUES ('SAGLIK','KRITIK',11,'65 yaşında erkek, göğüs ağrısı ve nefes darlığı','Gül Tan','05071112233',1,'TAMAMLANDI',@t, @t + INTERVAL 25 MINUTE, 1);
SET @o = LAST_INSERT_ID();
INSERT INTO gorevlendirmeler (olay_id, ekip_id, atama_zamani, varis_zamani, tamamlanma_zamani, mesafe_km) VALUES
 (@o, 1,  @t + INTERVAL 1 MINUTE, @t + INTERVAL 5 MINUTE,  @t + INTERVAL 25 MINUTE, 2.0);

SET @t = NOW() - INTERVAL 3 DAY - INTERVAL 9 HOUR;
INSERT INTO olaylar (tur, oncelik, bolge_id, aciklama, ihbar_eden, telefon, etkilenen_kisi, durum, olusturma_zamani, kapanis_zamani, kaydeden_id)
VALUES ('SEL','YUKSEK',2,'Sağanak sonrası alt geçitte araçlar mahsur kaldı','Kaan Er','05081239876',6,'TAMAMLANDI',@t, @t + INTERVAL 95 MINUTE, 2);
SET @o = LAST_INSERT_ID();
INSERT INTO gorevlendirmeler (olay_id, ekip_id, atama_zamani, varis_zamani, tamamlanma_zamani, mesafe_km) VALUES
 (@o, 14, @t + INTERVAL 2 MINUTE, @t + INTERVAL 18 MINUTE, @t + INTERVAL 90 MINUTE, 17.0),
 (@o, 10, @t + INTERVAL 1 MINUTE, @t + INTERVAL 6 MINUTE,  @t + INTERVAL 95 MINUTE, 2.0),
 (@o, 6,  @t + INTERVAL 2 MINUTE, @t + INTERVAL 17 MINUTE, @t + INTERVAL 60 MINUTE, 15.0);

SET @t = NOW() - INTERVAL 2 DAY - INTERVAL 3 HOUR;
INSERT INTO olaylar (tur, oncelik, bolge_id, aciklama, ihbar_eden, telefon, etkilenen_kisi, durum, olusturma_zamani, kapanis_zamani, kaydeden_id)
VALUES ('DEPREM','KRITIK',6,'4.9 büyüklüğünde deprem sonrası eski binada kısmi çökme','AFAD İhbar Hattı','05090000001',12,'TAMAMLANDI',@t, @t + INTERVAL 240 MINUTE, 1);
SET @o = LAST_INSERT_ID();
INSERT INTO gorevlendirmeler (olay_id, ekip_id, atama_zamani, varis_zamani, tamamlanma_zamani, mesafe_km) VALUES
 (@o, 14, @t + INTERVAL 1 MINUTE, @t + INTERVAL 14 MINUTE, @t + INTERVAL 230 MINUTE, 12.0),
 (@o, 15, @t + INTERVAL 1 MINUTE, @t + INTERVAL 25 MINUTE, @t + INTERVAL 240 MINUTE, 26.0),
 (@o, 3,  @t + INTERVAL 1 MINUTE, @t + INTERVAL 5 MINUTE,  @t + INTERVAL 120 MINUTE, 2.0),
 (@o, 12, @t + INTERVAL 1 MINUTE, @t + INTERVAL 4 MINUTE,  @t + INTERVAL 200 MINUTE, 2.0),
 (@o, 2,  @t + INTERVAL 2 MINUTE, @t + INTERVAL 12 MINUTE, @t + INTERVAL 150 MINUTE, 9.0);

SET @t = NOW() - INTERVAL 1 DAY - INTERVAL 6 HOUR;
INSERT INTO olaylar (tur, oncelik, bolge_id, aciklama, ihbar_eden, telefon, etkilenen_kisi, durum, olusturma_zamani, kapanis_zamani, kaydeden_id)
VALUES ('TRAFIK_KAZASI','YUKSEK',15,'Otoyolda zincirleme kaza, 5 araç','Murat Can','05101112244',5,'TAMAMLANDI',@t, @t + INTERVAL 70 MINUTE, 2);
SET @o = LAST_INSERT_ID();
INSERT INTO gorevlendirmeler (olay_id, ekip_id, atama_zamani, varis_zamani, tamamlanma_zamani, mesafe_km) VALUES
 (@o, 19, @t + INTERVAL 1 MINUTE, @t + INTERVAL 4 MINUTE,  @t + INTERVAL 70 MINUTE, 2.0),
 (@o, 7,  @t + INTERVAL 1 MINUTE, @t + INTERVAL 10 MINUTE, @t + INTERVAL 55 MINUTE, 8.0),
 (@o, 1,  @t + INTERVAL 2 MINUTE, @t + INTERVAL 22 MINUTE, @t + INTERVAL 60 MINUTE, 25.0);

SET @t = NOW() - INTERVAL 20 HOUR;
INSERT INTO olaylar (tur, oncelik, bolge_id, aciklama, ihbar_eden, telefon, etkilenen_kisi, durum, olusturma_zamani, kapanis_zamani, kaydeden_id)
VALUES ('SAGLIK','ORTA',10,'Bayılma vakası, bilinci açık','Derya Su','05111112255',1,'TAMAMLANDI',@t, @t + INTERVAL 30 MINUTE, 2);
SET @o = LAST_INSERT_ID();
INSERT INTO gorevlendirmeler (olay_id, ekip_id, atama_zamani, varis_zamani, tamamlanma_zamani, mesafe_km) VALUES
 (@o, 5,  @t + INTERVAL 1 MINUTE, @t + INTERVAL 6 MINUTE,  @t + INTERVAL 30 MINUTE, 2.0);

SET @t = NOW() - INTERVAL 9 HOUR;
INSERT INTO olaylar (tur, oncelik, bolge_id, aciklama, ihbar_eden, telefon, etkilenen_kisi, durum, olusturma_zamani, kapanis_zamani, kaydeden_id)
VALUES ('YANGIN','ORTA',13,'Boş arazide ot yangını','Ercan Tok','05121112266',0,'TAMAMLANDI',@t, @t + INTERVAL 45 MINUTE, 2);
SET @o = LAST_INSERT_ID();
INSERT INTO gorevlendirmeler (olay_id, ekip_id, atama_zamani, varis_zamani, tamamlanma_zamani, mesafe_km) VALUES
 (@o, 11, @t + INTERVAL 1 MINUTE, @t + INTERVAL 7 MINUTE,  @t + INTERVAL 45 MINUTE, 2.0),
 (@o, 7,  @t + INTERVAL 1 MINUTE, @t + INTERVAL 11 MINUTE, @t + INTERVAL 30 MINUTE, 7.0);

SET @t = NOW() - INTERVAL 3 HOUR;
INSERT INTO olaylar (tur, oncelik, bolge_id, aciklama, ihbar_eden, telefon, etkilenen_kisi, durum, olusturma_zamani, kapanis_zamani, kaydeden_id)
VALUES ('TRAFIK_KAZASI','DUSUK',4,'Maddi hasarlı kaza, yaralı yok','Sinan Öz','05131112277',0,'IPTAL',@t, @t + INTERVAL 5 MINUTE, 2);

-- Kontrol sorgusu
SELECT * FROM v_olay_ozet ORDER BY olusturma_zamani DESC;
