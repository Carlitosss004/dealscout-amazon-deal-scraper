package dev.dealscout;

import java.util.Optional;

/** Parses localized price strings such as "$1,299.99", "1.299,99 €" or "EUR 12,50". */
public final class PriceParser {
    private PriceParser() {}

    public static Optional<Double> parse(String raw) {
        if (raw == null) return Optional.empty();
        StringBuilder sb = new StringBuilder();
        for (char c : raw.toCharArray()) {
            if (Character.isDigit(c) || c == '.' || c == ',') sb.append(c);
        }
        String s = sb.toString();
        while (s.startsWith(".") || s.startsWith(",")) s = s.substring(1);
        while (s.endsWith(".") || s.endsWith(",")) s = s.substring(0, s.length() - 1);
        if (s.isEmpty() || s.chars().noneMatch(Character::isDigit)) return Optional.empty();

        int lastDot = s.lastIndexOf('.'), lastComma = s.lastIndexOf(',');
        int sep = Math.max(lastDot, lastComma);
        String normalized;
        if (sep < 0) {
            normalized = s;
        } else {
            int decimals = s.length() - sep - 1;
            boolean otherSeparatorPresent = lastDot >= 0 && lastComma >= 0;
            boolean isDecimal = decimals >= 1 && decimals <= 2 || (otherSeparatorPresent && decimals != 3);
            if (isDecimal) {
                normalized = s.substring(0, sep).replaceAll("[.,]", "") + "." + s.substring(sep + 1);
            } else {
                normalized = s.replaceAll("[.,]", "");
            }
        }
        try {
            return Optional.of(Double.parseDouble(normalized));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    public static String currencyOf(String raw) {
        if (raw == null) return "USD";
        if (raw.contains("€") || raw.contains("EUR")) return "EUR";
        if (raw.contains("£") || raw.contains("GBP")) return "GBP";
        return "USD";
    }
}
