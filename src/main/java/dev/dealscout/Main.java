package dev.dealscout;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** CLI entry point: {@code serve} starts the web UI, {@code list} prints the cheapest deals to the terminal. */
public final class Main {
    public static void main(String[] args) throws Exception {
        if (args.length == 0 || args[0].equals("--help")) {
            usage();
            return;
        }
        String command = args[0];
        Map<String, String> opt = parseOptions(args);
        String query = opt.getOrDefault("query", "");
        DealSource source = switch (opt.getOrDefault("source", "sample")) {
            case "live" -> new AmazonHttpSource();
            case "sample" -> new SampleSource();
            default -> throw new IllegalArgumentException("--source must be 'sample' or 'live'");
        };
        Path historyFile = opt.containsKey("history") ? Path.of(opt.get("history")) : Path.of("data", "history.tsv");
        DealService service = new DealService(source, new PriceHistory(historyFile));

        try {
            service.refresh(query);
        } catch (ScrapeException e) {
            System.err.println("Initial scrape failed: " + e.getMessage());
            if (!command.equals("serve")) System.exit(1);
        }

        switch (command) {
            case "list" -> {
                int limit = Integer.parseInt(opt.getOrDefault("limit", "10"));
                System.out.printf("%-12s %10s %10s %9s  %s%n", "ASIN", "PRICE", "LIST", "OFF", "TITLE");
                for (Deal d : service.query(new DealQuery("", Double.MAX_VALUE, 0, "price", limit))) {
                    System.out.printf(Locale.US, "%-12s %10.2f %10.2f %8.1f%%  %s%n",
                            d.asin(), d.price(), d.listPrice(), d.discountPercent(), d.title());
                }
            }
            case "serve" -> {
                int port = Integer.parseInt(opt.getOrDefault("port", "8080"));
                WebServer web = new WebServer(service, query, port);
                web.start();
                long minutes = Long.parseLong(opt.getOrDefault("interval", "0"));
                if (minutes > 0) {
                    ScheduledExecutorService ses = Executors.newSingleThreadScheduledExecutor(r -> {
                        Thread t = new Thread(r, "refresher");
                        t.setDaemon(true);
                        return t;
                    });
                    ses.scheduleWithFixedDelay(() -> {
                        try {
                            service.refresh(query);
                        } catch (ScrapeException e) {
                            System.err.println("Refresh failed: " + e.getMessage());
                        }
                    }, minutes, minutes, TimeUnit.MINUTES);
                }
                System.out.println("DealScout running on http://127.0.0.1:" + web.port() + " (source: " + source.name() + ")");
            }
            default -> usage();
        }
    }

    static Map<String, String> parseOptions(String[] args) {
        Map<String, String> m = new HashMap<>();
        for (int i = 1; i < args.length; i++) {
            if (args[i].startsWith("--") && i + 1 < args.length) m.put(args[i].substring(2), args[++i]);
            else throw new IllegalArgumentException("Bad argument: " + args[i]);
        }
        return m;
    }

    private static void usage() {
        System.out.println("""
                Usage: dealscout <serve|list> [--source sample|live] [--query TEXT] [--port N]
                                 [--interval MINUTES] [--limit N] [--history FILE]""");
    }
}
