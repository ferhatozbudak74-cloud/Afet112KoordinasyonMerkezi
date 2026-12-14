package afet112.dao;

import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * ResultSet'teki bir satiri nesneye ceviren fonksiyonel arayuz.
 * Lambda ifadeleriyle kullanilir:  rs -> new Bolge(rs.getInt("id"), ...)
 */
@FunctionalInterface
public interface SatirEslestirici<T> {

    T esle(ResultSet rs) throws SQLException;
}
