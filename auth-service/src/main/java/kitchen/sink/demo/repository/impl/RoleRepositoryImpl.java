package kitchen.sink.demo.repository.impl;

import kitchen.sink.demo.entity.Role;
import kitchen.sink.demo.exception.NotFoundException;
import kitchen.sink.demo.repository.RoleRepositoryCustom;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.time.Instant;

public class RoleRepositoryImpl implements RoleRepositoryCustom {

    private final MongoTemplate mongoTemplate;

    public RoleRepositoryImpl(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }


    @Override
    public void replacePermissionsOrThrow(String roleId, java.util.List<String> permissionCodes, Instant now) {
        long matched = mongoTemplate.updateFirst(
                new Query(Criteria.where("_id").is(roleId)),
                new Update().set("permissionCodes", permissionCodes).set("updatedAt", now), Role.class)
                .getMatchedCount();
        if (matched == 0) {
            throw new NotFoundException("Role not found");
        }
    }
}
