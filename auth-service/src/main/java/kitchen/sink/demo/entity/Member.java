package kitchen.sink.demo.entity;


import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import java.time.Instant;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

@Document(collection = "member")
@AllArgsConstructor
@Getter
@NoArgsConstructor
public class Member {
    @Id
    private String id;

    @Field(name = "email")
    private String email;

    @Field(name = "phone_number")
    private String phoneNo;

    @Field(name = "first_name")
    private String firstName;

    /** Null on members registered with a single-word name before the name was split. */
    @Field(name = "last_name")
    private String lastName;

    /** When the account was deactivated; null (also when the field is missing) means the account is active. */
    @Field(name = "deactivated_at")
    private Instant deactivatedAt;

    /** BCrypt hash; never the raw password. Null for members registered before passwords existed. */
    @Field(name = "password_hash")
    private String passwordHash;

    public boolean active() {
        return deactivatedAt == null;
    }

    public boolean hasPassword() {
        return passwordHash != null;
    }

    /** Only an active member with a password can sign in. */
    public boolean canLogIn() {
        return hasPassword() && active();
    }

    public Member(String email, String phoneNumber, String firstName, String lastName) {
        this(email, phoneNumber, firstName, lastName, null);
    }

    public Member(String email, String phoneNumber, String firstName, String lastName, String passwordHash) {
        this.email = email;
        this.phoneNo = phoneNumber;
        this.firstName = firstName;
        this.lastName = lastName;
        this.passwordHash = passwordHash;
    }
}
