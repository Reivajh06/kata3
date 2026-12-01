package reivajh06.kata3;

import reivajh06.kata3.domain.model.*;
import reivajh06.kata3.schemas.GeometrySchema;
import reivajh06.kata3.schemas.PropertiesSchema;
import reivajh06.kata3.schemas.SeismSchema;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

public class SeismParser {

	private final Logger logger;
	private Map<String, Object> invalidValues;

	public SeismParser() {
		this.logger = Logger.getLogger(SeismParser.class.getName());
	}

	public Optional<Seism> parse(SeismSchema schema) {
		invalidValues = new HashMap<>();

		if(schema.id() == null || schema.id().isEmpty()) {
			logger.severe("MALFORMED DTO ENCOUNTERED: ID IS EITHER EMPTY OR NULL");
			return Optional.empty();
		}

		validateProperties(schema.properties());
		validateGeometry(schema.geometry());

		if(!invalidValues.isEmpty()) {
			logger.warning("DTO OF ID %s HAS MALFORMED OR MISSING VALUES: %s".formatted(schema.id(), invalidValues));
			return Optional.empty();
		}

		Place place = new Place(
				schema.properties().place(),
				new Coordinate(
						schema.geometry().coordinates()[1],
						schema.geometry().coordinates()[0],
						schema.geometry().coordinates()[2]
				)
		);

		SeismBuilder builder = new SeismBuilder()
				.id(schema.id())
				.magnitude(schema.properties().mag())
				.seismicClass(SeismicClass.fromMagnitude(schema.properties().mag()))
				.type(SeismicType.parse(schema.properties().type()))
				.place(place)
				.time(Instant.ofEpochMilli(schema.properties().time().longValue()))
				.updated(Instant.ofEpochMilli(schema.properties().updated().longValue()));

		return Optional.of(builder.build());
	}

	private void validateGeometry(GeometrySchema geometry) {
		if(!isValid(geometry.coordinates()[0])) invalidValues.put("longitude", geometry.coordinates()[0]);
		if(!isValid(geometry.coordinates()[1])) invalidValues.put("latitude", geometry.coordinates()[1]);
		if(!isValid(geometry.coordinates()[2])) invalidValues.put("depth", geometry.coordinates()[2]);
	}

	private void validateProperties(PropertiesSchema properties) {
		if(properties.type() == null || properties.type().isEmpty()) invalidValues.put("type", properties.type());
		if(properties.title() == null || properties.title().isEmpty()) invalidValues.put("title", properties.title());
		if(properties.place() == null || properties.place().isEmpty()) invalidValues.put("place", properties.place());

		if(!isValid(properties.mag())) invalidValues.put("magnitude", properties.mag());
		if(!isValid(properties.time())) invalidValues.put("time", properties.time());
		if(!isValid(properties.updated())) invalidValues.put("updated", properties.updated());
	}

	public List<Optional<Seism>> parseAll(List<SeismSchema> schemas) {
		return schemas.stream()
				.map(this::parse)
				.toList();
	}

	private boolean isValid(Double value) {
		return value != null && !value.isNaN() && !value.isInfinite();
	}
}
