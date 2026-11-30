package dev.dealscout;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PriceParserTest {
    @Test void usFormat() { assertEquals(1299.99, PriceParser.parse("$1,299.99").get(), 1e-9); }
    @Test void europeanFormat() { assertEquals(1299.99, PriceParser.parse("1.299,99 €").get(), 1e-9); }
    @Test void commaDecimal() { assertEquals(12.5, PriceParser.parse("EUR 12,50").get(), 1e-9); }
    @Test void thousandsOnly() { assertEquals(1299.0, PriceParser.parse("$1,299").get(), 1e-9); }
    @Test void plainInteger() { assertEquals(25.0, PriceParser.parse("£25").get(), 1e-9); }
    @Test void garbage() {
        assertTrue(PriceParser.parse("Currently unavailable").isEmpty());
        assertTrue(PriceParser.parse(null).isEmpty());
        assertTrue(PriceParser.parse("").isEmpty());
    }
    @Test void currency() {
        assertEquals("EUR", PriceParser.currencyOf("12,50 €"));
        assertEquals("GBP", PriceParser.currencyOf("£3"));
        assertEquals("USD", PriceParser.currencyOf("$3"));
    }
}
