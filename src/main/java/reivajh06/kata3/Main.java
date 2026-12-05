package reivajh06.kata3;

import reivajh06.kata3.sources.RequestConfiguration;
import reivajh06.kata3.sources.USGSSource;
import reivajh06.kata3.writers.FileSeismWriter;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

public class Main {

	public static void main(String[] args) {
		SeismsProvider provider = new SeismsProvider(USGSSource.create());

		RequestConfiguration lastWeekModerate = new RequestConfiguration()
				.atStartTime(LocalDateTime.now(ZoneOffset.UTC).minusDays(7))
				.ofMinMagnitude(4.5)
				.ofMaxMagnitude(6.0);

		ProviderResult result = provider.getSeisms(lastWeekModerate);
		FileSeismWriter.to("temp/query-results.json").write(result.seisms());

		System.out.printf("%d seisms written to temp/query-results.json (%d skipped)%n",
				result.seisms().size(), result.skipped());
	}
}
