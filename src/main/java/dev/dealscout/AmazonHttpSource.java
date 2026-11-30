package dev.dealscout;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

/** Live scraper: requests Amazon search results sorted by lowest price, with retries and captcha detection. */
public final class AmazonHttpSource implements DealSource {
    private static final String USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36";

    private final HttpClient client;
    private final String baseUrl;
    private final int maxAttempts;
    private final long backoffMillis;

    public AmazonHttpSource() { this(AmazonParser.BASE_URL, 3, 1500); }

    public AmazonHttpSource(String baseUrl, int maxAttempts, long backoffMillis) {
        this.baseUrl = baseUrl;
        this.maxAttempts = maxAttempts;
        this.backoffMillis = backoffMillis;
        this.client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL).build();
    }

    @Override
    public List<Deal> fetch(String query) throws ScrapeException {
        String url = baseUrl + "/s?k=" + URLEncoder.encode(query, StandardCharsets.UTF_8) + "&s=price-asc-rank";
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20))
                .header("User-Agent", USER_AGENT).header("Accept-Language", "en-US,en;q=0.9")
                .header("Accept", "text/html").GET().build();
        ScrapeException last = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
                int status = res.statusCode();
                if (status == 200) {
                    if (AmazonParser.isCaptcha(res.body())) {
                        throw new ScrapeException("Amazon served a captcha page; try again later or use --source sample");
                    }
                    return AmazonParser.parse(res.body());
                }
                last = new ScrapeException("Unexpected HTTP status " + status);
                if (status != 429 && status < 500) throw last;
            } catch (IOException e) {
                last = new ScrapeException("Network error: " + e.getMessage(), e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ScrapeException("Interrupted", e);
            }
            if (attempt < maxAttempts) {
                try {
                    Thread.sleep(backoffMillis * attempt);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new ScrapeException("Interrupted", e);
                }
            }
        }
        throw last;
    }

    @Override
    public String name() { return "amazon-live"; }
}
