package reivajh06.kata3.sources;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import reivajh06.kata3.JsonHandler;
import reivajh06.kata3.domain.model.Seism;
import reivajh06.kata3.exceptions.SeismSourceConnectionException;
import reivajh06.kata3.exceptions.SeismSourceException;
import reivajh06.kata3.exceptions.SeismSourceInterruptedException;
import reivajh06.kata3.schemas.SeismSchema;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.List;

public class USGSSource implements SeismSource {

	private static final int MIN_SUCCESSFUL_CODE = 200;
	private static final int MAX_SUCCESSFUL_CODE = 299;
	private static final String REMOTE_USGS_PATH = "https://earthquake.usgs.gov/";


	private final String summaryEndpoint;
	private final String queryEndpoint;

	public static USGSSource create(String providerBasePath, Magnitude magnitude, Period period) {
		return new USGSSource(providerBasePath, magnitude, period);
	}

	public static USGSSource create(Magnitude magnitude, Period period) {
		return create(REMOTE_USGS_PATH, magnitude, period);
	}

	public static USGSSource create() {
		return create(Magnitude.ALL, Period.DAY);
	}

	public static USGSSource create(String providerBasePath) {
		return create(providerBasePath, Magnitude.ALL, Period.DAY);
	}

	private final String providerBasePath;
	private Duration requestTimeout;

	private USGSSource(String providerBasePath, Magnitude magnitude, Period period) {
		this.providerBasePath = providerBasePath.endsWith("/") ? providerBasePath : providerBasePath + "/";
		requestTimeout = Duration.of(3, ChronoUnit.MINUTES);
		summaryEndpoint = "earthquakes/feed/v1.0/summary/"
				+ magnitude.forEndpoint().toLowerCase()
				+ "_"
				+ period.name().toLowerCase()
				+ ".geojson";
		queryEndpoint = "fdsnws/event/1/query?";
	}

	public String providerBasePath() {
		return providerBasePath;
	}

	public USGSSource setRequestTimeout(Duration requestTimeout) {
		this.requestTimeout = requestTimeout;
		return this;
	}

	private List<SeismSchema> requestSeismsToEndpoint(String endpoint) {
		HttpRequest request = HttpRequest.newBuilder()
				.uri(URI.create(providerBasePath + endpoint))
				.GET()
				.timeout(requestTimeout)
				.build();

		List< SeismSchema> seisms;
		HttpResponse<String> response;

		try(HttpClient client = HttpClient.newHttpClient()) {
			response = client.send(request, HttpResponse.BodyHandlers.ofString());

		} catch(HttpTimeoutException | ConnectException e) {
			throw new SeismSourceConnectionException("Ongoing request for seisms fetching has exceeded maximum amount of time allowed for endpoint %s".formatted(providerBasePath + endpoint), e);

		} catch(IOException e) {
			throw new SeismSourceException("Unexpected exception has occurred while fetching seisms from %s".formatted(providerBasePath + endpoint), e);

		} catch(InterruptedException e) {
			throw new SeismSourceInterruptedException("Ongoing request for seisms fetching to %s has been interrupted".formatted(providerBasePath + endpoint), e);
		}

		if(response.statusCode() < MIN_SUCCESSFUL_CODE || response.statusCode() > MAX_SUCCESSFUL_CODE) {
			throw new SeismSourceException("Server responded with %s code while fetching seisms from %s. Please check server availability. Response obtained: %s".formatted(response.statusCode(), providerBasePath + endpoint, response.body()));
		}

		try {
			JsonElement features = JsonHandler.deserialize(response.body(), JsonObject.class)
					.asMap()
					.get("features");

			seisms = features
					.getAsJsonArray()
					.asList()
					.stream()
					.map(j -> JsonHandler.deserialize(j.toString(), SeismSchema.class))
					.toList();

		} catch(Exception e) {
			throw new SeismSourceException("Obtained invalid response from %s. Please check if source returns valid responses for seisms fetching".formatted(providerBasePath + endpoint));
		}

		return seisms;
	}

	@Override
	public List<SeismSchema> requestSeisms() {
		return requestSeismsToEndpoint(summaryEndpoint);
	}

	@Override
	public List<SeismSchema> requestSeisms(RequestConfiguration configuration) {
		return requestSeismsToEndpoint(queryEndpoint + configuration.USGSQueryFormat());
	}
}