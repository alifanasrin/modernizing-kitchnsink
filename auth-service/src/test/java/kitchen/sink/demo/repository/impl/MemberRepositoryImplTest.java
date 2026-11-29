package kitchen.sink.demo.repository.impl;

import kitchen.sink.demo.entity.Member;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MemberRepositoryImplTest {

    static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Mock MongoTemplate mongo;
    MemberRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        repository = new MemberRepositoryImpl(mongo);
    }

    @Test
    @Tag("critical")
    void deactivate_usesMinOnTheEmail_soARepeatKeepsTheFirstTime_andReturnsTheUpdatedMember() {
        Member member = new Member("ann@example.com", "1234567890", "Ann", "Lee", "$2a$h");
        when(mongo.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(Member.class)))
                .thenReturn(member);

        Member result = repository.deactivate("ann@example.com", NOW);

        assertThat(result).isSameAs(member);
        ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<Update> update = ArgumentCaptor.forClass(Update.class);
        ArgumentCaptor<FindAndModifyOptions> options = ArgumentCaptor.forClass(FindAndModifyOptions.class);
        verify(mongo).findAndModify(query.capture(), update.capture(), options.capture(), eq(Member.class));
        assertThat(query.getValue().getQueryObject()).isEqualTo(new Document("email", "ann@example.com"));
        assertThat(update.getValue().getUpdateObject()).isEqualTo(new Document("$min", new Document("deactivatedAt", NOW)));
        assertThat(options.getValue().isReturnNew()).isTrue();
    }

    @Test
    void deactivate_returnsNull_whenNoMemberHasThatEmail() {
        when(mongo.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(Member.class)))
                .thenReturn(null);

        assertThat(repository.deactivate("nobody@example.com", NOW)).isNull();
    }
}
