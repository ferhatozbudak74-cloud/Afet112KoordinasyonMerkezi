package afet112.model;

/**
 * Canli tatbikat sirasinda kriz komutanina sunulan iki secenekli (A/B) acil karar karti.
 */
public record KrizKarari(
        String id,
        String baslik,
        String durumOzeti,
        String secenekAEtiket,
        String secenekAAciklama,
        String secenekBEtiket,
        String secenekBAciklama,
        int sureSn
) {
}
