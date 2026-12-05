package reivajh06.kata3;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reivajh06.kata3.sources.RequestConfiguration;
import reivajh06.kata3.sources.USGSSource;
import reivajh06.kata3.writers.FileSeismWriter;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Kata verification: run the same flow as Main (query → provider → writer) against a local server serving a known
 * response, and compare the generated JSON with the expected one.
 */
class KnownResponseEndToEndTest {

	@Test
	void generatedJsonMatchesExpectedSeisms(@TempDir Path dir) throws IOException {
		byte[] body = Fixtures.read("usgs/sample.geojson").getBytes(StandardCharsets.UTF_8);
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/fdsnws/event/1/query", exchange -> {
			exchange.getResponseHeaders().set("Content-Type", "application/json");
			exchange.sendResponseHeaders(200, body.length);
			try (OutputStream out = exchange.getResponseBody()) {
				out.write(body);
			}
		});
		server.start();

		Path output = dir.resolve("query-results.json");
		ProviderResult result;
		try {
			SeismsProvider provider = new SeismsProvider(USGSSource.create("http://127.0.0.1:" + server.getAddress().getPort()));
			result = provider.getSeisms(new RequestConfiguration()
					.atStartTime(LocalDateTime.of(2026, 11, 18, 0, 0))
					.ofMinMagnitude(0.0));
			FileSeismWriter.to(output.toString()).write(result.seisms());
		} finally {
			server.stop(0);
		}

		JsonElement actual = JsonParser.parseString(Files.readString(output, StandardCharsets.UTF_8));
		JsonElement expected = JsonParser.parseString(Fixtures.read("usgs/expected-query-seisms.json"));

		assertEquals(expected, actual);
		assertEquals(1, result.skipped(), "the event with mag: null is skipped, not written");
	}
}
