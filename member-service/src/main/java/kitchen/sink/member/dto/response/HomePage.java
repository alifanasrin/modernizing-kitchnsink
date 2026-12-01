package kitchen.sink.member.dto.response;

/**
 * What the page after signing in shows: the signed-in member's display name (null when there is no member record) and,
 * only for a caller allowed to see everyone, the page of members with the page size actually used (both null otherwise).
 */
public record HomePage(String memberName, Integer pageSize, PaginatedResponse<MemberResponse> members) {
}
