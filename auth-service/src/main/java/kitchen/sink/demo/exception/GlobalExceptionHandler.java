package kitchen.sink.demo.exception;

import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.config.ConfigDataResourceNotFoundException;
import org.springframework.dao.DuplicateKeyException;
import jakarta.validation.ConstraintViolationException;
import kitchen.sink.demo.dto.response.ErrorResponse;
import kitchen.sink.demo.dto.response.RoleErrorResponse;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.LocalDateTime;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Returns 401 when authentication fails. */
    @ExceptionHandler(AuthenticationFailedException.class)
    public ResponseEntity<ErrorResponse> handleAuthenticationFailed(AuthenticationFailedException ex) {
        return refuse(HttpStatus.UNAUTHORIZED, ex);
    }

    /** Returns 403 when the caller is not allowed to do this. */
    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<ErrorResponse> handleForbidden(ForbiddenException ex) {
        return refuse(HttpStatus.FORBIDDEN, ex);
    }

    /** Returns 400 for a role request with an unknown role and/or permission codes, each problem listed in {@code errors}. */
    @ExceptionHandler(InvalidRoleRequestException.class)
    public ResponseEntity<RoleErrorResponse> handleInvalidRoleRequest(InvalidRoleRequestException ex) {
        log.error("role request refused: {}", ex.getErrors());
        return ResponseEntity.badRequest().body(new RoleErrorResponse(HttpStatus.BAD_REQUEST.value(),
                ex.getMessage(), ex.getErrors(), LocalDateTime.now()));
    }

    /** Returns 404 when the member (or other thing) asked for does not exist. */
    @ExceptionHandler({NoResourceFoundException.class,NotFoundException.class})
    public ResponseEntity<ErrorResponse> handleNotFound(NotFoundException ex) {
        return refuse(HttpStatus.NOT_FOUND, ex);
    }

    /** Returns 409 when the request clashes with the current state. */
    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ErrorResponse> handleConflict(ConflictException ex) {
        return refuse(HttpStatus.CONFLICT, ex);
    }

    /** Returns 400 for a rejected password, grant or authorization request. */
    @ExceptionHandler({InvalidPasswordException.class, InvalidGrantException.class,
            InvalidAuthorizationRequestException.class})
    public ResponseEntity<ErrorResponse> handleInvalidRequest(RuntimeException ex) {
        return refuse(HttpStatus.BAD_REQUEST, ex);
    }

    /**
     * A failed call to member-service (the only Feign client). 409 = member-service already has the email, 503 = it is
     * unavailable or gave no answer (status -1: connection refused, timeout), anything else is a 500. The cause is only
     * logged, never shown (it may hold member data).
     */
    @ExceptionHandler(FeignException.class)
    public ResponseEntity<ErrorResponse> handleFeign(FeignException ex) {
        log.error("error occured creating member profile with error status {} " +
                        "and message {}" ,ex.status(), ex.getMessage());
        HttpStatus status = ex.status() == 409 ? HttpStatus.CONFLICT
                : (ex.status() == 503 || ex.status() == -1) ? HttpStatus.SERVICE_UNAVAILABLE
                : HttpStatus.INTERNAL_SERVER_ERROR;
        log.error("member-service call failed with {}, registration rolled back", ex.status(), ex);
        String message = switch (status) {
            case CONFLICT -> "Member Already Exist";
            case SERVICE_UNAVAILABLE -> "Registration is temporarily unavailable, please try again later";
            default -> "Something went wrong, please try again later";
        };
        return ResponseEntity.status(status).body(new ErrorResponse(status.value(), message, LocalDateTime.now()));
    }

    private ResponseEntity<ErrorResponse> refuse(HttpStatus status, RuntimeException ex) {
        log.error("request refused with {}: {}", status.value(), ex.getMessage());
        return ResponseEntity.status(status)
                .body(new ErrorResponse(status.value(), ex.getMessage(), LocalDateTime.now()));
    }

    /** Returns 409 when a record with the same unique key already exists. */
    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateKeyException(DuplicateKeyException e) {
        // the driver message quotes the duplicated value (an email), so it is not logged
        log.error("duplicate key: a record with the same unique value already exists");
        ErrorResponse body = new ErrorResponse(
                HttpStatus.CONFLICT.value(),
                "Member Already Exist",
                LocalDateTime.now());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }


    /** Returns 400 for a failed parameter validation. */
    @ExceptionHandler(exception = {ConstraintViolationException.class, HttpRequestMethodNotSupportedException.class })
    public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException ex) {
        log.error("constraint violation: {}", ex.getMessage());
        ErrorResponse body = new ErrorResponse(
                HttpStatus.BAD_REQUEST.value(),
                ex.getMessage(),
                LocalDateTime.now());
        return ResponseEntity.badRequest().body(body);
    }

    // Spring MVC's own client-error exceptions; without these the catch-all below turns them into 500s.
    /** Returns 400 with the messages of the failed method validations. */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> handleMethodValidation(HandlerMethodValidationException ex) {
        String message = ex.getParameterValidationResults().stream()
                .flatMap(r -> r.getResolvableErrors().stream())
                .map(MessageSourceResolvable::getDefaultMessage)
                .collect(java.util.stream.Collectors.joining(", "));
        log.error("invalid request parameters: {}", message);
        return ResponseEntity.badRequest()
                .body(new ErrorResponse(400, message, LocalDateTime.now()));
    }

    /** Returns 400 for unreadable, mistyped or incomplete requests. */
    @ExceptionHandler({MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class, MethodArgumentNotValidException.class})
    public ResponseEntity<ErrorResponse> handleBadRequest(Exception ex) {
        log.error("bad request: {}", ex.getMessage());
        return ResponseEntity.badRequest()
                .body(new ErrorResponse(400, "Malformed request", LocalDateTime.now()));
    }

    /** A refusal by method security goes back to the security filter chain, which writes the 403 (RestAuthenticationHandlers). */
    @ExceptionHandler(AccessDeniedException.class)
    public void accessDenied(AccessDeniedException e) {
        throw e;
    }

    /** Returns 500 with a generic message for any unhandled error. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> fallBackException(Exception e) {
        log.error("uncaught exception", e);
        ErrorResponse body = new ErrorResponse(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "Something went wrong, please try again later",
                LocalDateTime.now());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
    }
}
