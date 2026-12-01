package reivajh06.kata3;

import reivajh06.kata3.domain.model.Seism;
import reivajh06.kata3.sources.SeismSource;
import reivajh06.kata3.sources.USGSSource;
import reivajh06.kata3.writers.FileSeismWriter;

import java.util.List;
import java.util.Optional;

public class Main {

	public static void main(String[] args) {
		SeismSource source = USGSSource.create();
		List<Seism> list = new SeismParser().parseAll(source.requestSeisms())
				.stream()
				.filter(Optional::isPresent)
				.map(Optional::get)
				.toList();
		System.out.println(
				list
		);

		FileSeismWriter.to("temp/results.json").write(list);
		FileSeismWriter.to("temp/analysis.json").write(new SeismsAnalyzer().analyze(0, list));
	}
}
