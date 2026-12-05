package reivajh06.kata3;

import org.junit.jupiter.api.Test;
import reivajh06.kata3.domain.model.Seism;
import reivajh06.kata3.schemas.SeismSchema;

import java.util.List;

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

	@Test
	void keepsValidSeismsInOrderAndCountsTheSkippedOnes() {
		// SeismSource has a single method, so a lambda is enough as a fake source
		SeismsProvider provider = new SeismsProvider(() -> List.of(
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
		SeismsProvider provider = new SeismsProvider(() -> List.of(schema("a", "1.0"), schema("bad", "null")));

		provider.getSeisms();
		ProviderResult second = provider.getSeisms();

		assertEquals(1, second.skipped());
		assertEquals(1, second.seisms().size());
	}

	@Test
	void emptySourceGivesAnEmptyResult() {
		ProviderResult result = new SeismsProvider(List::of).getSeisms();

		assertEquals(0, result.skipped());
		assertTrue(result.seisms().isEmpty());
	}
}
