package reivajh06.kata3.writers;

import reivajh06.kata3.domain.model.Seism;

import java.util.Collection;

public interface SeismWriter {

	void write(Seism seism);

	void write(Collection<Seism> seisms);
}
