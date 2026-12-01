package kitchen.sink.demo.exception;

/** The thing asked for does not exist. The message is safe to show to clients. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }

    public static NotFoundException member() {
        return new NotFoundException("Member not found");
    }

    public static NotFoundException role() {
        return new NotFoundException("Role not found");
    }
}
