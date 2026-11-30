# DealScout

An Amazon deal scraper that finds the **cheapest items** for a search and shows them in a local web UI. It parses Amazon search-result pages (sorted by lowest price), tracks price history for every ASIN and flags offers that hit their all-time low.

It's interesting because the scraping logic is fully testable offline: the default `sample` source generates Amazon-style HTML (with noise such as banner slots and out-of-stock cards) and runs it through the *same* parser used for live pages. No API keys or accounts are needed.

## Features
- Robust HTML parsing (Jsoup) and a locale-aware price parser (`$1,299.99`, `1.299,99 €`, `EUR 12,50`)
- Live source with retries, backoff and captcha detection
- Price history persisted to a TSV file, "all-time low" badge
- Web UI: filter by title, max price, min discount; sort by price, discount % or savings; re-scrape button
- JSON API: `GET /api/deals`, `GET /api/history?asin=`, `POST /api/refresh`
- Only dependency besides tests: Jsoup (HTTP server is the JDK's built-in one)

## Requirements
Java 21+ and Maven.

## Run
```bash
mvn package
java -jar target/dealscout.jar serve --port 8080                       # offline sample data
java -jar target/dealscout.jar serve --source live --query "usb c cable" --interval 30
java -jar target/dealscout.jar list --limit 5                          # terminal output
```
Options: `--source sample|live`, `--query TEXT`, `--port N`, `--interval MINUTES` (auto re-scrape), `--limit N`, `--history FILE` (default `data/history.tsv`).

Real output of `list --limit 5` (sample source):
```
ASIN              PRICE       LIST       OFF  TITLE
B011241199        13.40      21.95     39.0%  Stainless Steel Water Bottle 1L
B012206576        14.71      15.99      8.0%  HDMI Cable 4K 2m 3-Pack
B012344487        16.59      17.49      5.1%  Memory Card 128GB microSD
B010689555        16.70      24.99     33.2%  Smart LED Light Bulbs 4-Pack
B012758220        20.23      27.99     27.7%  Power Bank 20000mAh
```
API example: `curl "localhost:8080/api/deals?limit=2&sort=discount"` returns
`{"source":"sample","deals":[{"asin":"B010551644","title":"Portable SSD 1TB USB 3.2","price":54.25,"listPrice":94.5,"discount":42.6,"allTimeLow":true,...}]}`.

## Tests
```bash
mvn test
```
Covers price parsing, HTML extraction, filtering/sorting, history persistence and corruption tolerance, failure handling, and the HTTP API.

## Design
- `DealSource` abstracts where deals come from (`AmazonHttpSource`, `SampleSource`); both end in `AmazonParser`.
- `DealService` owns the current catalog, records every scrape in `PriceHistory`, and answers `DealQuery`s. A failed refresh keeps the previous catalog.
- `WebServer` exposes the API and one static HTML page; `Json` is a small writer so no JSON library is needed.

**Note:** Amazon's markup changes and automated access may violate its terms of service; the live source is for personal/educational use, and may be blocked by a captcha.

## License
MIT


---
<sub>Part of my daily project series, built autonomously with Ponos and Claude Code.</sub>
