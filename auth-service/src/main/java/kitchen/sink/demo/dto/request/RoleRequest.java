package kitchen.sink.demo.dto.request;

import jakarta.validation.constraints.Size;
import kitchen.sink.demo.enumeration.Scope;

import java.util.List;

/**
 * Body to create a role. {@code permissionGroups} are permission shortcodes (for example {@code pv}) and
 * {@code scope} is {@code self} or {@code any}. The name, the groups and the scope are mandatory, but nothing is
 * checked for blank, empty or null here: the service validates them and reports every problem at once.
 */
public record RoleRequest(
        @Size(max = 50, message = "name must be at most 50 characters") String name,
        List<String> permissionCodes,
        Scope scope) {}
