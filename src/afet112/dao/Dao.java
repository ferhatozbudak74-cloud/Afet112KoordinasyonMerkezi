package afet112.dao;

import java.util.List;
import java.util.Optional;

/**
 * Generic CRUD arayuzu.
 *
 * @param <T>  varlik (entity) tipi
 * @param <ID> birincil anahtar tipi
 */
public interface Dao<T, ID> {

    List<T> tumunuGetir();

    Optional<T> idIleGetir(ID id);

    T ekle(T nesne);

    void guncelle(T nesne);

    void sil(ID id);
}
