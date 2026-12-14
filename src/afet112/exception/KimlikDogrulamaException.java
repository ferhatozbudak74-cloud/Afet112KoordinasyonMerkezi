package afet112.exception;

/** Kullanici adi / sifre hatali oldugunda firlatilir. */
public class KimlikDogrulamaException extends Exception {

    public KimlikDogrulamaException(String mesaj) {
        super(mesaj);
    }
}
