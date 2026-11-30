package dev.dealscout;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Tiny JSON API plus a single-page UI, built on the JDK's HttpServer. */
public final class WebServer {
    private final HttpServer server;
    private final DealService service;
    private final String searchTerm;

    public WebServer(DealService service, String searchTerm, int port) throws IOException {
        this.service = service;
        this.searchTerm = searchTerm;
        this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/", this::index);
        server.createContext("/api/deals", this::deals);
        server.createContext("/api/history", this::history);
        server.createContext("/api/refresh", this::refresh);
    }

    public void start() { server.start(); }

    public void stop() { server.stop(0); }

    public int port() { return server.getAddress().getPort(); }

    private void index(HttpExchange ex) throws IOException {
        if (!ex.getRequestURI().getPath().equals("/")) {
            send(ex, 404, "text/plain", "Not found");
            return;
        }
        try (InputStream in = WebServer.class.getResourceAsStream("/web/index.html")) {
            send(ex, 200, "text/html; charset=utf-8", new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private void deals(HttpExchange ex) throws IOException {
        Map<String, String> p = params(ex);
        DealQuery q;
        try {
            q = new DealQuery(p.getOrDefault("q", ""),
                    p.containsKey("maxPrice") && !p.get("maxPrice").isBlank() ? Double.parseDouble(p.get("maxPrice")) : Double.MAX_VALUE,
                    p.containsKey("minDiscount") && !p.get("minDiscount").isBlank() ? Double.parseDouble(p.get("minDiscount")) : 0,
                    p.getOrDefault("sort", "price"),
                    p.containsKey("limit") ? Integer.parseInt(p.get("limit")) : 50);
        } catch (NumberFormatException e) {
            error(ex, 400, "Invalid numeric parameter");
            return;
        }
        List<Map<String, Object>> items = new ArrayList<>();
        for (Deal d : service.query(q)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("asin", d.asin());
            m.put("title", d.title());
            m.put("price", d.price());
            m.put("listPrice", d.listPrice());
            m.put("currency", d.currency());
            m.put("discount", d.discountPercent());
            m.put("url", d.url());
            m.put("image", d.imageUrl());
            m.put("lowestSeen", service.history().lowest(d.asin()).orElse(d.price()));
            m.put("allTimeLow", service.isAllTimeLow(d));
            items.add(m);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("source", service.sourceName());
        out.put("lastRefresh", service.lastRefresh() == null ? null : service.lastRefresh().toString());
        out.put("deals", items);
        send(ex, 200, "application/json", Json.write(out));
    }

    private void history(HttpExchange ex) throws IOException {
        String asin = params(ex).getOrDefault("asin", "");
        List<Map<String, Object>> pts = new ArrayList<>();
        for (PriceHistory.Point pt : service.history().of(asin)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("at", pt.at().toString());
            m.put("price", pt.price());
            pts.add(m);
        }
        send(ex, 200, "application/json", Json.write(Map.of("asin", asin, "points", pts)));
    }

    private void refresh(HttpExchange ex) throws IOException {
        if (!ex.getRequestMethod().equals("POST")) {
            error(ex, 405, "Use POST");
            return;
        }
        try {
            int n = service.refresh(searchTerm);
            send(ex, 200, "application/json", Json.write(Map.of("fetched", n)));
        } catch (ScrapeException e) {
            error(ex, 502, e.getMessage());
        }
    }

    private static void error(HttpExchange ex, int status, String msg) throws IOException {
        send(ex, status, "application/json", Json.write(Map.of("error", msg)));
    }

    private static void send(HttpExchange ex, int status, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", type);
        ex.sendResponseHeaders(status, bytes.length);
        try (var os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    static Map<String, String> params(HttpExchange ex) {
        Map<String, String> out = new HashMap<>();
        String raw = ex.getRequestURI().getRawQuery();
        if (raw == null) return out;
        for (String pair : raw.split("&")) {
            int i = pair.indexOf('=');
            String k = URLDecoder.decode(i < 0 ? pair : pair.substring(0, i), StandardCharsets.UTF_8);
            String v = i < 0 ? "" : URLDecoder.decode(pair.substring(i + 1), StandardCharsets.UTF_8);
            out.put(k, v);
        }
        return out;
    }
}
