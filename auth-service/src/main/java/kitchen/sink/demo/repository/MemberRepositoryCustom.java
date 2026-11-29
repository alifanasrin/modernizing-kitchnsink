package kitchen.sink.demo.repository;

import kitchen.sink.demo.entity.Member;

import java.time.Instant;

/** Single-document atomic operations on members. */
public interface MemberRepositoryCustom {

    /**
     * Marks the member with this (normalized) email as deactivated at {@code now} and returns it; a member that was
     * deactivated already keeps its earlier time. Null if no member has this email.
     */
    Member deactivate(String email, Instant now);
}
