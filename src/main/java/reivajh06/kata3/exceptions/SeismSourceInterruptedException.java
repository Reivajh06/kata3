package reivajh06.kata3.exceptions;

public class SeismSourceInterruptedException extends RuntimeException {

	public SeismSourceInterruptedException(String message) {
		super(message);
	}

	public SeismSourceInterruptedException(String message, Throwable cause) {
		super(message, cause);
	}
}
