package afet112.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Uygulama acilisinda veritabaninin v2 ozelliklerini (yol kapali kolonu,
 * olay_loglari tablosu, MySQL trigger'lari ve stored procedure) otomatik kontrol
 * edip eksikse ekler. Boylece eski veritabani uzerinde de sorunsuz calisir.
 */
public final class SemaGuncelleyici {

    private SemaGuncelleyici() {
    }

    public static void kontrolEtVeGuncelle() {
        try (Connection c = VeritabaniBaglantisi.getInstance().baglantiAl()) {
            kapaliKolonuEkle(c);
            ekipDurumKisitiniGuncelle(c);
            ekipTurKisitiniGuncelle(c);
            olayTurKisitiniGuncelle(c);
            yeniAfetEkipleriniEkle(c);
            hastanelerTablosuEkle(c);
            gorevHastaneKolonuEkle(c);
            olayLoglariTablosuEkle(c);
            hasarliBinalarTablosuEkle(c);
            toplanmaAlanlariTablosuEkle(c);
            triggerlariEkle(c);
            storedProcedureEkle(c);
        } catch (SQLException e) {
            // Yetki kisitlamasi varsa uygulamayi durdurma, sadece bilgi ver
            System.err.println("Şema güncelleme uyarısı: " + e.getMessage());
        }
    }

    private static void kapaliKolonuEkle(Connection c) throws SQLException {
        if (!kolonVarMi(c, "bolge_baglantilari", "kapali")) {
            try (Statement st = c.createStatement()) {
                st.execute("ALTER TABLE bolge_baglantilari ADD COLUMN kapali TINYINT(1) NOT NULL DEFAULT 0");
            }
        }
    }

    private static void ekipDurumKisitiniGuncelle(Connection c) {
        try {
            String sql = "SELECT CHECK_CLAUSE FROM information_schema.CHECK_CONSTRAINTS "
                       + "WHERE CONSTRAINT_SCHEMA = DATABASE() AND CONSTRAINT_NAME = 'chk_ekip_durum'";
            try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getString(1).contains("HASTANEYE_NAKL")) {
                    return; // zaten guncel
                }
            }
            try (Statement st = c.createStatement()) {
                st.execute("ALTER TABLE ekipler DROP CHECK chk_ekip_durum");
                st.execute("ALTER TABLE ekipler ADD CONSTRAINT chk_ekip_durum "
                         + "CHECK (durum IN ('MUSAIT','GOREVE_GIDIYOR','OLAY_YERINDE','HASTANEYE_NAKL','DONUYOR','BAKIMDA'))");
            }
        } catch (SQLException e) {
            System.err.println("chk_ekip_durum güncelleme uyarısı: " + e.getMessage());
        }
    }

    private static void ekipTurKisitiniGuncelle(Connection c) {
        try {
            String sql = "SELECT CHECK_CLAUSE FROM information_schema.CHECK_CONSTRAINTS "
                       + "WHERE CONSTRAINT_SCHEMA = DATABASE() AND CONSTRAINT_NAME = 'chk_ekip_tur'";
            boolean kisitVar = false;
            try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    kisitVar = true;
                    String clause = rs.getString(1);
                    if (clause.contains("LOJISTIK_TIR") && clause.contains("UMKE")
                            && clause.contains("HELIKOPTER") && clause.contains("IS_MAKINESI")
                            && clause.contains("SAHIL_GUVENLIK") && clause.contains("SU_ALTI_KURTARMA")
                            && clause.contains("YANGIN_UCAGI") && clause.contains("ORMAN_ARAZOZU")
                            && clause.contains("KESIF_IHA") && clause.contains("KBRN")
                            && clause.contains("ENERJI_ALTYAPI")) {
                        return; // zaten guncel
                    }
                }
            }
            try (Statement st = c.createStatement()) {
                if (kisitVar) {
                    st.execute("ALTER TABLE ekipler DROP CHECK chk_ekip_tur");
                }
                st.execute("ALTER TABLE ekipler ADD CONSTRAINT chk_ekip_tur "
                         + "CHECK (tur IN ('AMBULANS','ITFAIYE','ARAMA_KURTARMA','POLIS',"
                         + "'LOJISTIK_TIR','UMKE','HELIKOPTER','IS_MAKINESI','SAHIL_GUVENLIK',"
                         + "'SU_ALTI_KURTARMA','YANGIN_UCAGI','ORMAN_ARAZOZU',"
                         + "'KESIF_IHA','KBRN','ENERJI_ALTYAPI'))");
            }
        } catch (SQLException e) {
            System.err.println("chk_ekip_tur güncelleme uyarısı: " + e.getMessage());
        }
    }

    private static void olayTurKisitiniGuncelle(Connection c) {
        try {
            String sql = "SELECT CHECK_CLAUSE FROM information_schema.CHECK_CONSTRAINTS "
                       + "WHERE CONSTRAINT_SCHEMA = DATABASE() AND CONSTRAINT_NAME = 'chk_olay_tur'";
            boolean kisitVar = false;
            try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    kisitVar = true;
                    if (rs.getString(1).contains("TSUNAMI")
                            && rs.getString(1).contains("ORMAN_YANGINI")
                            && rs.getString(1).contains("KBRN_DENIZ_KAZASI")) {
                        return; // zaten guncel
                    }
                }
            }
            try (Statement st = c.createStatement()) {
                if (kisitVar) {
                    st.execute("ALTER TABLE olaylar DROP CHECK chk_olay_tur");
                }
                st.execute("ALTER TABLE olaylar ADD CONSTRAINT chk_olay_tur "
                         + "CHECK (tur IN ('DEPREM','YANGIN','TRAFIK_KAZASI','SEL','SAGLIK','TSUNAMI','ORMAN_YANGINI','KBRN_DENIZ_KAZASI'))");
            }
        } catch (SQLException e) {
            System.err.println("chk_olay_tur güncelleme uyarısı: " + e.getMessage());
        }
    }

    private static void yeniAfetEkipleriniEkle(Connection c) {
        try {
            try (Statement st = c.createStatement();
                 ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM bolgeler")) {
                if (!rs.next() || rs.getInt(1) < 15) {
                    return;
                }
            }
            Object[][] tohumlar = {
                    {"TIR-01",  "LOJISTIK_TIR", 2,  new String[][]{
                            {"Selim Karahan", "AFAD Lojistik Şefi", "05531112261"},
                            {"Yusuf Tekin", "Ağır Vasıta Operatörü", "05531112262"}
                    }},
                    {"TIR-02",  "LOJISTIK_TIR", 14, new String[][]{
                            {"İbrahim Çetin", "AFAD Lojistik Uzmanı", "05531112263"}
                    }},
                    {"UMKE-01", "UMKE",         6,  new String[][]{
                            {"Dr. Deniz Yılmaz", "UMKE Sorumlu Hekimi", "05541112264"},
                            {"Büşra Kılıç", "UMKE Paramedik", "05541112265"}
                    }},
                    {"UMKE-02", "UMKE",         11, new String[][]{
                            {"Dr. Kerem Özdemir", "UMKE Travma Uzmanı", "05541112266"}
                    }},
                    {"HEL-01",  "HELIKOPTER",   2,  new String[][]{
                            {"Kpt. Barış Korkmaz", "Hava Ambulans Pilotu", "05551112267"},
                            {"Dr. Melis Arı", "Uçuş Hekimi", "05551112268"}
                    }},
                    {"HEL-02",  "HELIKOPTER",   15, new String[][]{
                            {"Kpt. Oğuzhan Şen", "Hava Ambulans Pilotu", "05551112269"}
                    }},
                    {"VINC-01", "IS_MAKINESI",  7,  new String[][]{
                            {"Hasan Güler", "Ağır Vinç Operatörü", "05561112270"}
                    }},
                    {"VINC-02", "IS_MAKINESI",  10, new String[][]{
                            {"Ramazan Yalçın", "Ekskavatör Operatörü", "05561112271"}
                    }},
                    {"SG-01",   "SAHIL_GUVENLIK", 6, new String[][]{
                            {"Kd. Bçvş. Tarık Aydın", "Sahil Güvenlik Bot Kaptanı", "05571112272"},
                            {"Furkan Koç", "Deniz Kurtarma Uzmanı", "05571112273"}
                    }},
                    {"SG-02",   "SAHIL_GUVENLIK", 11, new String[][]{
                            {"Bçvş. Cemil Demirci", "Sahil Güvenlik Bot Kaptanı", "05571112274"}
                    }},
                    {"SG-03",   "SAHIL_GUVENLIK", 15, new String[][]{
                            {"Astsb. Mert Yıldırım", "Sahil Güvenlik Uzmanı", "05571112275"}
                    }},
                    {"DAL-01",  "SU_ALTI_KURTARMA", 7, new String[][]{
                            {"Kaan Soylu", "Kurbağa Adam / Başdalgıç", "05581112276"},
                            {"Eren Çakır", "Su Altı Kurtarma Dalgıcı", "05581112277"}
                    }},
                    {"DAL-02",  "SU_ALTI_KURTARMA", 14, new String[][]{
                            {"Uğur Kılıç", "Su Altı Arama Kurtarma", "05581112278"}
                    }},
                    {"AMB-08",  "AMBULANS",         13, new String[][]{
                            {"Dr. Yasemin Kurt", "Acil Tıp Hekimi", "05321112279"}
                    }},
                    {"AMB-09",  "AMBULANS",          1, new String[][]{
                            {"Emrah Akın", "Paramedik", "05321112280"}
                    }},
                    {"AMB-10",  "AMBULANS",          3, new String[][]{
                            {"Pınar Güngör", "Paramedik", "05321112281"}
                    }},
                    {"ITF-06",  "ITFAIYE",           7, new String[][]{
                            {"Sinan Balcı", "İtfaiye Çavuşu", "05431112282"}
                    }},
                    {"ITF-07",  "ITFAIYE",          15, new String[][]{
                            {"Gökhan Toprak", "İtfaiye Eri", "05431112283"}
                    }},
                    {"AFAD-04", "ARAMA_KURTARMA",    6, new String[][]{
                            {"Alper Karaca", "Enkaz Kurtarma Uzmanı", "05511112284"}
                    }},
                    {"AFAD-05", "ARAMA_KURTARMA",   11, new String[][]{
                            {"Cihan Özcan", "Arama Kurtarma Ekip Lideri", "05511112285"}
                    }},
                    {"AFAD-06", "ARAMA_KURTARMA",    2, new String[][]{
                            {"Serdar Yüksel", "Arama Kurtarma Uzmanı", "05511112286"}
                    }},
                    {"AFAD-07", "ARAMA_KURTARMA",   14, new String[][]{
                            {"Berkay Tunç", "Kentsel Arama Kurtarma", "05511112287"}
                    }},
                    {"POL-06",  "POLIS",             7, new String[][]{
                            {"Komiser Yiğit Şimşek", "Trafik Kriz Koordinatörü", "05551112288"}
                    }},
                    {"TIR-03",  "LOJISTIK_TIR",     10, new String[][]{
                            {"Orhan Bayram", "AFAD Lojistik Operatörü", "05531112289"}
                    }},
                    {"TIR-04",  "LOJISTIK_TIR",      7, new String[][]{
                            {"Metin Sönmez", "AFAD Lojistik Uzmanı", "05531112290"}
                    }},
                    {"UMKE-03", "UMKE",              4, new String[][]{
                            {"Dr. Arda Koçak", "UMKE Sorumlu Hekimi", "05541112291"}
                    }},
                    {"UMKE-04", "UMKE",             14, new String[][]{
                            {"Buse Aktaş", "UMKE Paramedik", "05541112292"}
                    }},
                    {"HEL-03",  "HELIKOPTER",        1, new String[][]{
                            {"Kpt. Hakan Altun", "Hava Ambulans Pilotu", "05551112293"}
                    }},
                    {"HEL-04",  "HELIKOPTER",       12, new String[][]{
                            {"Dr. Çağla Erol", "Hava Kurtarma Hekimi", "05551112294"}
                    }},
                    {"VINC-03", "IS_MAKINESI",       9, new String[][]{
                            {"Şahin Özer", "Ağır İş Makinesi Operatörü", "05561112295"}
                    }},
                    {"SG-04",   "SAHIL_GUVENLIK",    7, new String[][]{
                            {"Bçvş. Onur Tektaş", "Sahil Güvenlik Bot Kaptanı", "05571112296"}
                    }},
                    {"SG-05",   "SAHIL_GUVENLIK",    4, new String[][]{
                            {"Astsb. Emre Baş", "Boğaz SAR Kurtarma", "05571112297"}
                    }},
                    {"DAL-03",  "SU_ALTI_KURTARMA", 11, new String[][]{
                            {"Tuna Demirtaş", "Su Altı Kurtarma Dalgıcı", "05581112298"}
                    }},
                    {"DAL-04",  "SU_ALTI_KURTARMA",  6, new String[][]{
                            {"Batuhan Er", "Su Altı Arama Uzmanı", "05581112299"}
                    }},
                    {"UCAK-01", "YANGIN_UCAGI",      1, new String[][]{
                            {"Kpt. Koray Demirci", "OGM Yangın Uçağı Pilotu", "05591112301"},
                            {"İrem Tunç", "Hava Atış Koordinatörü", "05591112302"}
                    }},
                    {"UCAK-02", "YANGIN_UCAGI",      2, new String[][]{
                            {"Kpt. Levent Aksoy", "OGM Amfibik Pilot", "05591112303"}
                    }},
                    {"UCAK-03", "YANGIN_UCAGI",     15, new String[][]{
                            {"Kpt. Kemal Arslan", "OGM Yangın Uçağı Pilotu", "05591112304"}
                    }},
                    {"ARZ-01",  "ORMAN_ARAZOZU",     1, new String[][]{
                            {"Hasan Taş", "OGM Arazöz Şefi", "05591112305"},
                            {"Ömer Yıldız", "Orman Yangın İşçisi", "05591112306"}
                    }},
                    {"ARZ-02",  "ORMAN_ARAZOZU",     2, new String[][]{
                            {"Mustafa Kurt", "OGM Arazöz Operatörü", "05591112307"}
                    }},
                    {"ARZ-03",  "ORMAN_ARAZOZU",    10, new String[][]{
                            {"Rıza Karahan", "OGM Arazöz Şefi", "05591112308"}
                    }},
                    {"ARZ-04",  "ORMAN_ARAZOZU",    14, new String[][]{
                            {"Fatih Yalçın", "OGM Arazöz Operatörü", "05591112309"}
                    }},
                    {"IHA-01",  "KESIF_IHA",         3, new String[][]{
                            {"Selçuk Baydar", "İHA Uçuş Lideri", "05591112310"},
                            {"Büşra Aydın", "FLIR Termal Analist", "05591112311"}
                    }},
                    {"IHA-02",  "KESIF_IHA",         8, new String[][]{
                            {"Kerem Arıkan", "Otonom İHA Operatörü", "05591112312"}
                    }},
                    {"KBRN-01", "KBRN",              5, new String[][]{
                            {"Dr. Turgay Şen", "KBRN Kimya Uzmanı", "05591112313"}
                    }},
                    {"KBRN-02", "KBRN",              7, new String[][]{
                            {"Hale Tekin", "Hazmat Müdahale Şefi", "05591112314"}
                    }},
                    {"ALT-01",  "ENERJI_ALTYAPI",    4, new String[][]{
                            {"İbrahim Çelik", "İGDAŞ / BEDAŞ Şefi", "05591112315"}
                    }},
                    {"ALT-02",  "ENERJI_ALTYAPI",    9, new String[][]{
                            {"Mert Aksoy", "Mobil GSM Teknisyeni", "05591112316"}
                    }}
            };

            String kontrolSql = "SELECT id FROM ekipler WHERE kod = ?";
            String ekipSql = "INSERT INTO ekipler (kod, tur, merkez_bolge_id, konum_bolge_id) VALUES (?, ?, ?, ?)";
            String persSql = "INSERT INTO personel (ad_soyad, unvan, telefon, ekip_id) VALUES (?, ?, ?, ?)";

            try (PreparedStatement psKontrol = c.prepareStatement(kontrolSql);
                 PreparedStatement psEkip = c.prepareStatement(ekipSql, Statement.RETURN_GENERATED_KEYS);
                 PreparedStatement psPers = c.prepareStatement(persSql)) {
                for (Object[] t : tohumlar) {
                    String kod = (String) t[0];
                    psKontrol.setString(1, kod);
                    try (ResultSet rs = psKontrol.executeQuery()) {
                        if (rs.next()) {
                            continue;
                        }
                    }
                    String tur = (String) t[1];
                    int bolgeId = (Integer) t[2];
                    psEkip.setString(1, kod);
                    psEkip.setString(2, tur);
                    psEkip.setInt(3, bolgeId);
                    psEkip.setInt(4, bolgeId);
                    psEkip.executeUpdate();

                    int yeniId = 0;
                    try (ResultSet keys = psEkip.getGeneratedKeys()) {
                        if (keys.next()) {
                            yeniId = keys.getInt(1);
                        }
                    }
                    if (yeniId > 0) {
                        String[][] personeller = (String[][]) t[3];
                        for (String[] p : personeller) {
                            psPers.setString(1, p[0]);
                            psPers.setString(2, p[1]);
                            psPers.setString(3, p[2]);
                            psPers.setInt(4, yeniId);
                            psPers.executeUpdate();
                        }
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("Yeni afet ekipleri ekleme uyarısı: " + e.getMessage());
        }
    }

    private static void hastanelerTablosuEkle(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS hastaneler (
                        id           INT AUTO_INCREMENT PRIMARY KEY,
                        ad           VARCHAR(80) NOT NULL UNIQUE,
                        bolge_id     INT         NOT NULL,
                        toplam_yatak INT         NOT NULL DEFAULT 20,
                        dolu_yatak   INT         NOT NULL DEFAULT 0,
                        telefon      VARCHAR(20) NULL,
                        CONSTRAINT fk_hastane_bolge FOREIGN KEY (bolge_id) REFERENCES bolgeler(id),
                        CONSTRAINT chk_yatak CHECK (toplam_yatak > 0 AND dolu_yatak >= 0 AND dolu_yatak <= toplam_yatak)
                    ) ENGINE=InnoDB
                    """);
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM hastaneler")) {
                if (rs.next() && rs.getInt(1) == 0) {
                    st.execute("""
                            INSERT INTO hastaneler (ad, bolge_id, toplam_yatak, dolu_yatak, telefon) VALUES
                             ('İstanbul Tıp Fakültesi (Çapa)',      6,  35, 22, '02124142000'),
                             ('Başakşehir Çam ve Sakura Şehir',     2,  50, 18, '02129096000'),
                             ('Şişli Hamidiye Etfal EAH',           3,  25, 19, '02123735000'),
                             ('Bakırköy Dr. Sadi Konuk EAH',        7,  30, 16, '02124147171'),
                             ('Haydarpaşa Numune EAH',              9,  28, 17, '02165423232'),
                             ('Göztepe Prof. Dr. Süleyman Yalçın', 11,  32, 14, '02166065200'),
                             ('Ümraniye Eğitim ve Araştırma',      10,  26, 12, '02166321818'),
                             ('Kartal Dr. Lütfi Kırdar Şehir',     14,  40, 15, '02164583000')
                            """);
                }
            }
        }
    }

    private static void gorevHastaneKolonuEkle(Connection c) throws SQLException {
        if (!kolonVarMi(c, "gorevlendirmeler", "hastane_id")) {
            try (Statement st = c.createStatement()) {
                st.execute("ALTER TABLE gorevlendirmeler ADD COLUMN hastane_id INT NULL");
                st.execute("ALTER TABLE gorevlendirmeler ADD CONSTRAINT fk_gorev_hastane "
                         + "FOREIGN KEY (hastane_id) REFERENCES hastaneler(id) ON DELETE SET NULL");
            }
        }
    }

    private static void olayLoglariTablosuEkle(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS olay_loglari (
                        id             INT AUTO_INCREMENT PRIMARY KEY,
                        olay_id        INT          NOT NULL,
                        eski_durum     VARCHAR(20)  NULL,
                        yeni_durum     VARCHAR(20)  NOT NULL,
                        degisim_zamani DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        not_metni      VARCHAR(200) NULL,
                        CONSTRAINT fk_log_olay FOREIGN KEY (olay_id) REFERENCES olaylar(id) ON DELETE CASCADE
                    ) ENGINE=InnoDB
                    """);
        }
    }

    private static void hasarliBinalarTablosuEkle(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS hasarli_binalar (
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
                    ) ENGINE=InnoDB
                    """);
        }
    }

    private static void toplanmaAlanlariTablosuEkle(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS toplanma_alanlari (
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
                    ) ENGINE=InnoDB
                    """);
            int bolgeSay = 0;
            try (ResultSet rsBolge = st.executeQuery("SELECT COUNT(*) FROM bolgeler")) {
                if (rsBolge.next()) {
                    bolgeSay = rsBolge.getInt(1);
                }
            }
            if (bolgeSay < 15) {
                return;
            }
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM toplanma_alanlari")) {
                if (rs.next() && rs.getInt(1) == 0) {
                    st.execute("""
                            INSERT INTO toplanma_alanlari (ad, bolge_id, harita_x, harita_y, kapasite, dolu_kisi, cadir_sayisi) VALUES
                             ('Yenikapı Etkinlik Alanı',       6, 340.00, 384.00, 500, 0, 20),
                             ('Maçka Demokrasi Parkı',         4, 456.00, 220.00, 300, 0, 12),
                             ('Ataköy Olimpiyat Parkı',        7, 204.00, 378.00, 400, 0, 15),
                             ('Başakşehir Millet Bahçesi',     2, 145.00, 172.00, 450, 0, 18),
                             ('Yoğurtçu Parkı Toplanma Alanı',11, 626.00, 378.00, 350, 0, 14),
                             ('Maltepe Orhangazi Şehir Parkı',13, 748.00, 452.00, 600, 0, 25),
                             ('Ümraniye Millet Bahçesi',      10, 715.00, 166.00, 350, 0, 14),
                             ('Kartal Sahil Toplanma Alanı',  14, 838.00, 502.00, 400, 0, 16)
                            """);
                }
            }
        }
    }

    private static void triggerlariEkle(Connection c) throws SQLException {
        if (!triggerVarMi(c, "trg_olay_eklendi")) {
            try (Statement st = c.createStatement()) {
                st.execute("""
                        CREATE TRIGGER trg_olay_eklendi
                        AFTER INSERT ON olaylar
                        FOR EACH ROW
                        INSERT INTO olay_loglari (olay_id, eski_durum, yeni_durum, not_metni)
                        VALUES (NEW.id, NULL, NEW.durum, CONCAT('Yeni ihbar kaydı (Öncelik: ', NEW.oncelik, ')'))
                        """);
            } catch (SQLException e) {
                System.err.println("Trigger (insert) oluşturulamadı: " + e.getMessage());
            }
        }
        if (!triggerVarMi(c, "trg_olay_durum_log")) {
            try (Statement st = c.createStatement()) {
                st.execute("""
                        CREATE TRIGGER trg_olay_durum_log
                        AFTER UPDATE ON olaylar
                        FOR EACH ROW
                        BEGIN
                            IF OLD.durum <> NEW.durum THEN
                                INSERT INTO olay_loglari (olay_id, eski_durum, yeni_durum, not_metni)
                                VALUES (NEW.id, OLD.durum, NEW.durum, 'Durum değişikliği (MySQL Trigger)');
                            END IF;
                        END
                        """);
            } catch (SQLException e) {
                System.err.println("Trigger (update) oluşturulamadı: " + e.getMessage());
            }
        }
    }

    private static void storedProcedureEkle(Connection c) throws SQLException {
        if (!prosedurVarMi(c, "sp_bolge_ozet")) {
            try (Statement st = c.createStatement()) {
                st.execute("""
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
                        END
                        """);
            } catch (SQLException e) {
                System.err.println("Stored Procedure oluşturulamadı: " + e.getMessage());
            }
        }
    }

    private static boolean kolonVarMi(Connection c, String tablo, String kolon) throws SQLException {
        String sql = "SELECT COUNT(*) FROM information_schema.COLUMNS "
                   + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, tablo);
            ps.setString(2, kolon);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    private static boolean triggerVarMi(Connection c, String ad) throws SQLException {
        String sql = "SELECT COUNT(*) FROM information_schema.TRIGGERS "
                   + "WHERE TRIGGER_SCHEMA = DATABASE() AND TRIGGER_NAME = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, ad);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    private static boolean prosedurVarMi(Connection c, String ad) throws SQLException {
        String sql = "SELECT COUNT(*) FROM information_schema.ROUTINES "
                   + "WHERE ROUTINE_SCHEMA = DATABASE() AND ROUTINE_TYPE = 'PROCEDURE' AND ROUTINE_NAME = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, ad);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }
}
