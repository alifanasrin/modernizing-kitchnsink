package kitchen.sink.demo.exception;

/** The request clashes with the current state (for example a duplicate name). Safe to show to clients. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
