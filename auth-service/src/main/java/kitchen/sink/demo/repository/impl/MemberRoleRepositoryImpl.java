package kitchen.sink.demo.repository.impl;

import kitchen.sink.demo.entity.MemberRole;
import kitchen.sink.demo.repository.MemberRoleRepositoryCustom;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.time.Instant;

public class MemberRoleRepositoryImpl implements MemberRoleRepositoryCustom {

    private final MongoTemplate mongoTemplate;

    public MemberRoleRepositoryImpl(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public void attach(String memberId, String roleId, Instant now) {
        mongoTemplate.upsert(new Query(Criteria.where("memberId").is(memberId).and("roleId").is(roleId)),
                new Update().setOnInsert("createdAt", now), MemberRole.class);
    }
}
