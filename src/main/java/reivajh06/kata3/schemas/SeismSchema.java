package reivajh06.kata3.schemas;

public record SeismSchema(
		String id,
		PropertiesSchema properties,
		GeometrySchema geometry
) {
}
