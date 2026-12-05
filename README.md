# Kata 3 — USGS seism catcher

Java client that consumes the **USGS Earthquake** web service with `java.net.http.HttpClient`, deserializes the GeoJSON
response with **Gson**, classifies and summarises the events, and writes the result as a **UTF-8 JSON file** with Gson.

> Kata 3 · Ingeniería de Software 2 · EII ULPGC — *Consumo de un servicio web y serialización JSON*

**Video (≤ 7 min):** _TODO: add link_

---

## Repetition 2 — configurable feed

Same service, same query → transformation → JSON flow as repetition 1. **Variation:** the USGS summary feed is no longer
hardcoded to `all_day`. `Main` chooses a magnitude level (`Magnitude`) and a time window (`Period`), and `USGSSource`
builds the feed URL from them. Both are enums, so an invalid feed can't be requested.

## Goal

- Make a `GET` request with `HttpClient`, controlling method, timeout, status code and body reading.
- Distinguish **deserialization** of the response (external DTOs) from **serialization** of our own result.
- Keep HTTP communication, data transformation and result writing in separate components.
- Report HTTP errors, connection/timeout failures and invalid JSON responses differently.

## Requirements

| Tool | Version |
|---|---|
| JDK | 21 |
| Maven | 3.9+ |
| Gson | 2.15.0 |
| JUnit Jupiter (tests only) | 5.11.3 |

No API key or credentials are needed: the USGS feeds are public.

## Build and run

```powershell
mvn compile
```

```powershell
mvn -q compile exec:java "-Dexec.mainClass=reivajh06.kata3.Main"
```

The result is written to a new file `temp/<uuid>.json` per run (`FileSeismWriter.writeIn("temp")`; the folder is created
if missing and is git-ignored). Use `FileSeismWriter.to("temp/results.json")` instead for a fixed name.

Run the tests:

```powershell
mvn test
```

## Service consumed

| | |
|---|---|
| Base URL | `https://earthquake.usgs.gov/` (default in `USGSSource`, overridable with `USGSSource.create(basePath, ...)`) |
| Endpoint | `GET earthquakes/feed/v1.0/summary/{magnitude}_{period}.geojson` |
| Content | Seismic events of the chosen rolling window and minimum magnitude (default `all_day`) |
| Format | GeoJSON `FeatureCollection`, refreshed by USGS every few minutes |
| Docs | <https://earthquake.usgs.gov/earthquakes/feed/v1.0/geojson.php> |

### Feed selection (repetition 2)

`USGSSource.create(Magnitude, Period)` requests `{magnitude}_{period}.geojson`. Default: `ALL` + `DAY` → `all_day.geojson`.

| `Magnitude` | URL part | | `Period` | URL part |
|---|---|---|---|---|
| `ALL` | `all` | | `HOUR` | `hour` |
| `M1_0` | `1.0` | | `DAY` | `day` |
| `M2_5` | `2.5` | | `WEEK` | `week` |
| `M4_5` | `4.5` | | `MONTH` | `month` |

USGS also publishes `significant_*` feeds. They are left out on purpose: "significant" is chosen by USGS's significance
score (`sig`), not by a magnitude threshold, so it doesn't belong in an enum that means "minimum magnitude".

Example: `USGSSource.create(Magnitude.M2_5, Period.WEEK)` → `earthquakes/feed/v1.0/summary/2.5_week.geojson`.

### Contract: fields consumed

Only these fields are modelled in the input schemas (`schemas/SeismSchema`, `PropertiesSchema`, `GeometrySchema`); everything else is ignored by Gson.

| JSON path | Type | Notes |
|---|---|---|
| `features[].id` | string | event identifier |
| `features[].properties.mag` | number \| null | **can be null** → event is skipped |
| `features[].properties.place` | string \| null | free text, e.g. `"5 km S of Guánica, Puerto Rico"` |
| `features[].properties.time` / `updated` | number | epoch milliseconds (UTC) |
| `features[].properties.type` | string | `earthquake`, `quarry blast`, … (unknown values → `OTHER`) |
| `features[].properties.title` | string | |
| `features[].geometry.coordinates` | `[lon, lat, depthKm]` | **longitude first** (GeoJSON order) |

### Example input (one feature)

```json
{
  "type": "Feature",
  "id": "us1",
  "properties": {
    "mag": 4.3,
    "place": "18 km SSW of Yonakuni, Japan",
    "time": 1795601925642,
    "updated": 1795602794040,
    "type": "earthquake",
    "title": "M 4.3 - 18 km SSW of Yonakuni, Japan"
  },
  "geometry": { "type": "Point", "coordinates": [122.9622, 24.3005, 46.912] }
}
```

The full fixture used by the tests (5 events, including a non-ASCII place, a quarry blast and an event with `mag: null`)
is [`src/test/resources/usgs/sample.geojson`](src/test/resources/usgs/sample.geojson).

### Example output

Generated from that fixture ([`expected-analysis.json`](src/test/resources/usgs/expected-analysis.json), plus the
`generatedAt` timestamp):

```json
{
  "generatedAt": "2026-11-25T13:01:19.367950300Z",
  "total": 5,
  "skipped": 1,
  "byClass": { "MICRO": 2, "MINOR": 1, "LIGHT": 1 },
  "byType": { "EARTHQUAKE": 3, "QUARRY_BLAST": 1 },
  "strongest": {
    "id": "us1",
    "magnitude": 4.3,
    "type": "EARTHQUAKE",
    "seismicClass": "LIGHT",
    "place": {
      "description": "18 km SSW of Yonakuni, Japan",
      "coordinate": { "latitude": 24.3005, "longitude": 122.9622, "depth": 46.912 }
    },
    "time": "2026-11-25T10:18:45.642Z",
    "updated": "2026-11-25T10:33:14.040Z"
  }
}
```

How the output is derived:

- `total` = events received, `skipped` = events without a usable `mag`, `place`, `time`, `updated`, `type`, `title` or coordinates.
- `byClass` = count per USGS magnitude class; `byType` = count per event type. Only classes/types present are listed.
- `strongest` = event with the highest magnitude (`null` if no event is usable).

### Magnitude classes

Based on the USGS chart [*Earthquake and energy comparisons (updated 2025)*](https://www.usgs.gov/media/images/earthquake-and-energy-comparisons-updated-2025).
A value equal to a lower bound belongs to the higher class (6.0 → `STRONG`).

| Class | Magnitude |
|---|---|
| `MICRO` | < 3.0 *(own name: USGS does not name this band)* |
| `MINOR` | 3.0 – < 4.0 |
| `LIGHT` | 4.0 – < 5.0 |
| `MODERATE` | 5.0 – < 6.0 |
| `STRONG` | 6.0 – < 7.0 |
| `MAJOR` | 7.0 – < 8.0 |
| `GREAT` | ≥ 8.0 |

## Structure

```
src/main/java/reivajh06/kata3/
├── Main.java               wiring: source (feed choice) → provider → analyzer → writer
├── sources/
│   ├── SeismSource         interface: List<SeismSchema> requestSeisms()
│   ├── USGSSource          HttpClient, timeout, status check, Gson → schemas; builds the feed URL
│   ├── Magnitude           feed magnitude level (ALL, M1_0, M2_5, M4_5)
│   └── Period              feed time window (HOUR, DAY, WEEK, MONTH)
├── schemas/                SeismSchema, PropertiesSchema, GeometrySchema (input) · AnalysisSchema (output)
├── SeismParser             validates a schema and maps it to a domain Seism (skips unusable events, logs why)
├── SeismsProvider          source + parser → ProviderResult
├── ProviderResult          record: valid seisms + number of skipped events, returned together
├── SeismsAnalyzer          pure transformation: ProviderResult → AnalysisSchema
├── domain/model/           Seism, Place, Coordinate, SeismicClass, SeismicRange, SeismicType, SeismBuilder
├── writers/
│   ├── SeismWriter         interface
│   └── FileSeismWriter     Gson → UTF-8 file
├── JsonHandler             Gson configuration (Instant as ISO-8601 string)
└── exceptions/             SeismSourceException, SeismSourceConnectionException, SeismSourceInterruptedException
```

Separation of responsibilities:

| Responsibility | Where | Knows about HTTP? | Knows about files? |
|---|---|---|---|
| Communication | `USGSSource` | yes | no |
| Deserialization + validation | `USGSSource` (JSON → schema), `SeismParser` (schema → `Seism`) | no | no |
| Transformation | `SeismsAnalyzer` | no | no |
| Writing | `FileSeismWriter` | no | yes |

## Error handling

| Situation | Reported as |
|---|---|
| Status outside 200–299 | `SeismSourceException`: *"Server responded with &lt;code&gt; code …"* (checked **before** parsing) |
| Connection refused / request timeout | `SeismSourceConnectionException` |
| Body is not valid JSON, or has no `features` array | `SeismSourceException`: *"Obtained invalid response …"* |
| Request interrupted | `SeismSourceInterruptedException` |
| Single event with missing/invalid fields (e.g. `mag: null`) | Not an error: the event is skipped, a warning is logged and it counts in `skipped` |

## Verification

All checks are automated (`mvn test`, 44 tests). HTTP tests start a local JDK `HttpServer` on `127.0.0.1` with a random
port, so every response is controlled and no internet connection is needed.

| Test | What it verifies |
|---|---|
| `KnownResponseEndToEndTest` | **Known input → expected output**: serves `sample.geojson`, runs the full flow and compares the written file with `expected-analysis.json` (ignoring `generatedAt`) |
| `USGSSourceTest` | valid response, HTTP 500, `200` with a plain-text body, malformed JSON, JSON without `features`, timeout, refused connection, **requested feed path per `Magnitude`/`Period` and the `all_day` default** |
| `SeismParserTest` | schema → `Seism` mapping, `[lon, lat, depth]` order, timestamps, non-ASCII places, skipping null `mag`/`place` |
| `SeismsAnalyzerTest` | counts, total, strongest event; empty input |
| `SeismicClassTest` | class boundaries (−0.4, 2.99, 3.0, 4.95, 8.0, …) |
| `SeismicTypeTest` | USGS type names → enum, unknown → `OTHER` |
| `FileSeismWriterTest` | UTF-8 output, missing folders created, ISO timestamps, previous content overwritten, `writeIn` creates one `.json` file |

### Repeating the checks manually

Compare a known response with the expected result:

1. Serve the fixture locally, e.g. from `src/test/resources/usgs`, with any static server, at the path
   `earthquakes/feed/v1.0/summary/all_day.geojson`.
2. Point the client at it: `USGSSource.create("http://localhost:<port>")` in `Main`, and write with `FileSeismWriter.to("temp/results.json")` so the output has a known name.
3. Run the client and compare `temp/results.json` with `expected-analysis.json` (all fields except `generatedAt`).

Reproduce the error cases:

- **HTTP error (404):** `USGSSource.create("https://earthquake.usgs.gov/doesnotexist/")`.
- **Connection failure:** `USGSSource.create("http://localhost:1")`.
- **Timeout:** `USGSSource.create().setRequestTimeout(Duration.ofMillis(1))`.
- **Invalid response:** serve any non-JSON file from a local server.

## Repetitions

The kata was repeated keeping the same service and the same query → transformation → JSON flow. Each repetition is
marked with a git tag.

| Repetition | Tag | Variation |
|---|---|---|
| 1 | [`v1.0.0`](../../tree/v1.0.0) | First version: `all_day` feed, counts per class and type, strongest event |
| 2 | [`v2.0.0`](../../tree/v2.0.0) | Configurable feed: `Magnitude` × `Period` enums select `{magnitude}_{period}.geojson` (was fixed to `all_day`). Provider returns seisms and skipped count together (`ProviderResult`). |
| 3 | `v3.0.0` | _TODO_ |

Check out a repetition:

```powershell
git checkout v1.0.0
```

The `master` branch contains the final evaluable version.
