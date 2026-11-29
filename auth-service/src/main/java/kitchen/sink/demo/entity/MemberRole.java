package kitchen.sink.demo.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.time.Instant;

/** Mapping table between members and roles: one document per (member, role) pair, both referenced by {@code _id}. */
@Document(collection = "member_role")
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class MemberRole {
    @Id
    private String id;
    /** The {@code _id} of the member. */
    @Field(targetType = FieldType.OBJECT_ID)
    private String memberId;
    /** The {@code _id} of the role. */
    @Field(targetType = FieldType.OBJECT_ID)
    private String roleId;
    private Instant createdAt;
}
