package reivajh06.kata3;

import reivajh06.ProviderResult;
import reivajh06.kata3.domain.model.Seism;
import reivajh06.kata3.schemas.AnalysisSchema;

import java.time.Instant;
import java.util.Comparator;
import java.util.stream.Collectors;

public class SeismsAnalyzer {

	public AnalysisSchema analyze(ProviderResult result) {
		return new AnalysisSchema(
				Instant.now().toString(),
				result.skipped() + result.seisms().size(),
				result.skipped(),
				result.seisms().stream().collect(Collectors.toMap(Seism::seismicClass, s -> 1, Integer::sum)),
				result.seisms().stream().collect(Collectors.toMap(Seism::type, s -> 1, Integer::sum)),
				result.seisms().stream().max(Comparator.comparing(Seism::magnitude)).orElse(null)
		);
	}
}
