package dev.dealscout;

/** Filter and sort options for listing deals. */
public record DealQuery(String text, double maxPrice, double minDiscount, String sort, int limit) {
    public static DealQuery defaults() { return new DealQuery("", Double.MAX_VALUE, 0, "price", 50); }
}
