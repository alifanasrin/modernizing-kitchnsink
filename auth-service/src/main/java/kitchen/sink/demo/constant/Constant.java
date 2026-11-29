package kitchen.sink.demo.constant;

import java.time.Duration;

public final class Constant {
    public static final String BAD_GRANT = "Invalid Grant Request";
    public static final String BAD_CREDENTIALS = "Invalid email or password";
    public static final String BAD_ACCESS_TOKEN = "Invalid or expired access token";
    public static final String DEFAULT_ROLE = "USER";
    public static final String BAD_REQUEST = "Unknown or expired authorization request";
    /** How long a code can be redeemed; short on purpose. */
    public static final Duration CODE_TTL = Duration.ofSeconds(60);
    /** How long a request may wait for the login. */
    public static final Duration PENDING_TTL = Duration.ofMinutes(5);


}
