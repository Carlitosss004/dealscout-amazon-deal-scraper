package dev.dealscout;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

/** Thread-safe price history per ASIN, optionally persisted as an append-only TSV file. */
public final class PriceHistory {
    public record Point(Instant at, double price) {}

    private final Map<String, List<Point>> points = new HashMap<>();
    private final Path file;

    public PriceHistory(Path file) throws IOException {
        this.file = file;
        if (file != null && Files.exists(file)) {
            for (String line : Files.readAllLines(file)) {
                String[] p = line.split("\t");
                if (p.length != 3) continue; // tolerate a corrupted/truncated line
                try {
                    add(p[0], new Point(Instant.ofEpochSecond(Long.parseLong(p[1])), Double.parseDouble(p[2])));
                } catch (NumberFormatException ignored) {
                    // skip malformed row
                }
            }
        }
    }

    private void add(String asin, Point p) {
        points.computeIfAbsent(asin, k -> new ArrayList<>()).add(p);
    }

    public synchronized void record(List<Deal> deals, Instant at) throws IOException {
        StringBuilder out = new StringBuilder();
        for (Deal d : deals) {
            add(d.asin(), new Point(at, d.price()));
            out.append(d.asin()).append('\t').append(at.getEpochSecond()).append('\t').append(d.price()).append('\n');
        }
        if (file != null && out.length() > 0) {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            Files.writeString(file, out, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        }
    }

    public synchronized List<Point> of(String asin) {
        return List.copyOf(points.getOrDefault(asin, List.of()));
    }

    public synchronized OptionalDouble lowest(String asin) {
        return points.getOrDefault(asin, List.of()).stream().mapToDouble(Point::price).min();
    }
}
