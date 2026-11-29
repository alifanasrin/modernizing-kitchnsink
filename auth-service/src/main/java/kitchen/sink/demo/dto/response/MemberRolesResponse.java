package kitchen.sink.demo.dto.response;

import java.util.List;

/** The member's roles after the change. */
public record MemberRolesResponse(String email, List<String> roles) {}
