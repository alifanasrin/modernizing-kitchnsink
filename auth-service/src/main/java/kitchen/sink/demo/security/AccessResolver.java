package kitchen.sink.demo.security;

import kitchen.sink.demo.entity.Member;

/** Works out the access of a member from their roles; the grant handlers depend on this, not on the storage. */
public interface AccessResolver {

    Access resolve(Member member);
}
