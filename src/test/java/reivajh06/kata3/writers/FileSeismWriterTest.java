package reivajh06.kata3.writers;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reivajh06.kata3.JsonHandler;
import reivajh06.kata3.domain.model.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FileSeismWriterTest {

	private static Seism seism(String id, String place) {
		return new SeismBuilder()
				.id(id)
				.magnitude(4.3)
				.type(SeismicType.EARTHQUAKE)
				.seismicClass(SeismicClass.LIGHT)
				.place(new Place(place, new Coordinate(24.3005, 122.9622, 46.912)))
				.time(Instant.parse("2026-11-25T10:18:45.642Z"))
				.updated(Instant.parse("2026-11-25T10:33:14.040Z"))
				.build();
	}

	@Test
	void writesASingleSeismAsAJsonObject(@TempDir Path dir) throws IOException {
		Path file = dir.resolve("seism.json");

		FileSeismWriter.to(file.toString()).write(seism("us1", "18 km SSW of Yonakuni, Japan"));

		JsonObject json = JsonHandler.deserialize(Files.readString(file, StandardCharsets.UTF_8), JsonObject.class);
		assertEquals("us1", json.get("id").getAsString());
		assertEquals("LIGHT", json.get("seismicClass").getAsString());
		assertEquals("2026-11-25T10:18:45.642Z", json.get("time").getAsString(), "Instants are written as ISO strings");
		assertEquals(24.3005, json.getAsJsonObject("place").getAsJsonObject("coordinate").get("latitude").getAsDouble());
	}

	@Test
	void writesACollectionAsAJsonArrayInOrder(@TempDir Path dir) throws IOException {
		Path file = dir.resolve("seisms.json");

		FileSeismWriter.to(file.toString()).write(List.of(seism("a", "x"), seism("b", "y")));

		JsonArray json = JsonHandler.deserialize(Files.readString(file), JsonArray.class);
		assertEquals(2, json.size());
		assertEquals("a", json.get(0).getAsJsonObject().get("id").getAsString());
		assertEquals("b", json.get(1).getAsJsonObject().get("id").getAsString());
	}

	@Test
	void writesAnEmptyCollectionAsAnEmptyArray(@TempDir Path dir) throws IOException {
		Path file = dir.resolve("seisms.json");

		FileSeismWriter.to(file.toString()).write(List.of());

		assertEquals(0, JsonHandler.deserialize(Files.readString(file), JsonArray.class).size());
	}

	@Test
	void writesUtf8AndCreatesMissingFolders(@TempDir Path dir) throws IOException {
		Path file = dir.resolve("nested/out/seism.json");

		FileSeismWriter.to(file.toString()).write(seism("pr1", "5 km S of Guánica, Puerto Rico"));

		assertTrue(Files.readString(file, StandardCharsets.UTF_8).contains("Guánica"), "file must be UTF-8 encoded");
	}

	@Test
	void overwritesPreviousContent(@TempDir Path dir) throws IOException {
		Path file = dir.resolve("seism.json");
		Files.writeString(file, "x".repeat(10_000));

		FileSeismWriter.to(file.toString()).write(seism("us1", "y"));

		assertFalse(Files.readString(file).contains("xxx"), "old content must be truncated");
	}

	@Test
	void writeInCreatesOneJsonFileWithAGeneratedNameInsideTheDirectory(@TempDir Path dir) throws IOException {
		Path folder = dir.resolve("runs");

		FileSeismWriter.writeIn(folder.toString()).write(seism("us1", "x"));

		try (var files = Files.list(folder)) {
			List<Path> written = files.toList();
			assertEquals(1, written.size());
			assertTrue(written.get(0).getFileName().toString().endsWith(".json"));
		}
	}

	@Test
	void ioFailureIsWrappedInWriterException(@TempDir Path dir) {
		// the target path is an existing directory, so it cannot be opened as a file
		assertThrows(reivajh06.kata3.exceptions.WriterException.class,
				() -> FileSeismWriter.to(dir.toString()).write(seism("us1", "x")));
	}
}
