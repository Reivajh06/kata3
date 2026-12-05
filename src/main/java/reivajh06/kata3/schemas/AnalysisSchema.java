package reivajh06.kata3.schemas;

import reivajh06.kata3.domain.model.Seism;
import reivajh06.kata3.domain.model.SeismicClass;
import reivajh06.kata3.domain.model.SeismicType;

import java.util.Map;

public record AnalysisSchema(
		String generatedAt,
		int total,
		int skipped,
		Map<SeismicClass, Integer> byClass,
		Map<SeismicType, Integer> byType,
		Seism strongest
) {
}
