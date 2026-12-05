# Kata 3 · USGS seism catcher

![Java](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-3.9+-C71A36?style=for-the-badge&logo=apachemaven&logoColor=white)
![Gson](https://img.shields.io/badge/Gson-2.15-4285F4?style=for-the-badge&logo=google&logoColor=white)
![JUnit](https://img.shields.io/badge/JUnit-5.11-25A162?style=for-the-badge&logo=junit5&logoColor=white)
![Tests](https://img.shields.io/badge/tests-63_passing-brightgreen?style=for-the-badge)

A small Java application, built with **`java.net.http.HttpClient`** and **Gson**, that consumes the **USGS Earthquake** web service. It deserializes the GeoJSON response, validates and classifies the events, and writes the result as a **UTF-8 JSON file**.

```mermaid
flowchart LR
    USGS[("USGS Earthquake API<br/>GeoJSON")] -->|HTTP GET| Source[USGSSource]
    Source -->|SeismSchema list| Parser[SeismParser]
    Parser -->|Seism list + skipped| Provider[SeismsProvider]
    Provider -->|ProviderResult| Main
    Main --> Writer[FileSeismWriter]
    Writer --> File[("temp/query-results.json")]
```

## Goal

Practise **consuming a web service and turning its JSON into our own JSON**, with a clean separation between:

- **communication** (the HTTP request and its status),
- **deserialization and transformation** (external schemas → domain seisms),
- **writing** (domain seisms → JSON file).

The exercise covers making a `GET` request while controlling timeout, status code and body, telling deserialization of the response apart from serialization of our own result, and reporting HTTP errors, connection failures and invalid responses differently.

## Requirements

| Tool | Version |
|---|---|
| JDK | 21 or newer |
| Maven | 3.9+ |

Dependencies (declared in `pom.xml`):

| Dependency | Version | Use |
|---|---|---|
| `com.google.code.gson:gson` | 2.15.0 | JSON deserialization and serialization |
| `org.junit.jupiter:junit-jupiter` | 5.11.3 | Unit tests |

No API key or credentials are needed: the USGS services are public.

## Technologies used

| Technology | Where | Why |
|---|---|---|
| **Java 21** | whole project | records for the domain and schemas, enums, `Optional`, streams |
| **`java.net.http.HttpClient`** | `USGSSource` | standard-library HTTP client: request timeout, status code and body without extra dependencies |
| **Gson** | `USGSSource`, `JsonHandler`, `FileSeismWriter` | deserializes the GeoJSON into schemas and serializes the domain to JSON; a custom adapter writes `Instant` as ISO-8601 |
| **`java.time`** | parser, `RequestConfiguration` | epoch milliseconds → `Instant`, `LocalDateTime` for the query start time |
| **`java.nio.file`** | `FileSeismWriter` | UTF-8 writing, creates missing folders |
| **`java.util.logging`** | `SeismParser` | logs why an event is skipped |
| **JUnit 5** | `src/test` | unit and end-to-end tests, parameterized boundary checks |
| **`com.sun.net.httpserver.HttpServer`** | tests | local fake USGS server on `127.0.0.1`, so tests need no internet |
| **Maven** | `pom.xml` | build, dependencies and test runs |
| **USGS Earthquake API** | external | public GeoJSON feeds and FDSN query endpoint |

## Build and run

```bash
mvn compile
mvn exec:java -Dexec.mainClass=reivajh06.kata3.Main
```

The Exec plugin is not declared in `pom.xml`; Maven resolves it from the `exec` prefix on first use.

Tests:

```bash
mvn test
```

## The domain: seisms

```java
record Seism(String id, double magnitude, SeismicType type, SeismicClass seismicClass,
             Place place, Instant time, Instant updated)
record Place(String description, Coordinate coordinate)
record Coordinate(double latitude, double longitude, double depth)
```

```mermaid
classDiagram
    class Seism {
        <<record>>
        String id
        double magnitude
        Instant time
        Instant updated
    }
    class Place {
        <<record>>
        String description
    }
    class Coordinate {
        <<record>>
        double latitude
        double longitude
        double depth
    }
    class SeismicType {
        <<enum>>
        EARTHQUAKE
        QUARRY_BLAST
        ...
        OTHER
    }
    class SeismicClass {
        <<enum>>
        MICRO
        MINOR
        ...
        GREAT
    }
    Seism --> Place
    Place --> Coordinate
    Seism --> SeismicType
    Seism --> SeismicClass
```

- `SeismicType` maps USGS type names (`earthquake`, `quarry blast`, …); unknown values become `OTHER`.
- `SeismicClass` is derived from the magnitude (table below).
- The domain imports nothing from HTTP, Gson or file handling.

### Magnitude classes

Based on the USGS chart [*Earthquake and energy comparisons (updated 2025)*](https://www.usgs.gov/media/images/earthquake-and-energy-comparisons-updated-2025). A value equal to a lower bound belongs to the higher class (6.0 → `STRONG`).

| Class | Magnitude |
|---|---|
| `MICRO` | < 3.0 *(own name: USGS does not name this band)* |
| `MINOR` | 3.0 – < 4.0 |
| `LIGHT` | 4.0 – < 5.0 |
| `MODERATE` | 5.0 – < 6.0 |
| `STRONG` | 6.0 – < 7.0 |
| `MAJOR` | 7.0 – < 8.0 |
| `GREAT` | ≥ 8.0 |

## The service

| | |
|---|---|
| Base URL | `https://earthquake.usgs.gov/` (overridable with `USGSSource.create(basePath, ...)`) |
| Query endpoint | `GET fdsnws/event/1/query?format=geojson&…` (repetition 3) |
| Feed endpoint | `GET earthquakes/feed/v1.0/summary/{magnitude}_{period}.geojson` (repetition 2) |
| Format | GeoJSON `FeatureCollection`, same shape for both endpoints |
| Docs | <https://earthquake.usgs.gov/fdsnws/event/1/> · <https://earthquake.usgs.gov/earthquakes/feed/v1.0/geojson.php> |

**Query parameters**, set through `RequestConfiguration`:

| Method | Parameter sent | Notes |
|---|---|---|
| *(always)* | `format=geojson` | without it USGS answers QuakeML (XML) |
| `atStartTime(LocalDateTime)` | `starttime` | ISO-8601, read as UTC. Unset → USGS default (now − 30 days) |
| `ofMinMagnitude(Double)` | `minmagnitude` | unset → no lower bound |
| `ofMaxMagnitude(Double)` | `maxmagnitude` | unset → no upper bound |

- Parameters that are not set are left out of the URL, so USGS applies its own defaults.
- `min > max` is rejected with `IllegalArgumentException` while building the configuration, so an invalid query is never sent.
- No matching events → `200` with an empty `features` array → empty result, not an error.

**Feeds:** `USGSSource.create(Magnitude, Period)` requests `{magnitude}_{period}.geojson`, with `Magnitude` (`ALL`, `M1_0`, `M2_5`, `M4_5`) and `Period` (`HOUR`, `DAY`, `WEEK`, `MONTH`). The default is `all_day.geojson`. The `significant_*` feeds are left out on purpose: they are chosen by USGS's significance score, not by a magnitude threshold.

**Fields consumed.** Only these are modelled in the input schemas; Gson ignores the rest.

| JSON path | Type | Notes |
|---|---|---|
| `features[].id` | string | event identifier |
| `features[].properties.mag` | number \| null | can be null → event skipped |
| `features[].properties.place` | string \| null | free text, e.g. `"5 km S of Guánica, Puerto Rico"` |
| `features[].properties.time` / `updated` | number | epoch milliseconds (UTC) |
| `features[].properties.type` | string | `earthquake`, `quarry blast`, … |
| `features[].properties.title` | string | |
| `features[].geometry.coordinates` | `[lon, lat, depthKm]` | longitude first (GeoJSON order) |

## Architecture

Each component has one job: only `USGSSource` knows about HTTP, and only `FileSeismWriter` knows about files.

```mermaid
flowchart TB
    Main --> Provider[SeismsProvider]
    Main --> Config[RequestConfiguration]
    Main --> WriterPort[["SeismWriter (interface)"]]
    Provider --> SourcePort[["SeismSource (interface)"]]
    Provider --> Parser[SeismParser]
    USGS[USGSSource] -. implements .-> SourcePort
    FileWriter[FileSeismWriter] -. implements .-> WriterPort
    USGS --> Schemas["schemas: SeismSchema, PropertiesSchema, GeometrySchema"]
    USGS --> Enums["Magnitude, Period"]
    Parser --> Schemas
    Parser --> Domain["domain/model: Seism, Place, Coordinate, SeismicClass, SeismicType"]
    FileWriter --> Json[JsonHandler]
    FileWriter --> Domain
    USGS --> Json
```

| Package | Classes | Role |
|---|---|---|
| `sources` | `SeismSource`, `USGSSource` | Builds the feed or query URL, sends the request with a timeout, checks the status **before** parsing, and deserializes the body with Gson. |
| `sources` | `RequestConfiguration`, `Magnitude`, `Period` | Query filters and feed selection. |
| `schemas` | `SeismSchema`, `PropertiesSchema`, `GeometrySchema` | Input DTOs: the shape of the USGS response. `AnalysisSchema` is the summary output. |
| root | `SeismParser` | Validates a schema and maps it to a `Seism`. Unusable events are skipped and logged. |
| root | `SeismsProvider`, `ProviderResult` | Source + parser. Returns the valid seisms and the skipped count together. |
| root | `SeismsAnalyzer` | Pure summary (counts per class and type, strongest event). Not used by `Main` in repetition 3. |
| `domain/model` | `Seism`, `Place`, `Coordinate`, `SeismicClass`, `SeismicType`, `SeismBuilder` | The domain. No HTTP or JSON code. |
| `writers` | `SeismWriter`, `FileSeismWriter` | `write(Seism)` and `write(Collection<Seism>)`, serialized with Gson to a UTF-8 file. |
| root | `JsonHandler` | Gson configuration (`Instant` as an ISO-8601 string). |
| root | `Main` | Builds the query, runs the provider and writes the result. |

## How it works

`Main` asks for the seisms between M4.5 and M6.0 of the last 7 days:

```java
RequestConfiguration lastWeekModerate = new RequestConfiguration()
        .atStartTime(LocalDateTime.now(ZoneOffset.UTC).minusDays(7))
        .ofMinMagnitude(4.5)
        .ofMaxMagnitude(6.0);

ProviderResult result = provider.getSeisms(lastWeekModerate);
FileSeismWriter.to("temp/query-results.json").write(result.seisms());
```

```mermaid
sequenceDiagram
    participant M as Main
    participant P as SeismsProvider
    participant S as USGSSource
    participant U as USGS API
    participant R as SeismParser
    participant W as FileSeismWriter
    M->>P: getSeisms(configuration)
    P->>S: requestSeisms(configuration)
    S->>U: GET fdsnws/event/1/query?format=geojson&...
    U-->>S: 200 GeoJSON
    S-->>P: List<SeismSchema>
    loop each event
        P->>R: parse(schema)
        R-->>P: Optional<Seism> (empty → skipped)
    end
    P-->>M: ProviderResult(seisms, skipped)
    M->>W: write(seisms)
    W-->>M: temp/query-results.json
```

1. `USGSSource` builds `fdsnws/event/1/query?format=geojson&starttime=…&minmagnitude=4.5&maxmagnitude=6.0` and sends it.
2. A status outside 200–299 is reported with the response body; otherwise the body is deserialized into schemas.
3. `SeismParser` keeps events with a usable `id`, `mag`, `place`, `time`, `updated`, `type`, `title` and coordinates. It reorders `[lon, lat, depth]` into `Coordinate`, converts epoch milliseconds to `Instant`, and classifies the magnitude.
4. `FileSeismWriter` writes the seisms in the order received to `temp/query-results.json` (folder created if missing, git-ignored).

**Errors.**

| Failure | Raised as |
|---|---|
| Status outside 200–299 | `SeismSourceException` with the code and response body (e.g. USGS's reason for a `400`) |
| Query with `min > max` | `IllegalArgumentException` while building `RequestConfiguration` |
| Connection refused or timeout | `SeismSourceConnectionException` |
| Body is not JSON, or has no `features` array | `SeismSourceException` |
| Request interrupted | `SeismSourceInterruptedException` |
| One event with missing or invalid fields | Not an error: skipped, logged and counted in `skipped` |
| Writing the output fails | `WriterException` |

Every message names the URL that was actually requested.

## Short demo

```bash
mvn compile exec:java -Dexec.mainClass=reivajh06.kata3.Main
```

A run against the real service (2026-12-05) wrote 126 seisms between M4.5 and M6.0 from the previous 7 days, with 0 skipped.

**Known input → expected output.** Given the fixture [`sample.geojson`](src/test/resources/usgs/sample.geojson) (5 events, including a non-ASCII place, a quarry blast and an event with `mag: null`), the event with `mag: null` is skipped and the other four are written. First one, from [`expected-query-seisms.json`](src/test/resources/usgs/expected-query-seisms.json):

```json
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
}
```

## Verification

**Automated tests** (`mvn test`, 63 tests, all passing). HTTP tests start a local JDK `HttpServer` on `127.0.0.1` with a random port, so every response is controlled and no internet connection is needed.

- `KnownResponseEndToEndTest`: serves `sample.geojson` at the query endpoint, runs `Main`'s flow and compares the written file with `expected-query-seisms.json`.
- `USGSSourceQueryTest`: parameters sent to the query endpoint, `format=geojson` always, unset parameters left out, `min > max` rejected, `min == max` accepted, empty result, `400` reported with USGS's reason, messages naming the query URL.
- `USGSSourceTest`: valid response, HTTP 500, plain-text `200`, malformed JSON, JSON without `features`, timeout, refused connection, and the feed path per `Magnitude`/`Period`.
- `SeismsProviderTest`: valid seisms kept in order, skipped ones counted, count reset per call, query configuration passed to the source.
- `SeismParserTest`: schema → `Seism` mapping, coordinate order, timestamps, non-ASCII places, skipping null `mag`/`place`/`id`.
- `SeismsAnalyzerTest`, `SeismicClassTest`, `SeismicTypeTest`: summary counts, class boundaries (−0.4, 2.99, 3.0, 4.95, 8.0, …), type names.
- `FileSeismWriterTest`: object vs. array, empty collection → `[]`, UTF-8, missing folders created, previous content overwritten, I/O failure → `WriterException`.

**Manual verification:**

- **HTTP error (404):** `USGSSource.create("https://earthquake.usgs.gov/doesnotexist/")`.
- **Connection failure:** `USGSSource.create("http://localhost:1")`.
- **Timeout:** `USGSSource.create().setRequestTimeout(Duration.ofMillis(1))`.
- **Bad query (400):** `minmagnitude=abc` against the real endpoint; the exception message includes USGS's reason.

## Limitations

- USGS answers `400` when more than 20 000 events match; the client reports it but does not paginate.
- `SeismsAnalyzer` is tested but not used by `Main` in the final version.
- Results are written to a single file that is overwritten on every run.

## Repetitions of the kata

Each repetition was rebuilt from scratch on its own branch, started from the initial commit, with the same service and flow (request → transformation → JSON written with Gson). When finished it was merged into `master` and tagged. Each tag builds on its own and passes its own tests.

| Tag | Variation |
|---|---|
| [`v1.0.0`](https://github.com/Reivajh06/kata3/tree/v1.0.0) | First version. Fixed `all_day` feed; writes a summary: total, skipped, counts per class and type, strongest event. 38 tests. |
| [`v2.0.0`](https://github.com/Reivajh06/kata3/tree/v2.0.0) | Configurable feed: `Magnitude` × `Period` enums select `{magnitude}_{period}.geojson`. The provider returns seisms and skipped count together (`ProviderResult`); DTOs renamed to schemas. 44 tests. |
| [`v3.0.0`](https://github.com/Reivajh06/kata3/tree/v3.0.0) | **Final.** Query endpoint: `RequestConfiguration` (start time, min/max magnitude) filters on the server. Typed `SeismWriter`, HTTP errors include the response body, and `Main` writes the filtered seisms. 63 tests. |

The `master` branch contains the final version.

## Video

> TODO: link to the explanatory video (max. 7 minutes).
