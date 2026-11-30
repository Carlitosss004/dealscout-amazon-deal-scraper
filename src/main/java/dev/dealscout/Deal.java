package dev.dealscout;

/** A single product offer scraped from a listing page. listPrice is 0 when no strike-through price is shown. */
public record Deal(String asin, String title, double price, double listPrice, String currency,
                   String url, String imageUrl) {

    /** Discount versus the list price in percent (0 when unknown). */
    public double discountPercent() {
        if (listPrice <= price || listPrice <= 0) return 0;
        return Math.round((listPrice - price) / listPrice * 1000.0) / 10.0;
    }
}
