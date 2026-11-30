package dev.dealscout;

import java.io.IOException;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Holds the current catalog of deals, refreshes it from a source and answers "what is cheapest?" queries. */
public final class DealService {
    private final DealSource source;
    private final PriceHistory history;
    private final Map<String, Deal> catalog = new LinkedHashMap<>();
    private Instant lastRefresh;

    public DealService(DealSource source, PriceHistory history) {
        this.source = source;
        this.history = history;
    }

    public synchronized int refresh(String searchTerm) throws ScrapeException {
        List<Deal> fresh = source.fetch(searchTerm);
        try {
            history.record(fresh, Instant.now());
        } catch (IOException e) {
            throw new ScrapeException("Could not persist price history: " + e.getMessage(), e);
        }
        catalog.clear();
        fresh.forEach(d -> catalog.put(d.asin(), d));
        lastRefresh = Instant.now();
        return fresh.size();
    }

    public synchronized List<Deal> query(DealQuery q) {
        String text = q.text() == null ? "" : q.text().toLowerCase(Locale.ROOT).trim();
        Comparator<Deal> order = switch (q.sort() == null ? "price" : q.sort()) {
            case "discount" -> Comparator.comparingDouble(Deal::discountPercent).reversed();
            case "savings" -> Comparator.comparingDouble((Deal d) -> d.listPrice() > d.price() ? d.listPrice() - d.price() : 0).reversed();
            default -> Comparator.comparingDouble(Deal::price);
        };
        return catalog.values().stream()
                .filter(d -> text.isEmpty() || d.title().toLowerCase(Locale.ROOT).contains(text))
                .filter(d -> d.price() <= q.maxPrice())
                .filter(d -> d.discountPercent() >= q.minDiscount())
                .sorted(order.thenComparing(Deal::price))
                .limit(Math.max(1, q.limit()))
                .toList();
    }

    public PriceHistory history() { return history; }

    public String sourceName() { return source.name(); }

    public synchronized Instant lastRefresh() { return lastRefresh; }

    /** True when the deal's current price equals the lowest price ever recorded and there is more than one observation. */
    public boolean isAllTimeLow(Deal d) {
        return history.of(d.asin()).size() > 1 && history.lowest(d.asin()).orElse(Double.MAX_VALUE) >= d.price();
    }
}
