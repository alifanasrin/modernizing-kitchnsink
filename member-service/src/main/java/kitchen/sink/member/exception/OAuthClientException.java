package kitchen.sink.member.exception;

/** The sign-in flow with auth-service failed; {@code reason} is the code shown on the welcome page. */
public class OAuthClientException extends RuntimeException {

    private final String reason;

    public OAuthClientException(String reason, String message) {
        super(message);
        this.reason = reason;
    }

    public OAuthClientException(String reason, String message, Throwable cause) {
        super(message, cause);
        this.reason = reason;
    }

    public String getReason() {
        return reason;
    }
}
