package reivajh06.kata3;

import reivajh06.kata3.domain.model.Seism;

import java.util.List;

public record ProviderResult(
		int skipped,
		List<Seism> seisms
) {
}
