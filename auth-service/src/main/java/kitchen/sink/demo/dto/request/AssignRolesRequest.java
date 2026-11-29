package kitchen.sink.demo.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Body to replace the roles of a member with a list of roles (by name); every name is checked by the service.
 * {@code roles} is mandatory (an empty list is allowed and leaves the member with no role). */
public record AssignRolesRequest(@NotEmpty(message = "Please send a role to assign") List<String> roles) {}
