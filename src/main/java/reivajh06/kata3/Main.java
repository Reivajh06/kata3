package reivajh06.kata3;

import reivajh06.kata3.sources.SeismSource;
import reivajh06.kata3.sources.USGSSource;

import java.util.Optional;

public class Main {

	public static void main(String[] args) {
		SeismSource source = USGSSource.create();
		System.out.println(
				new SeismParser().parseAll(source.requestSeisms())
						.stream()
						.filter(Optional::isPresent)
						.map(Optional::get)
						.toList()
		);
	}
}
