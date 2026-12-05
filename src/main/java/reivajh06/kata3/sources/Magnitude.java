package reivajh06.kata3.sources;

public enum Magnitude {

	ALL("all"),
	M1_0("1.0"),
	M2_5("2.5"),
	M4_5("4.5");

	final String endpointName;

	Magnitude(String endpointName) {
		this.endpointName = endpointName;
	}

	public String forEndpoint() {
		return endpointName;
	}
}
