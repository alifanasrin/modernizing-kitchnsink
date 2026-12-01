package kitchen.sink.member.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.data.mongodb.core.convert.DefaultMongoTypeMapper;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;

/** MongoDB wiring: transactions, so that {@code @Transactional} (including {@code readOnly = true}) takes effect. */
@Configuration
public class MongoConfig {

    private static final Logger log = LoggerFactory.getLogger(MongoConfig.class);

    /**
     * Turns on {@code @Transactional} for MongoDB, with no commit time limit; read and write concern come from the client defaults
     * (or the connection string).
     * MongoDB only supports multi-document transactions on a replica set (or sharded cluster), so production must
     * run one. A standalone server (typical for local development) rejects every transaction: set
     * {@code MONGO_TRANSACTIONS_ENABLED=false} there and {@code @Transactional} is then ignored.
     */
    @Bean
    @ConditionalOnProperty(name = "app.mongo.transactions.enabled", havingValue = "true", matchIfMissing = true)
    MongoTransactionManager transactionManager(MongoDatabaseFactory databaseFactory) {
        log.info("mongo transactions enabled");
        return new MongoTransactionManager(databaseFactory);
    }

    @Bean
    static BeanPostProcessor removeClassFieldPostProcessor() {
        return new BeanPostProcessor() {
            /** Sets a type mapper without _class on the Mongo converter bean. */
            @Override
            public Object postProcessBeforeInitialization(Object bean, String beanName) {
                if (bean instanceof MappingMongoConverter converter) {
                    converter.setTypeMapper(new DefaultMongoTypeMapper(null));
                }
                return bean;
            }
        };
    }
}
