package kitchen.sink.member.dto.response;

/** A member as shown to clients; built by {@code MemberMapper#toResponse}. */
public record MemberResponse(String firstName, String lastName, String phoneNo, String email, String fullName) {
}
