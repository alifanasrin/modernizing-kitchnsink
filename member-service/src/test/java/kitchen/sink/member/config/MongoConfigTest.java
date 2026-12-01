package kitchen.sink.member.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;

class MongoConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(MongoConfig.class)
            .withBean(MongoDatabaseFactory.class, () -> Mockito.mock(MongoDatabaseFactory.class));

    @Test
    @DisplayName("the transaction manager exists by default, for production replica sets")
    void transactionManagerIsCreatedByDefault() {
        runner.run(ctx -> assertThat(ctx).hasSingleBean(MongoTransactionManager.class));
    }

    @Test
    @DisplayName("it can be switched off for a standalone local MongoDB")
    void transactionManagerCanBeSwitchedOff() {
        runner.withPropertyValues("app.mongo.transactions.enabled=false")
                .run(ctx -> assertThat(ctx).doesNotHaveBean(MongoTransactionManager.class));
    }
}
