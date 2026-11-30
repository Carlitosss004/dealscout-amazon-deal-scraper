package dev.dealscout;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.Test;

class SampleAndWebTest {
    @Test void sampleIsDeterministicAndDrifts() {
        List<Deal> a = new SampleSource(1).fetch("");
        List<Deal> b = new SampleSource(1).fetch("");
        assertEquals(a, b);
        SampleSource s = new SampleSource(1);
        assertNotEquals(s.fetch(""), s.fetch(""));
        assertFalse(a.isEmpty());
        assertTrue(a.stream().allMatch(d -> d.price() > 0));
    }

    @Test void sampleHonoursQuery() {
        List<Deal> d = new SampleSource().fetch("usb-c charger");
        assertEquals(1, d.size());
        assertTrue(d.get(0).title().contains("Charger"));
    }

    @Test void jsonEscapes() {
        java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("a", "x\"y\n");
        m.put("b", java.util.Arrays.asList(1, true, null));
        assertEquals("{\"a\":\"x\\\"y\\n\",\"b\":[1,true,null]}", Json.write(m));
    }

    @Test void httpApi() throws Exception {
        DealService svc = new DealService(new SampleSource(), new PriceHistory(null));
        svc.refresh("");
        WebServer web = new WebServer(svc, "", 0);
        web.start();
        try {
            HttpClient c = HttpClient.newHttpClient();
            String base = "http://127.0.0.1:" + web.port();
            HttpResponse<String> r = c.send(HttpRequest.newBuilder(URI.create(base + "/api/deals?maxPrice=40&limit=3")).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, r.statusCode());
            assertTrue(r.body().contains("\"deals\":["));
            assertEquals(400, c.send(HttpRequest.newBuilder(URI.create(base + "/api/deals?maxPrice=abc")).build(),
                    HttpResponse.BodyHandlers.ofString()).statusCode());
            assertEquals(405, c.send(HttpRequest.newBuilder(URI.create(base + "/api/refresh")).build(),
                    HttpResponse.BodyHandlers.ofString()).statusCode());
            assertEquals(200, c.send(HttpRequest.newBuilder(URI.create(base + "/api/refresh"))
                    .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString()).statusCode());
            assertTrue(c.send(HttpRequest.newBuilder(URI.create(base + "/")).build(),
                    HttpResponse.BodyHandlers.ofString()).body().contains("DealScout"));
            assertEquals(404, c.send(HttpRequest.newBuilder(URI.create(base + "/nope")).build(),
                    HttpResponse.BodyHandlers.ofString()).statusCode());
        } finally {
            web.stop();
        }
    }
}
