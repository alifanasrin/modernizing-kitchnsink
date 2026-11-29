package kitchen.sink.demo.repository.impl;

import kitchen.sink.demo.entity.MemberRole;
import org.bson.Document;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MemberRoleRepositoryImplTest {

    static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Mock MongoTemplate mongo;

    @Test
    @Tag("critical")
    void attach_upsertsOneDocumentPerMemberAndRole_andStampsTheTimeOnlyOnInsert() {
        new MemberRoleRepositoryImpl(mongo).attach("m1", "r1", NOW);

        ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<Update> update = ArgumentCaptor.forClass(Update.class);
        verify(mongo).upsert(query.capture(), update.capture(), eq(MemberRole.class));
        assertThat(query.getValue().getQueryObject()).isEqualTo(new Document("memberId", "m1").append("roleId", "r1"));
        // setOnInsert, so attaching again never changes createdAt
        assertThat(update.getValue().getUpdateObject()).isEqualTo(new Document("$setOnInsert", new Document("createdAt", NOW)));
    }
}
