package kitchen.sink.demo.repository.impl;

import kitchen.sink.demo.entity.Member;
import kitchen.sink.demo.repository.MemberRepositoryCustom;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.time.Instant;

public class MemberRepositoryImpl implements MemberRepositoryCustom {

    private final MongoTemplate mongoTemplate;

    public MemberRepositoryImpl(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public Member deactivate(String email, Instant now) {
        // $min sets a missing field and keeps the earlier value of an existing one, so a repeat changes nothing
        return mongoTemplate.findAndModify(new Query(Criteria.where("email").is(email)),
                new Update().min("deactivatedAt", now), FindAndModifyOptions.options().returnNew(true), Member.class);
    }
}
