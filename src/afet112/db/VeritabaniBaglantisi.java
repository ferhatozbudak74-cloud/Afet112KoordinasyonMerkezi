package afet112.db;

import afet112.exception.VeritabaniException;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Veritabani baglanti yoneticisi - Singleton tasarim deseni.
 * Ayarlar src/db.properties dosyasindan okunur.
 * <p>
 * Her islem kendi baglantisini acip try-with-resources ile kapatir; bu sayede
 * simulasyon thread'i ve arayuz thread'i ayni anda guvenle calisabilir.
 */
public final class VeritabaniBaglantisi {

    private static volatile VeritabaniBaglantisi ornek;

    private final String url;
    private final String kullanici;
    private final String sifre;

    private VeritabaniBaglantisi() {
        Properties ayarlar = new Properties();
        try (InputStream in = VeritabaniBaglantisi.class.getResourceAsStream("/db.properties")) {
            if (in != null) {
                ayarlar.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            System.err.println("db.properties okunamadı, varsayılan ayarlar kullanılacak: " + e.getMessage());
        }
        this.url = ayarlar.getProperty("db.url",
                "jdbc:mysql://localhost:3306/afet112?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Istanbul");
        this.kullanici = ayarlar.getProperty("db.kullanici", "root");
        this.sifre = ayarlar.getProperty("db.sifre", "");

        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new VeritabaniException(
                    "MySQL JDBC sürücüsü bulunamadı!\n"
                  + "lib klasöründeki mysql-connector-j-x.x.x.jar dosyasını\n"
                  + "Eclipse'te Build Path'e eklediğinizden emin olun.", e);
        }
    }

    public static VeritabaniBaglantisi getInstance() {
        if (ornek == null) {
            synchronized (VeritabaniBaglantisi.class) {
                if (ornek == null) {
                    ornek = new VeritabaniBaglantisi();
                }
            }
        }
        return ornek;
    }

    public Connection baglantiAl() throws SQLException {
        return DriverManager.getConnection(url, kullanici, sifre);
    }

    /** Uygulama acilisinda baglantiyi test eder; sorun varsa anlasilir bir mesaj firlatir. */
    public void baglantiyiTestEt() {
        try (Connection c = baglantiAl()) {
            if (!c.isValid(3)) {
                throw new VeritabaniException("Veritabanı bağlantısı geçersiz.");
            }
        } catch (SQLException e) {
            throw new VeritabaniException(
                    "Veritabanına bağlanılamadı!\n\n"
                  + "URL: " + url + "\nKullanıcı: " + kullanici + "\n\n"
                  + "Kontrol edin:\n"
                  + " 1) MySQL servisi çalışıyor mu?\n"
                  + " 2) veritabani/afet112.sql scripti Workbench'te çalıştırıldı mı?\n"
                  + " 3) src/db.properties içindeki kullanıcı adı / şifre doğru mu?\n\n"
                  + "Hata: " + e.getMessage(), e);
        }
    }
}
