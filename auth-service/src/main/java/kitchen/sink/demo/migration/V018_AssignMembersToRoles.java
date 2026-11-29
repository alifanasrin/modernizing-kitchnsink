package kitchen.sink.demo.migration;

import io.mongock.api.annotations.ChangeUnit;
import io.mongock.api.annotations.Execution;
import io.mongock.api.annotations.RollbackExecution;
import kitchen.sink.demo.entity.MemberRole;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.time.Instant;
import java.util.List;

/** Maps two existing members to their roles in {@code member_role} (ids are the {@code _id} values, stored as ObjectId). */
@ChangeUnit(id = "assign-members-to-roles", order = "018", author = "demo", transactional = false)
public class V018_AssignMembersToRoles {

    private record Assignment(String memberId, String roleId) {
    }

    private static final List<Assignment> ASSIGNMENTS = List.of(
            new Assignment("6b047ed676af374935dcc812", "6b0acaa2a857ff83faf482d1"),
            new Assignment("6afea2ddacc2d1ef65966eac", "6b0acaa2a857ff83faf482d0"));

    /** Adds each mapping unless it exists already, so a re-run changes nothing. */
    @Execution
    public void execute(MongoTemplate mongoTemplate) {
        Instant now = Instant.now();
        for (Assignment a : ASSIGNMENTS) {
            mongoTemplate.upsert(query(a), new Update().setOnInsert("createdAt", now), MemberRole.class);
        }
    }

    /** Removes exactly these mappings. */
    @RollbackExecution
    public void rollback(MongoTemplate mongoTemplate) {
        for (Assignment a : ASSIGNMENTS) {
            mongoTemplate.remove(query(a), MemberRole.class);
        }
    }

    private static Query query(Assignment a) {
        return new Query(Criteria.where("memberId").is(a.memberId()).and("roleId").is(a.roleId()));
    }
}
