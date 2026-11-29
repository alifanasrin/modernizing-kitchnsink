package kitchen.sink.demo.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** A permission group, for example {@code profile:view}; roles reference it by {@code name}. */
@Document(collection = "permissions")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class Permission {
    @Id
    private String id;
    /** The full permission, unique (for example {@code profile:view}). */
    private String name;
    /** Short unique code used in the token's {@code pg} claim (for example {@code pv}). */
    private String shortcode;
    private String description;
    private Instant createdAt;
    private Instant updatedAt;
}
