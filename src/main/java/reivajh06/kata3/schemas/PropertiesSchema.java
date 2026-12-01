package reivajh06.kata3.schemas;

public record PropertiesSchema(
		Double mag,
		String place,
		Double time,
		Double updated,
		String type,
		String title
) {

	@Override
	public String toString() {
		return "PropertiesSchema{" +
				"mag=" + mag +
				", place='" + place + '\'' +
				", time=" + time +
				", updated=" + updated +
				", type='" + type + '\'' +
				", title='" + title + '\'' +
				'}';
	}
}
