package kitchen.sink.demo.repository;

import kitchen.sink.demo.entity.MemberRole;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface MemberRoleRepository extends MongoRepository<MemberRole, String>, MemberRoleRepositoryCustom {

    List<MemberRole> findByMemberId(String memberId);

    boolean existsByRoleId(String roleId);

    /** Removes every role of the member except the ones given (all of them if the list is empty). */
    void deleteByMemberIdAndRoleIdNotIn(String memberId, Collection<String> roleIds);
}
