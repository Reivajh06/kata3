package reivajh06.kata3;

import reivajh06.kata3.sources.USGSSource;
import reivajh06.kata3.writers.FileSeismWriter;

public class Main {

	public static void main(String[] args) {
		SeismsProvider provider = new SeismsProvider(USGSSource.create());
		SeismsAnalyzer analyzer = new SeismsAnalyzer();
		FileSeismWriter.to("src/main/resources/analysis.json").write(analyzer.analyze(provider.skipped(), provider.getSeisms()));
	}
}
