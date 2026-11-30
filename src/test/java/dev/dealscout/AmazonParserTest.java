package dev.dealscout;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class AmazonParserTest {
    private static final String HTML = """
            <div data-asin="B000000001"><img class="s-image" src="https://img/a.jpg">
              <h2><a href="/dp/B000000001"><span>Cheap Widget</span></a></h2>
              <span class="a-price"><span class="a-offscreen">$8.00</span></span>
              <span class="a-price a-text-price"><span class="a-offscreen">$10.00</span></span></div>
            <div data-asin="B000000002"><h2><span>No Price Item</span></h2><span>Currently unavailable</span></div>
            <div data-asin=""><h2>Banner</h2></div>
            <div data-asin="B000000001"><h2><span>Duplicate</span></h2><span class="a-price"><span class="a-offscreen">$1.00</span></span></div>
            <div data-asin="B000000003"><h2><span>Plain</span></h2><span class="a-price"><span class="a-offscreen">$5.50</span></span></div>
            """;

    @Test void parsesPricedCardsOnly() {
        List<Deal> deals = AmazonParser.parse(HTML);
        assertEquals(2, deals.size());
        Deal d = deals.get(0);
        assertEquals("B000000001", d.asin());
        assertEquals("Cheap Widget", d.title());
        assertEquals(8.0, d.price());
        assertEquals(10.0, d.listPrice());
        assertEquals(20.0, d.discountPercent());
        assertEquals("https://www.amazon.com/dp/B000000001", d.url());
        assertEquals(0, deals.get(1).discountPercent());
    }

    @Test void detectsCaptcha() {
        assertTrue(AmazonParser.isCaptcha("<p>Type the characters you see in this image</p>"));
        assertFalse(AmazonParser.isCaptcha(HTML));
    }
}
