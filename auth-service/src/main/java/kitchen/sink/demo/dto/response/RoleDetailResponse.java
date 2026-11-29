package kitchen.sink.demo.dto.response;

import java.time.Instant;
import java.util.List;

/** A role with the full details of its permission groups. */
public record RoleDetailResponse(String name, String scope, List<PermissionDetail> permissions,
                                 Instant createdAt, Instant updatedAt) {}
