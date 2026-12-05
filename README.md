# Kata 3 — USGS seism catcher

Java client that consumes the **USGS Earthquake** web service with `java.net.http.HttpClient`, deserializes the GeoJSON
response with **Gson**, validates and classifies the events, and writes the result as a **UTF-8 JSON file** with Gson.

> Kata 3 · Ingeniería de Software 2 · EII ULPGC — *Consumo de un servicio web y serialización JSON*

**Video (≤ 7 min):** _TODO: add link_

**Final version:** repetition 3 (`master`, tag `v3.0.0`). How each repetition was done is described in
[Repetitions](#repetitions).

---

## Goal

Practise consuming a web service with Java's `HttpClient` and turning its JSON into our own JSON with Gson, repeating the
same exercise several times to gain fluency:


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

No API key or credentials are needed: the USGS services are public.

## Build and run

```powershell
mvn compile
```

```powershell
mvn -q compile exec:java "-Dexec.mainClass=reivajh06.kata3.Main"
```

`Main` asks for the seisms between M4.5 and M6.0 of the last 7 days and writes them to `temp/query-results.json` (the
folder is created if missing and is git-ignored). `FileSeismWriter.writeIn("temp")` writes to a new `temp/<uuid>.json`
per run instead.

Run the tests (see [Verification](#verification)):

```powershell
mvn test
```

## Structure

```
src/main/java/reivajh06/kata3/
├── Main.java               wiring: query configuration → source → provider → writer
├── sources/
│   ├── SeismSource         interface: requestSeisms() (feed) · requestSeisms(RequestConfiguration) (query)
│   ├── USGSSource          HttpClient, timeout, status check, Gson → schemas; builds feed and query URLs
│   ├── RequestConfiguration query filters (start time, min/max magnitude) → query string
│   ├── Magnitude           feed magnitude level (ALL, M1_0, M2_5, M4_5)
│   └── Period              feed time window (HOUR, DAY, WEEK, MONTH)
├── schemas/                SeismSchema, PropertiesSchema, GeometrySchema (input) · AnalysisSchema (output)
├── SeismParser             validates a schema and maps it to a domain Seism (skips unusable events, logs why)
├── SeismsProvider          source + parser → ProviderResult (feed or query)
├── ProviderResult          record: valid seisms + number of skipped events, returned together
├── SeismsAnalyzer          pure summary: ProviderResult → AnalysisSchema (not used by Main in rep. 3)
├── domain/model/           Seism, Place, Coordinate, SeismicClass, SeismicRange, SeismicType, SeismBuilder
├── writers/
│   ├── SeismWriter         interface: write(Seism) · write(Collection<Seism>)
│   └── FileSeismWriter     Gson → UTF-8 file
├── JsonHandler             Gson configuration (Instant as ISO-8601 string)
└── exceptions/             SeismSourceException, SeismSourceConnectionException, SeismSourceInterruptedException, WriterException
```

Separation of responsibilities:

| Responsibility | Where | Knows about HTTP? | Knows about files? |
|---|---|---|---|
| Communication | `USGSSource` | yes | no |
| Deserialization + validation | `USGSSource` (JSON → schema), `SeismParser` (schema → `Seism`) | no | no |
| Transformation | `SeismParser` (validate, select fields, classify), `SeismsAnalyzer` (summary) | no | no |
| Query filters | `RequestConfiguration` (built in `Main`) | no | no |
| Writing | `FileSeismWriter` | no | yes |

## Service consumed

| | |
|---|---|
| Base URL | `https://earthquake.usgs.gov/` (default in `USGSSource`, overridable with `USGSSource.create(basePath, ...)`) |
| Query endpoint (rep. 3) | `GET fdsnws/event/1/query?format=geojson&…` — `USGSSource.requestSeisms(RequestConfiguration)` |
| Feed endpoint (rep. 2) | `GET earthquakes/feed/v1.0/summary/{magnitude}_{period}.geojson` — `USGSSource.requestSeisms()` |
| Format | GeoJSON `FeatureCollection` (same shape for both endpoints) |
| Docs | <https://earthquake.usgs.gov/fdsnws/event/1/> · <https://earthquake.usgs.gov/earthquakes/feed/v1.0/geojson.php> |

### Query parameters (repetition 3)

| `RequestConfiguration` | Parameter sent | Notes |
|---|---|---|
| *(always)* | `format=geojson` | without it USGS answers QuakeML (XML) |
| `atStartTime(LocalDateTime)` | `starttime` | ISO-8601; USGS reads a time without zone as **UTC**. Unset → USGS default (now − 30 days) |
| `ofMinMagnitude(Double)` | `minmagnitude` | unset → no lower bound |
| `ofMaxMagnitude(Double)` | `maxmagnitude` | unset → no upper bound |

- Parameters that are not set are **left out** of the URL, so USGS applies its own defaults.
- `min > max` is rejected with `IllegalArgumentException` while building the configuration, so an invalid query is never sent.
- No matching events → USGS answers `200` with an empty `features` array → empty result, not an error.
- USGS answers `400` with a plain-text reason for invalid parameters, and when more than 20 000 events match.

Example: `starttime=2026-11-28T10:00&minmagnitude=4.5&maxmagnitude=6.0`
→ `fdsnws/event/1/query?format=geojson&starttime=2026-11-28T10:00&minmagnitude=4.5&maxmagnitude=6.0`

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
The feeds are still available; the query endpoint is used when the filters above are needed.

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

Generated from that fixture by the query flow of `Main`
([`expected-query-seisms.json`](src/test/resources/usgs/expected-query-seisms.json)). The event with `mag: null` is
skipped; the other four are written in the order received (first one shown):

```json
[
  {
    "id": "ci1",
    "magnitude": 1.03,
    "type": "EARTHQUAKE",
    "seismicClass": "MICRO",
    "place": {
      "description": "2 km N of Silver Lake, CA",
      "coordinate": { "latitude": 34.11117, "longitude": -118.26617, "depth": 11.33 }
    },
    "time": "2026-11-25T10:40:00.250Z",
    "updated": "2026-11-25T10:43:27.775Z"
  },
  ...
]
```

How the output is derived:

- one object per valid event; events without a usable `id`, `mag`, `place`, `time`, `updated`, `type`, `title` or
  coordinates are skipped (and counted in `ProviderResult.skipped()`).
- `coordinates` `[lon, lat, depth]` become `coordinate.latitude/longitude/depth`; epoch milliseconds become ISO-8601 UTC.
- `type` is mapped to `SeismicType` (unknown → `OTHER`), and `seismicClass` is derived from the magnitude (table below).

`SeismsAnalyzer` (counts per class and type, strongest event — the output of repetitions 1 and 2) is still part of the
code and unit-tested, but `Main` writes the filtered seisms.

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

## Error handling

| Situation | Reported as |
|---|---|
| Status outside 200–299 | `SeismSourceException`: *"Server responded with &lt;code&gt; code …"* with the response body, e.g. USGS's reason for a `400` (checked **before** parsing) |
| Query with `min > max` magnitude | `IllegalArgumentException` while building `RequestConfiguration` (nothing is sent) |
| Connection refused / request timeout | `SeismSourceConnectionException` |
| Body is not valid JSON, or has no `features` array | `SeismSourceException`: *"Obtained invalid response …"* |
| Request interrupted | `SeismSourceInterruptedException` |
| Single event with missing/invalid fields (e.g. `mag: null`) | Not an error: the event is skipped, a warning is logged and it counts in `skipped` |
| Writing the output fails | `WriterException` |

Every message names the URL that was actually requested (feed or query).

## Verification

All checks are automated (`mvn test`, 63 tests). HTTP tests start a local JDK `HttpServer` on `127.0.0.1` with a random
port, so every response is controlled and no internet connection is needed.

| Test | What it verifies |
|---|---|
| `KnownResponseEndToEndTest` | **Known input → expected output**: serves `sample.geojson` at the query endpoint, runs `Main`'s flow (query → provider → writer) and compares the written file with `expected-query-seisms.json` |
| `USGSSourceQueryTest` | **repetition 3**: parameters sent to `fdsnws/event/1/query`, `format=geojson` always, unset parameters left out, `min > max` rejected (both orders), `min == max` accepted, same schemas as the feeds, empty result, `400` reported with USGS's reason, error messages name the query URL |
| `USGSSourceTest` | valid response, HTTP 500, `200` with a plain-text body, malformed JSON, JSON without `features` (all as `SeismSourceException`), timeout, refused connection, requested feed path per `Magnitude`/`Period` and the `all_day` default |
| `SeismsProviderTest` | valid seisms kept in order, skipped ones counted, count reset per call, query configuration passed to the source |
| `SeismParserTest` | schema → `Seism` mapping, `[lon, lat, depth]` order, timestamps, non-ASCII places, skipping null `mag`/`place`/`id` |
| `SeismsAnalyzerTest` | counts, total, strongest event; empty input |
| `SeismicClassTest` | class boundaries (−0.4, 2.99, 3.0, 4.95, 8.0, …) |
| `SeismicTypeTest` | USGS type names → enum, unknown → `OTHER` |
| `FileSeismWriterTest` | one seism → object, collection → array in order, empty collection → `[]`, UTF-8, missing folders created, previous content overwritten, `writeIn` creates one `.json` file, I/O failure → `WriterException` |

Latest run (`mvn test`, JDK 21):

```
Tests run: 63, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

A run of `Main` against the real service (2026-12-05) wrote 126 seisms between M4.5 and M6.0 from the previous 7 days,
with 0 skipped.

## Repeating the checks

Compare a known response with the expected result:

1. Serve `src/test/resources/usgs/sample.geojson` locally with any static server, at the path `fdsnws/event/1/query`.
2. Point the client at it: `USGSSource.create("http://localhost:<port>")` in `Main`.
3. Run the client and compare `temp/query-results.json` with `expected-query-seisms.json`.

Reproduce the error cases:

- **HTTP error (404):** `USGSSource.create("https://earthquake.usgs.gov/doesnotexist/")`.
- **Connection failure:** `USGSSource.create("http://localhost:1")`.
- **Timeout:** `USGSSource.create().setRequestTimeout(Duration.ofMillis(1))`.
- **Invalid response:** serve any non-JSON file from a local server.
- **Bad query (400):** `minmagnitude=abc` against the real endpoint returns USGS's plain-text reason; the exception message includes it.

## Repetitions

The kata was done three times, keeping the same service (USGS Earthquake), the same flow
(query → transformation → JSON written with Gson) and an equivalent scope. **Each repetition was rebuilt from scratch**,
on its own branch started from the initial commit (`First commit`), and not by editing the previous version. Its commits
show the client being built up again step by step (model → schemas → source → parser → writer → provider → analyzer →
tests). When a repetition was finished it was merged into `master` and tagged.

### Repetition 1 — fixed feed ([`v1.0.0`](../../tree/v1.0.0))

First version. `USGSSource` requests the fixed `all_day.geojson` summary feed. The response is deserialized into DTOs,
validated and mapped to domain `Seism`s, and `SeismAnalyzer` writes a summary: total, skipped, counts per magnitude
class and per type, and the strongest event.

### Repetition 2 — configurable feed ([`v2.0.0`](../../tree/v2.0.0))

Rebuilt on branch `v2`. **Variation (filter):** the feed is no longer fixed. `Main` chooses a magnitude level
(`Magnitude`: `ALL`, `M1_0`, `M2_5`, `M4_5`) and a time window (`Period`: `HOUR`, `DAY`, `WEEK`, `MONTH`), and
`USGSSource` builds `{magnitude}_{period}.geojson` from them. Using enums means an invalid feed can't be requested.

Design changes compared with repetition 1:
- `SeismsProvider` returns the valid seisms and the skipped count together in one `ProviderResult` record. Before, two
  calls had to be made in the right order.
- Input classes renamed from DTOs to schemas (`schemas/`), and the domain model moved to `domain/model/`.

### Repetition 3 — query endpoint ([`v3.0.0`](../../tree/v3.0.0), final)

Rebuilt on branch `v3`. **Variation (filter):** besides the feeds, `USGSSource` can call the USGS **FDSN query
endpoint** and filter on the server with a start time and a magnitude range, set through `RequestConfiguration`. Only the
parameters that are set are sent, and `min > max` is rejected before anything is sent. The response has the same
GeoJSON shape as the feeds, so the input schemas, the parser and the provider are reused unchanged.

Design changes compared with repetition 2:
- `SeismWriter` is typed: `write(Seism)` and `write(Collection<Seism>)` instead of `write(Object)`.
- HTTP error messages include the response body (USGS explains a `400` there) and name the URL that was actually requested.
- `Main` writes the filtered seisms. The transformation is the validation, field selection and classification done by
  `SeismParser`. `SeismsAnalyzer` (the summary written by repetitions 1 and 2) is still part of the code and tested.

### Tags

Check out a repetition:

```powershell
git checkout v1.0.0
```

| Repetition | Tag | Variation |
|---|---|---|
| 1 | [`v1.0.0`](../../tree/v1.0.0) | First version: `all_day` feed, counts per class and type, strongest event |
| 2 | [`v2.0.0`](../../tree/v2.0.0) | Configurable feed: `Magnitude` × `Period` enums select `{magnitude}_{period}.geojson` (was fixed to `all_day`). Provider returns seisms and skipped count together (`ProviderResult`). |
| 3 | [`v3.0.0`](../../tree/v3.0.0) | Query endpoint: `RequestConfiguration` (start time, min/max magnitude) filters on the server via `fdsnws/event/1/query`; unset parameters are left out and `min > max` is rejected. `Main` writes the filtered seisms. |

Each tag builds on its own and passes its own test suite (`mvn test`): `v1.0.0` 38 tests, `v2.0.0` 44 tests,
`v3.0.0` 63 tests.

The `master` branch contains the final evaluable version.
