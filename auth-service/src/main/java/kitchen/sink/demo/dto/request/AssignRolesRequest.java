package kitchen.sink.demo.dto.request;

import java.util.List;

/** Body to replace the roles of a member with a list of roles (by name); every name is checked by the service. */
public record AssignRolesRequest(List<String> roles) {}
