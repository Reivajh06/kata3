package reivajh06.kata3.schemas;

import java.util.Arrays;

public record GeometrySchema(
		double[] coordinates
) {
	@Override
	public String toString() {
		return "GeometryDto{" +
				"coordinates=" + Arrays.toString(coordinates) +
				'}';
	}
}