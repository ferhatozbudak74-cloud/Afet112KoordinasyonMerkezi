package afet112.model;

import java.util.Objects;

/** Haritadaki bir bolge (ilce). Graf yapisindaki bir dugumu temsil eder. */
public class Bolge {

    private final int id;
    private final String ad;
    private final int x;
    private final int y;
    private final int nufus;

    public Bolge(int id, String ad, int x, int y, int nufus) {
        this.id = id;
        this.ad = ad;
        this.x = x;
        this.y = y;
        this.nufus = nufus;
    }

    public int getId() {
        return id;
    }

    public String getAd() {
        return ad;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getNufus() {
        return nufus;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Bolge)) return false;
        return id == ((Bolge) o).id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return ad;
    }
}
