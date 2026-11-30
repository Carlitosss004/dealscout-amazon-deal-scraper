package dev.dealscout;

public class ScrapeException extends Exception {
    public ScrapeException(String message) { super(message); }

    public ScrapeException(String message, Throwable cause) { super(message, cause); }
}
