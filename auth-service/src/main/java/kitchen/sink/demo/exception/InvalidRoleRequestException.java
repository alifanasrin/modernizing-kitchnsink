package kitchen.sink.demo.exception;

import kitchen.sink.demo.dto.response.RoleRequestErrors;

/**
 * A role request with an unknown role and/or unknown permission codes. Each problem is an entry of
 * {@link RoleRequestErrors}, not a text: the response body lists them one by one.
 */
public class InvalidRoleRequestException extends RuntimeException {

    public static final String MESSAGE = "Invalid role request";

    private final transient RoleRequestErrors errors;

    public InvalidRoleRequestException(RoleRequestErrors errors) {
        super(MESSAGE);
        this.errors = errors;
    }

    public RoleRequestErrors getErrors() {
        return errors;
    }
}
