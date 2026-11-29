package kitchen.sink.demo.dto.response;

import java.time.LocalDateTime;

/** The 400 body for a bad role request: the usual status, message and timestamp, plus each problem in {@code errors}. */
public record RoleErrorResponse(int status, String message, RoleRequestErrors errors, LocalDateTime timestamp) {}
