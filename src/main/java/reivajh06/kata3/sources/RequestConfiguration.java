package reivajh06.kata3.sources;

import java.time.LocalDateTime;

public class RequestConfiguration {

	private LocalDateTime startTime;
	private Double minMagnitude;
	private Double maxMagnitude;
	private final String format;

	public RequestConfiguration() {
		format = "geojson";
	}

	public RequestConfiguration atStartTime(LocalDateTime startTime) {
		this.startTime = startTime;
		return this;
	}

	public RequestConfiguration ofMinMagnitude(Double minMagnitude) {
		if(minMagnitude == null || maxMagnitude != null && maxMagnitude < minMagnitude) {
			throw new IllegalArgumentException("Max magnitude cant be smaller than min magnitude");
		}

		this.minMagnitude = minMagnitude;
		return this;
	}

	public RequestConfiguration ofMaxMagnitude(Double maxMagnitude) {
		if(maxMagnitude == null || minMagnitude != null && minMagnitude > maxMagnitude) {
			throw new IllegalArgumentException("Min magnitude cant be greater than max magnitude");
		}

		this.maxMagnitude = maxMagnitude;
		return this;
	}

	public String USGSQueryFormat() {
		StringBuilder format = new StringBuilder();
		format.append("format=%s".formatted(this.format));

		if(startTime != null) format.append("&starttime=%s".formatted(startTime));
		if(minMagnitude != null) format.append("&minmagnitude=%s".formatted(minMagnitude));
		if(maxMagnitude != null) format.append("&maxmagnitude=%s".formatted(maxMagnitude));

		return format.toString();
	}
}
