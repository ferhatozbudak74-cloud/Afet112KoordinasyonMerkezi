package afet112.dao;

import afet112.db.VeritabaniBaglantisi;
import afet112.exception.VeritabaniException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Tum DAO siniflarinin ortak yardimci metotlari.
 * JDBC tekrarini (boilerplate) tek yerde toplar. Her sorgu PreparedStatement ile
 * calisir; bu SQL Injection saldirilarina karsi koruma saglar.
 */
public abstract class TemelDao {

    protected Connection baglanti() throws SQLException {
        return VeritabaniBaglantisi.getInstance().baglantiAl();
    }

    /** SELECT sorgusu calistirir, her satiri eslestirici ile nesneye cevirir. */
    protected <R> List<R> sorgula(String sql, SatirEslestirici<R> eslestirici, Object... parametreler) {
        List<R> sonuc = new ArrayList<>();
        try (Connection c = baglanti();
             PreparedStatement ps = c.prepareStatement(sql)) {
            parametreleriAyarla(ps, parametreler);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    sonuc.add(eslestirici.esle(rs));
                }
            }
        } catch (SQLException e) {
            throw new VeritabaniException("Sorgu hatası: " + e.getMessage(), e);
        }
        return sonuc;
    }

    protected <R> Optional<R> tekSorgula(String sql, SatirEslestirici<R> eslestirici, Object... parametreler) {
        List<R> liste = sorgula(sql, eslestirici, parametreler);
        return liste.isEmpty() ? Optional.empty() : Optional.of(liste.get(0));
    }

    /** COUNT(*) gibi tek sayi donduren sorgular icin. */
    protected int sayiSorgula(String sql, Object... parametreler) {
        return tekSorgula(sql, rs -> rs.getInt(1), parametreler).orElse(0);
    }

    /** INSERT / UPDATE / DELETE calistirir, etkilenen satir sayisini dondurur. */
    protected int calistir(String sql, Object... parametreler) {
        try (Connection c = baglanti();
             PreparedStatement ps = c.prepareStatement(sql)) {
            parametreleriAyarla(ps, parametreler);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new VeritabaniException(hataMesaji(e), e);
        }
    }

    /** INSERT calistirir ve otomatik uretilen id'yi dondurur. */
    protected int ekleVeIdAl(String sql, Object... parametreler) {
        try (Connection c = baglanti();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            parametreleriAyarla(ps, parametreler);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
            throw new VeritabaniException("Eklenen kaydın id değeri alınamadı.");
        } catch (SQLException e) {
            throw new VeritabaniException(hataMesaji(e), e);
        }
    }

    private void parametreleriAyarla(PreparedStatement ps, Object... parametreler) throws SQLException {
        for (int i = 0; i < parametreler.length; i++) {
            Object p = parametreler[i];
            int indeks = i + 1;
            if (p == null) {
                ps.setNull(indeks, Types.NULL);
            } else if (p instanceof Enum<?> e) {
                ps.setString(indeks, e.name());
            } else if (p instanceof LocalDateTime t) {
                ps.setTimestamp(indeks, Timestamp.valueOf(t));
            } else {
                ps.setObject(indeks, p);
            }
        }
    }

    private String hataMesaji(SQLException e) {
        // 1062 = Duplicate entry, 1451 = foreign key engeli
        return switch (e.getErrorCode()) {
            case 1062 -> "Bu kayıt zaten mevcut (benzersiz alan tekrarı).";
            case 1451 -> "Bu kayıt başka kayıtlar tarafından kullanıldığı için silinemez.";
            case 1452 -> "İlişkili kayıt bulunamadı (geçersiz yabancı anahtar).";
            default -> "Veritabanı hatası: " + e.getMessage();
        };
    }

    protected static LocalDateTime zaman(ResultSet rs, String kolon) throws SQLException {
        Timestamp t = rs.getTimestamp(kolon);
        return t == null ? null : t.toLocalDateTime();
    }

    protected static Integer nullableInt(ResultSet rs, String kolon) throws SQLException {
        int deger = rs.getInt(kolon);
        return rs.wasNull() ? null : deger;
    }
}
