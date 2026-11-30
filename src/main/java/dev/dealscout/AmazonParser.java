package dev.dealscout;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Extracts deals from an Amazon search-results HTML page. Cards without a visible price are skipped. */
public final class AmazonParser {
    public static final String BASE_URL = "https://www.amazon.com";

    private AmazonParser() {}

    public static boolean isCaptcha(String html) {
        return html.contains("api-services-support@amazon.com") || html.contains("Type the characters you see");
    }

    public static List<Deal> parse(String html) {
        Document doc = Jsoup.parse(html, BASE_URL);
        List<Deal> deals = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (Element card : doc.select("div[data-asin]")) {
            String asin = card.attr("data-asin").trim();
            if (asin.isEmpty() || !seen.add(asin)) continue;
            parseCard(card, asin).ifPresent(deals::add);
        }
        return deals;
    }

    private static Optional<Deal> parseCard(Element card, String asin) {
        Element titleEl = card.selectFirst("h2");
        String title = titleEl == null ? "" : titleEl.text().trim();
        if (title.isEmpty() && titleEl != null) title = titleEl.attr("aria-label").trim();
        if (title.isEmpty()) return Optional.empty();

        Element priceEl = card.selectFirst(".a-price:not(.a-text-price) .a-offscreen");
        if (priceEl == null) return Optional.empty();
        String priceText = priceEl.text();
        Optional<Double> price = PriceParser.parse(priceText);
        if (price.isEmpty() || price.get() <= 0) return Optional.empty();

        double list = 0;
        Element listEl = card.selectFirst(".a-price.a-text-price .a-offscreen");
        if (listEl != null) list = PriceParser.parse(listEl.text()).orElse(0.0);

        Element img = card.selectFirst("img.s-image");
        return Optional.of(new Deal(asin, title, price.get(), list, PriceParser.currencyOf(priceText),
                BASE_URL + "/dp/" + asin, img == null ? "" : img.absUrl("src")));
    }
}
