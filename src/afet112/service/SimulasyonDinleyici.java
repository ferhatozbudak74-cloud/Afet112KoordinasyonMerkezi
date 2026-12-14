package afet112.service;

/**
 * Observer (Gozlemci) deseni: simulasyondaki degisiklikleri arayuze bildirir.
 * Not: Bu metotlar simulasyon thread'inden cagrilir; arayuz tarafinda
 * SwingUtilities.invokeLater ile EDT'ye gecilmelidir.
 */
public interface SimulasyonDinleyici {

    /** Canli olay akisina yazilacak mesaj. */
    void gunlukMesaji(String mesaj);

    /** Ekip veya olay durumlarinda degisiklik oldu; tablolar yenilenmeli. */
    void durumDegisti();
}
