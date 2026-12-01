package kitchen.sink.demo.repository.impl;

import kitchen.sink.demo.entity.Role;
import kitchen.sink.demo.repository.RoleRepositoryCustom;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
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
    public Role replacePermissions(String roleName, java.util.List<String> permissionCodes, Instant now) {
        return mongoTemplate.findAndModify(
                new Query(Criteria.where("name").is(roleName)),
                new Update().set("permissionCodes", permissionCodes).set("updatedAt", now),
                FindAndModifyOptions.options().returnNew(true), Role.class);
    }
}
