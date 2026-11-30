package dev.dealscout;

import java.util.List;

/** Something that can produce a list of deals for a search query. */
public interface DealSource {
    List<Deal> fetch(String query) throws ScrapeException;

    String name();
}
