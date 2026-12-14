package afet112.exception;

/**
 * Veritabani islemlerinde olusan hatalari sarmalar.
 * RuntimeException (unchecked) secildi; boylece her katmanda SQLException
 * yakalamak zorunda kalmayiz, hata GUI'de tek noktadan gosterilir.
 */
public class VeritabaniException extends RuntimeException {

    public VeritabaniException(String mesaj) {
        super(mesaj);
    }

    public VeritabaniException(String mesaj, Throwable sebep) {
        super(mesaj, sebep);
    }
}
