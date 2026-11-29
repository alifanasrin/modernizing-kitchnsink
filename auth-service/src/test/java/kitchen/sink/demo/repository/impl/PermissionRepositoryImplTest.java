package kitchen.sink.demo.repository.impl;

import com.mongodb.client.result.UpdateResult;
import kitchen.sink.demo.entity.Permission;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PermissionRepositoryImplTest {

    @Mock MongoTemplate mongo;
    PermissionRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        repository = new PermissionRepositoryImpl(mongo);
    }

    private void matched(long count) {
        when(mongo.updateMulti(any(Query.class), any(Update.class), eq(Permission.class)))
                .thenReturn(UpdateResult.acknowledged(count, count, null));
    }

    @Test
    @Tag("critical")
    void findMissing_returnsNothing_andDoesNotReadAgain_whenEveryCodeExists() {
        matched(2);

        List<String> missing = repository.findMissing(List.of("pv", "pr"));

        assertThat(missing).isEmpty();
        verify(mongo, never()).findDistinct(any(Query.class), any(String.class), eq(Permission.class), eq(String.class));
    }

    @Test
    @Tag("critical")
    void findMissing_bumpsTheVersionOfTheNamedPermissions_soAConcurrentChangeConflicts() {
        matched(2);

        repository.findMissing(List.of("pv", "pr"));

        ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<Update> update = ArgumentCaptor.forClass(Update.class);
        verify(mongo).updateMulti(query.capture(), update.capture(), eq(Permission.class));
        assertThat(query.getValue().getQueryObject().toJson()).contains("shortcode", "$in", "pv", "pr");
        assertThat(update.getValue().getUpdateObject()).isEqualTo(new Document("$inc", new Document("version", 1)));
    }

    @Test
    @Tag("critical")
    void findMissing_listsEveryUnknownCode_inTheOrderSent() {
        matched(1);
        when(mongo.findDistinct(any(Query.class), eq("shortcode"), eq(Permission.class), eq(String.class)))
                .thenReturn(List.of("pv"));

        List<String> missing = repository.findMissing(List.of("zz", "pv", "yy"));

        assertThat(missing).containsExactly("zz", "yy");
    }

    @Test
    void findMissing_listsAllCodes_whenNoneExists() {
        matched(0);
        when(mongo.findDistinct(any(Query.class), eq("shortcode"), eq(Permission.class), eq(String.class)))
                .thenReturn(List.of());

        assertThat(repository.findMissing(List.of("zz", "yy"))).containsExactly("zz", "yy");
    }

    @Test
    void findMissing_reportsNothingMissing_whenARepeatedCodeExists() {
        // two codes sent but one match: the fallback read shows the repeat is not an unknown code
        matched(1);
        when(mongo.findDistinct(any(Query.class), eq("shortcode"), eq(Permission.class), eq(String.class)))
                .thenReturn(List.of("pv"));

        assertThat(repository.findMissing(List.of("pv", "pv"))).isEmpty();
    }
}
