package kitchen.sink.member.service;

import kitchen.sink.member.dto.response.HomePage;

import java.util.Collection;

/** The use case behind the page after signing in. */
public interface HomePageService {

    /**
     * Builds the page for the signed-in member. The member list is included only when {@code authorities} contains
     * {@code profile:view:any} (the authority {@code GET /members} needs); the requested page size is kept between 1
     * and 50 and the page number at 1 or more. The name is the first name, or the full name for a caller who sees the member list.
     *
     * @throws kitchen.sink.member.exception.MemberNotFoundException when the signed-in member has no member record
     */
    HomePage load(String email, Collection<String> authorities, int pageNo, int pageSize);
}
