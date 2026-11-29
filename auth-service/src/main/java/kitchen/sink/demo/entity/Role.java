package kitchen.sink.demo.entity;

import kitchen.sink.demo.enumeration.Scope;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

/** A role with exactly one scope. Its permission groups are its {@code permissionGroups} shortcodes. Members reference it by name. */
@Document(collection = "role")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class Role {
    @Id
    private String id;
    private String name;
    private Scope scope;
    /** The shortcodes of the role's permission groups (for example {@code pv}); see {@code PermissionDefinition}. */
    private List<String> permissionCodes;
    private Instant createdAt;
    private Instant updatedAt;
}
