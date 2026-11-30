package dev.dealscout;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DealServiceTest {
    private static DealSource fixed(List<Deal> deals) {
        return new DealSource() {
            public List<Deal> fetch(String q) { return deals; }
            public String name() { return "fixed"; }
        };
    }

    private static Deal deal(String asin, String title, double price, double list) {
        return new Deal(asin, title, price, list, "USD", "u", "");
    }

    private final List<Deal> data = List.of(deal("A", "Blue Mouse", 20, 40), deal("B", "Red Mouse", 10, 12),
            deal("C", "Green Keyboard", 15, 60));

    @Test void sortsAndFilters() throws Exception {
        DealService s = new DealService(fixed(data), new PriceHistory(null));
        assertEquals(3, s.refresh(""));
        assertEquals("B", s.query(DealQuery.defaults()).get(0).asin());
        assertEquals("C", s.query(new DealQuery("", Double.MAX_VALUE, 0, "discount", 10)).get(0).asin());
        assertEquals(List.of("B", "A"), s.query(new DealQuery("mouse", Double.MAX_VALUE, 0, "price", 10)).stream().map(Deal::asin).toList());
        assertEquals(1, s.query(new DealQuery("", 12, 0, "price", 10)).size());
        assertEquals(2, s.query(new DealQuery("", 100, 50, "price", 10)).size());
        assertEquals(1, s.query(new DealQuery("", 100, 0, "price", 1)).size());
    }

    @Test void sourceFailurePropagatesAndKeepsCatalog() throws Exception {
        boolean[] fail = {false};
        DealSource src = new DealSource() {
            public List<Deal> fetch(String q) throws ScrapeException {
                if (fail[0]) throw new ScrapeException("boom");
                return data;
            }
            public String name() { return "flaky"; }
        };
        DealService s = new DealService(src, new PriceHistory(null));
        s.refresh("");
        fail[0] = true;
        assertThrows(ScrapeException.class, () -> s.refresh(""));
        assertEquals(3, s.query(DealQuery.defaults()).size());
    }

    @Test void historyPersistsAndDetectsAllTimeLow(@TempDir Path dir) throws Exception {
        Path f = dir.resolve("h.tsv");
        PriceHistory h = new PriceHistory(f);
        h.record(List.of(deal("A", "x", 30, 0)), java.time.Instant.ofEpochSecond(100));
        h.record(List.of(deal("A", "x", 20, 0)), java.time.Instant.ofEpochSecond(200));
        PriceHistory reloaded = new PriceHistory(f);
        assertEquals(2, reloaded.of("A").size());
        assertEquals(20.0, reloaded.lowest("A").getAsDouble());
        DealService s = new DealService(fixed(List.of(deal("A", "x", 20, 0))), reloaded);
        assertTrue(s.isAllTimeLow(deal("A", "x", 20, 0)));
        assertFalse(s.isAllTimeLow(deal("A", "x", 25, 0)));
    }

    @Test void corruptHistoryLinesAreSkipped(@TempDir Path dir) throws Exception {
        Path f = dir.resolve("h.tsv");
        Files.writeString(f, "A\t100\t5.0\nbroken line\nA\tNaNx\t3\n");
        assertEquals(1, new PriceHistory(f).of("A").size());
    }
}
