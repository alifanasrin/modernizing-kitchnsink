package kitchen.sink.demo.dto.request;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/** Body to attach permission groups (shortcodes such as {@code pv}) to a role; checked by the service. */
public record AttachPermissionGroupsRequest(@NotEmpty List<String> permissionGroups) {}
