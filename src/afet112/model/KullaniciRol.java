package afet112.model;

/** Kullanici yetki rolleri. */
public enum KullaniciRol {

    YONETICI("Yönetici"),
    OPERATOR("Operatör");

    private final String etiket;

    KullaniciRol(String etiket) {
        this.etiket = etiket;
    }

    public String getEtiket() {
        return etiket;
    }

    @Override
    public String toString() {
        return etiket;
    }
}
