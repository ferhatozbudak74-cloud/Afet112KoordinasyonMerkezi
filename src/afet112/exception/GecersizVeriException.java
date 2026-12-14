package afet112.exception;

/** Kullanicinin girdigi veri gecersiz oldugunda firlatilir (checked exception). */
public class GecersizVeriException extends Exception {

    public GecersizVeriException(String mesaj) {
        super(mesaj);
    }
}
