package afet112.model;

/**
 * Istanbul haritasinda gorsel olarak cizilen ve yangin senaryolarinin odaklandigi gercek orman kusaklari.
 */
public enum IstanbulOrmani {

    BELGRAD("Belgrad Ormanı", "Avrupa", 1, 355, 86, 56, 32),
    SAMLAR("Şamlar Ormanı", "Avrupa", 2, 130, 88, 54, 28),
    BEYKOZ("Beykoz / Polonezköy", "Anadolu", 10, 635, 82, 60, 32),
    ALEMDAG("Alemdağ Ormanı", "Anadolu", 10, 815, 135, 62, 36),
    AYDOS("Aydos Ormanı", "Anadolu", 14, 880, 345, 56, 34),
    OMERLI("Ömerli / Ballıca", "Anadolu", 15, 965, 395, 50, 32);

    private final String ad;
    private final String yaka;
    private final int bolgeId;
    private final double haritaX;
    private final double haritaY;
    private final double yaricapX;
    private final double yaricapY;

    IstanbulOrmani(String ad, String yaka, int bolgeId,
                   double haritaX, double haritaY, double yaricapX, double yaricapY) {
        this.ad = ad;
        this.yaka = yaka;
        this.bolgeId = bolgeId;
        this.haritaX = haritaX;
        this.haritaY = haritaY;
        this.yaricapX = yaricapX;
        this.yaricapY = yaricapY;
    }

    public String getAd() {
        return ad;
    }

    public String getYaka() {
        return yaka;
    }

    public int getBolgeId() {
        return bolgeId;
    }

    public double getHaritaX() {
        return haritaX;
    }

    public double getHaritaY() {
        return haritaY;
    }

    public double getYaricapX() {
        return yaricapX;
    }

    public double getYaricapY() {
        return yaricapY;
    }

    /** Verilen ilceye en uygun / en yakin Istanbul ormanini dondurur. */
    public static IstanbulOrmani enYakinOrman(Bolge bolge) {
        if (bolge == null) return BELGRAD;
        IstanbulOrmani eslesen = null;
        double minEslesme = Double.POSITIVE_INFINITY;
        for (IstanbulOrmani o : values()) {
            if (o.bolgeId == bolge.getId()) {
                double d = Math.hypot(o.haritaX - bolge.getX(), o.haritaY - bolge.getY());
                if (d < minEslesme) {
                    minEslesme = d;
                    eslesen = o;
                }
            }
        }
        if (eslesen != null) return eslesen;

        IstanbulOrmani enYakin = BELGRAD;
        double minD = Double.POSITIVE_INFINITY;
        for (IstanbulOrmani o : values()) {
            double d = Math.hypot(o.haritaX - bolge.getX(), o.haritaY - bolge.getY());
            if (d < minD) {
                minD = d;
                enYakin = o;
            }
        }
        return enYakin;
    }

    @Override
    public String toString() {
        return ad + " (" + yaka + ")";
    }
}
