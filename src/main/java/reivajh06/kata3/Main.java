package reivajh06.kata3;

import reivajh06.kata3.sources.Magnitude;
import reivajh06.kata3.sources.Period;
import reivajh06.kata3.sources.USGSSource;
import reivajh06.kata3.writers.FileSeismWriter;

public class Main {

	public static void main(String[] args) {
		SeismsProvider provider = new SeismsProvider(USGSSource.create(Magnitude.M1_0, Period.HOUR));
		SeismsAnalyzer analyzer = new SeismsAnalyzer();
		FileSeismWriter.writeIn("temp").write(analyzer.analyze(provider.getSeisms()));
	}
}
