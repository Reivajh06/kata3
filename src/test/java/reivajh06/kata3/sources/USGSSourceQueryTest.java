package reivajh06.kata3.sources;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import reivajh06.kata3.Fixtures;
import reivajh06.kata3.exceptions.SeismSourceException;
import reivajh06.kata3.schemas.SeismSchema;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Repetition 3 variation: requests to the FDSN query endpoint, against a local JDK HttpServer. */
class USGSSourceQueryTest {

	private static final String QUERY_PATH = "/fdsnws/event/1/query";

	private HttpServer server;
	private final AtomicReference<URI> requested = new AtomicReference<>();

	/** Starts a server that records the request URI and answers with the given status, type and body. */
	private USGSSource sourceServing(int status, String contentType, String body) throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", exchange -> {
			requested.set(exchange.getRequestURI());
			byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().set("Content-Type", contentType);
			exchange.sendResponseHeaders(status, bytes.length);
			try (OutputStream out = exchange.getResponseBody()) {
				out.write(bytes);
			}
		});
		server.start();
		return USGSSource.create("http://127.0.0.1:" + server.getAddress().getPort());
	}

	private USGSSource sourceAnsweringEmpty() throws IOException {
		return sourceServing(200, "application/json", "{\"type\": \"FeatureCollection\", \"features\": []}");
	}

	private Map<String, String> requestedParameters() {
		String query = requested.get().getRawQuery();
		if (query == null || query.isEmpty()) return Map.of();
		return Arrays.stream(query.split("&"))
				.map(pair -> pair.split("=", 2))
				.collect(Collectors.toMap(
						kv -> kv[0],
						kv -> kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : ""));
	}

	@AfterEach
	void stopServer() {
		if (server != null) server.stop(0);
	}

	@Test
	void sendsEveryConfiguredParameterToTheQueryEndpoint() throws IOException {
		LocalDateTime start = LocalDateTime.of(2026, 12, 1, 0, 0);

		sourceAnsweringEmpty().requestSeisms(new RequestConfiguration()
				.atStartTime(start)
				.ofMinMagnitude(2.5)
				.ofMaxMagnitude(6.0));

		assertEquals(QUERY_PATH, requested.get().getPath());
		Map<String, String> params = requestedParameters();
		assertEquals("geojson", params.get("format"));
		assertEquals(start, LocalDateTime.parse(params.get("starttime")), "starttime must be ISO-8601");
		assertEquals(2.5, Double.parseDouble(params.get("minmagnitude")));
		assertEquals(6.0, Double.parseDouble(params.get("maxmagnitude")));
	}

	@Test
	void alwaysAsksForGeoJson() throws IOException {
		sourceAnsweringEmpty().requestSeisms(new RequestConfiguration().ofMinMagnitude(4.5));

		// without format=geojson USGS answers QuakeML (XML)
		assertEquals("geojson", requestedParameters().get("format"));
	}

	@Test
	void leavesOutParametersThatWereNotConfigured() throws IOException {
		sourceAnsweringEmpty().requestSeisms(new RequestConfiguration().ofMinMagnitude(4.5));

		Map<String, String> params = requestedParameters();
		assertEquals(4.5, Double.parseDouble(params.get("minmagnitude")));
		// USGS defaults apply instead: starttime = now - 30 days, no maximum magnitude.
		// Sending "starttime=null" gets a 400, and "maxmagnitude=0.0" filters out every event.
		assertFalse(params.containsKey("starttime"), "unset starttime must not be sent, got: " + params);
		assertFalse(params.containsKey("maxmagnitude"), "unset maxmagnitude must not be sent, got: " + params);
	}

	@Test
	void rejectsMaximumMagnitudeBelowTheMinimumWhileBuilding() {
		RequestConfiguration configuration = new RequestConfiguration().ofMinMagnitude(5.0);

		assertThrows(IllegalArgumentException.class, () -> configuration.ofMaxMagnitude(3.0));
	}

	@Test
	void rejectsMinimumMagnitudeAboveTheMaximumWhileBuilding() {
		RequestConfiguration configuration = new RequestConfiguration().ofMaxMagnitude(3.0);

		assertThrows(IllegalArgumentException.class, () -> configuration.ofMinMagnitude(5.0));
	}

	@Test
	void acceptsEqualMinimumAndMaximum() throws IOException {
		sourceAnsweringEmpty().requestSeisms(new RequestConfiguration().ofMinMagnitude(4.0).ofMaxMagnitude(4.0));

		assertEquals(4.0, Double.parseDouble(requestedParameters().get("minmagnitude")));
		assertEquals(4.0, Double.parseDouble(requestedParameters().get("maxmagnitude")));
	}

	@Test
	void deserializesTheQueryResponseWithTheSameSchemaAsTheFeeds() throws IOException {
		USGSSource source = sourceServing(200, "application/json", Fixtures.read("usgs/sample.geojson"));

		List<SeismSchema> schemas = source.requestSeisms(new RequestConfiguration().ofMinMagnitude(0.0));

		assertEquals(5, schemas.size());
		assertEquals("ci1", schemas.get(0).id());
		assertEquals("5 km S of Guánica, Puerto Rico", schemas.get(2).properties().place());
	}

	@Test
	void noMatchingEventsIsAnEmptyResultNotAnError() throws IOException {
		// USGS answers a geojson query without matches with 200 and an empty features array (checked live).
		List<SeismSchema> schemas = sourceAnsweringEmpty().requestSeisms(new RequestConfiguration().ofMinMagnitude(9.9));

		assertTrue(schemas.isEmpty());
	}

	@Test
	void badRequestIsReportedWithTheReasonGivenByUsgs() throws IOException {
		USGSSource source = sourceServing(400, "text/plain;charset=UTF-8", """
				Error 400: Bad Request

				Bad minmagnitude value "abc". Valid values are numeric
				""");

		SeismSourceException e = assertThrows(SeismSourceException.class,
				() -> source.requestSeisms(new RequestConfiguration().ofMinMagnitude(1.0)));

		assertTrue(e.getMessage().contains("400"), "should mention the status, got: " + e.getMessage());
		assertTrue(e.getMessage().contains("Bad minmagnitude value"),
				"should include USGS's explanation from the body, got: " + e.getMessage());
	}

	@Test
	void errorMessagesNameTheQueryEndpointNotTheFeed() throws IOException {
		USGSSource source = sourceServing(500, "text/plain", "Internal Server Error");

		SeismSourceException e = assertThrows(SeismSourceException.class,
				() -> source.requestSeisms(new RequestConfiguration().ofMinMagnitude(1.0)));

		assertTrue(e.getMessage().contains("fdsnws/event/1/query"), "got: " + e.getMessage());
		assertFalse(e.getMessage().contains("summary"), "the feed URL is not what was requested: " + e.getMessage());
	}
}
