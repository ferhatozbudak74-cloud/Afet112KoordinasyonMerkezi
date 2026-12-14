package afet112.service;

import afet112.model.Bolge;

import java.util.List;

/**
 * Dijkstra ile hesaplanmis bir rota.
 *
 * @param yol      baslangictan hedefe gecilen bolgeler (sirali)
 * @param mesafeKm toplam mesafe
 */
public record Rota(List<Bolge> yol, double mesafeKm) {

    public Bolge baslangic() {
        return yol.get(0);
    }

    public Bolge hedef() {
        return yol.get(yol.size() - 1);
    }

    /** Ayni rotanin ters yonu (donus yolu icin). */
    public Rota ters() {
        List<Bolge> tersYol = new java.util.ArrayList<>(yol);
        java.util.Collections.reverse(tersYol);
        return new Rota(List.copyOf(tersYol), mesafeKm);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < yol.size(); i++) {
            if (i > 0) sb.append(" → ");
            sb.append(yol.get(i).getAd());
        }
        return sb + String.format(" (%.1f km)", mesafeKm);
    }
}
