package reivajh06.kata3.exceptions;

public class SeismSourceConnectionException extends RuntimeException {

	public SeismSourceConnectionException(String message) {
		super(message);
	}

	public SeismSourceConnectionException(String message, Throwable cause) {
		super(message, cause);
	}
}
