package reivajh06.kata3;

import reivajh06.kata3.sources.SeismSource;
import reivajh06.kata3.sources.USGSSource;

public class Main {

	public static void main(String[] args) {
		SeismSource source = USGSSource.create();
		System.out.println(source.requestSeisms());
	}
}
