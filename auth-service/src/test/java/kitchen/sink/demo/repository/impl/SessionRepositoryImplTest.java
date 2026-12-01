package kitchen.sink.demo.repository.impl;

import kitchen.sink.demo.entity.Session;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Mock-based, so it runs in the default build; the real-MongoDB behavior is in the integration SessionRepositoryTest. */
@ExtendWith(MockitoExtension.class)
class SessionRepositoryImplTest {

    static final Instant NOW = Instant.parse("2026-11-03T10:00:00Z");

    @Mock MongoTemplate mongo;
    SessionRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        repository = new SessionRepositoryImpl(mongo);
    }

    @Test
    @Tag("critical")
    void rotateRefreshToken_matchesOnTheOldHashAndTheClient_swapsTheHash_andReturnsTheNewSession() {
        Session rotated = new Session("ABCD2345", "web", "hash-2", NOW, NOW.plusSeconds(3600), "1.1.1.1");
        when(mongo.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(Session.class)))
                .thenReturn(rotated);

        Optional<Session> result = repository.rotateRefreshToken("web", "hash-1", "hash-2", NOW);

        assertThat(result).containsSame(rotated);
        ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<Update> update = ArgumentCaptor.forClass(Update.class);
        ArgumentCaptor<FindAndModifyOptions> options = ArgumentCaptor.forClass(FindAndModifyOptions.class);
        verify(mongo).findAndModify(query.capture(), update.capture(), options.capture(), eq(Session.class));
        assertThat(query.getValue().getQueryObject())
                .isEqualTo(new Document("refreshTokenHash", "hash-1").append("clientId", "web"));
        assertThat(update.getValue().getUpdateObject().get("$set"))
                .isEqualTo(new Document("refreshTokenHash", "hash-2").append("lastUsedAt", NOW));
        assertThat(options.getValue().isReturnNew()).isTrue();
    }

    @Test
    @Tag("critical")
    void rotateRefreshToken_returnsEmpty_whenNoSessionMatches() {
        when(mongo.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(Session.class)))
                .thenReturn(null);

        assertThat(repository.rotateRefreshToken("web", "stale", "hash-2", NOW)).isEmpty();
    }
}
