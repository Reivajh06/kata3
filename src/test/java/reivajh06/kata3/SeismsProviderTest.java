package reivajh06.kata3;

import org.junit.jupiter.api.Test;
import reivajh06.kata3.domain.model.Seism;
import reivajh06.kata3.schemas.SeismSchema;
import reivajh06.kata3.sources.RequestConfiguration;
import reivajh06.kata3.sources.SeismSource;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class SeismsProviderTest {

	private static SeismSchema schema(String id, String mag) {
		return JsonHandler.deserialize("""
				{
				  "id": "%s",
				  "properties": { "mag": %s, "place": "somewhere", "time": 1795601925642, "updated": 1795602794040,
				                  "type": "earthquake", "title": "M ? - somewhere" },
				  "geometry": { "type": "Point", "coordinates": [122.9622, 24.3005, 46.912] }
				}""".formatted(id, mag), SeismSchema.class);
	}

	/** Fake source: SeismSource has two methods now, so it can no longer be a lambda. */
	private static SeismSource sourceOf(SeismSchema... schemas) {
		return new SeismSource() {
			@Override
			public List<SeismSchema> requestSeisms() {
				return List.of(schemas);
			}

			@Override
			public List<SeismSchema> requestSeisms(RequestConfiguration configuration) {
				return List.of(schemas);
			}
		};
	}

	@Test
	void keepsValidSeismsInOrderAndCountsTheSkippedOnes() {
		SeismsProvider provider = new SeismsProvider(sourceOf(
				schema("a", "1.0"),
				schema("bad1", "null"),
				schema("b", "4.3"),
				schema("", "2.0"),
				schema("c", "6.1")));

		ProviderResult result = provider.getSeisms();

		assertEquals(List.of("a", "b", "c"), result.seisms().stream().map(Seism::id).toList());
		assertEquals(2, result.skipped());
	}

	@Test
	void skippedCountDoesNotAccumulateAcrossCalls() {
		SeismsProvider provider = new SeismsProvider(sourceOf(schema("a", "1.0"), schema("bad", "null")));

		provider.getSeisms();
		ProviderResult second = provider.getSeisms();

		assertEquals(1, second.skipped());
		assertEquals(1, second.seisms().size());
	}

	@Test
	void queryGoesToTheSourceWithTheGivenConfigurationAndIsParsedTheSameWay() {
		AtomicReference<RequestConfiguration> received = new AtomicReference<>();
		SeismSource source = new SeismSource() {
			@Override
			public List<SeismSchema> requestSeisms() {
				throw new AssertionError("a query must not use the feed");
			}

			@Override
			public List<SeismSchema> requestSeisms(RequestConfiguration configuration) {
				received.set(configuration);
				return List.of(schema("a", "1.0"), schema("bad", "null"));
			}
		};
		RequestConfiguration configuration = new RequestConfiguration().ofMinMagnitude(1.0);

		ProviderResult result = new SeismsProvider(source).getSeisms(configuration);

		assertSame(configuration, received.get());
		assertEquals(List.of("a"), result.seisms().stream().map(Seism::id).toList());
		assertEquals(1, result.skipped());
	}

	@Test
	void emptySourceGivesAnEmptyResult() {
		ProviderResult result = new SeismsProvider(sourceOf()).getSeisms();

		assertEquals(0, result.skipped());
		assertTrue(result.seisms().isEmpty());
	}
}
