package dev.dealscout;

import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Offline source. Generates Amazon-style search-result HTML (synthetic products with prices that
 * drift on every fetch) and feeds it through the real {@link AmazonParser}.
 */
public final class SampleSource implements DealSource {
    private record Template(String title, double basePrice) {}

    private static final List<Template> CATALOG = List.of(
            new Template("Wireless Noise Cancelling Headphones", 129.99),
            new Template("USB-C Fast Charger 65W", 29.99),
            new Template("Mechanical Keyboard RGB Tenkeyless", 79.99),
            new Template("4K Action Camera Waterproof", 99.00),
            new Template("Portable SSD 1TB USB 3.2", 94.50),
            new Template("Smart LED Light Bulbs 4-Pack", 24.99),
            new Template("Bluetooth Speaker Waterproof", 49.99),
            new Template("Gaming Mouse 16000 DPI", 39.99),
            new Template("Robot Vacuum Cleaner Self-Charging", 219.00),
            new Template("Stainless Steel Water Bottle 1L", 21.95),
            new Template("Fitness Tracker Heart Rate Monitor", 59.90),
            new Template("Laptop Stand Adjustable Aluminum", 32.49),
            new Template("Webcam 1080p with Microphone", 44.99),
            new Template("Air Fryer 5.8 Quart Digital", 89.99),
            new Template("Electric Toothbrush Rechargeable", 36.00),
            new Template("Wireless Earbuds Bluetooth 5.3", 34.99),
            new Template("HDMI Cable 4K 2m 3-Pack", 15.99),
            new Template("Memory Card 128GB microSD", 17.49),
            new Template("Tablet 10 inch 64GB", 149.00),
            new Template("Monitor 27 inch IPS 144Hz", 179.99),
            new Template("Power Bank 20000mAh", 27.99),
            new Template("Coffee Maker Programmable 12-Cup", 54.95));

    private final AtomicInteger round = new AtomicInteger();
    private final long seed;

    public SampleSource() { this(42); }

    public SampleSource(long seed) { this.seed = seed; }

    @Override
    public List<Deal> fetch(String query) {
        return AmazonParser.parse(generateHtml(query, round.getAndIncrement()));
    }

    /** Builds the synthetic results page for a query and refresh round. Deterministic for a given seed. */
    public String generateHtml(String query, int roundNo) {
        String q = query == null ? "" : query.toLowerCase(Locale.ROOT).trim();
        StringBuilder html = new StringBuilder("<html><body><div class=\"s-main-slot\">\n");
        // A non-product slot, which real pages contain and the parser must ignore.
        html.append("<div data-asin=\"\" class=\"s-widget\"><h2>Sponsored banner</h2></div>\n");
        for (int i = 0; i < CATALOG.size(); i++) {
            Template t = CATALOG.get(i);
            if (!q.isEmpty() && !matches(t.title().toLowerCase(Locale.ROOT), q)) continue;
            Random rnd = new Random(seed * 31 + i * 7919L + roundNo * 104729L);
            String asin = String.format("B0%08d", 10_000_000 + i * 137_911);
            double list = t.basePrice();
            double factor = 0.55 + rnd.nextDouble() * 0.5;           // 55%..105% of list
            double price = Math.round(list * factor * 100) / 100.0;
            boolean outOfStock = rnd.nextInt(12) == 0;
            html.append("<div data-component-type=\"s-search-result\" data-asin=\"").append(asin).append("\">")
                .append("<img class=\"s-image\" src=\"https://m.media-amazon.com/images/I/").append(asin).append(".jpg\">")
                .append("<h2><a href=\"/dp/").append(asin).append("\"><span>").append(t.title()).append("</span></a></h2>");
            if (!outOfStock) {
                html.append("<span class=\"a-price\"><span class=\"a-offscreen\">").append(fmt(price)).append("</span></span>");
                if (price < list) {
                    html.append("<span class=\"a-price a-text-price\"><span class=\"a-offscreen\">")
                        .append(fmt(list)).append("</span></span>");
                }
            } else {
                html.append("<span>Currently unavailable.</span>");
            }
            html.append("</div>\n");
        }
        return html.append("</div></body></html>").toString();
    }

    private static boolean matches(String title, String query) {
        for (String word : query.split("\\s+")) if (!title.contains(word)) return false;
        return true;
    }

    private static String fmt(double v) {
        return String.format(Locale.US, "$%,.2f", v);
    }

    @Override
    public String name() { return "sample"; }
}
