package reivajh06.kata3.writers;

import reivajh06.kata3.JsonHandler;
import reivajh06.kata3.domain.model.Seism;
import reivajh06.kata3.exceptions.WriterException;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.Collection;
import java.util.UUID;

public class FileSeismWriter implements SeismWriter {

	public static FileSeismWriter to(String filepath) {
		return new FileSeismWriter(filepath);
	}

	public static FileSeismWriter writeIn(String directory) {
		return new FileSeismWriter(directory + (directory.endsWith("/") ? "" : "/") + UUID.randomUUID() + ".json");
	}

	private File file;

	private FileSeismWriter(String filepath) {
		file = new File(filepath);
	}

	private void serializeAndWrite(Object object) {
		String content = JsonHandler.serialize(object);

		try {
			file.getAbsoluteFile().getParentFile().mkdirs();

			Files.write(file.toPath(), content.getBytes(), StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.CREATE, StandardOpenOption.WRITE);

		} catch (IOException e) {
			throw new WriterException("An error has occurred while writing seism to %s".formatted(file.toPath().toString()), e);
		}
	}

	@Override
	public void write(Seism seism) {
		serializeAndWrite(seism);
	}

	@Override
	public void write(Collection<Seism> seisms) {
		serializeAndWrite(seisms);
	}
}