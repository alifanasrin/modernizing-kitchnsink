package kitchen.sink.demo.repository;

import java.time.Instant;

/** Atomic operations on the member-role mapping. */
public interface MemberRoleRepositoryCustom {

    /** Maps the member to the role unless that pair exists already (one atomic upsert). */
    void attach(String memberId, String roleId, Instant now);
}
