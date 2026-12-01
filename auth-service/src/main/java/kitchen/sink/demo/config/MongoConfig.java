package kitchen.sink.demo.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mongodb.observability.ObservabilitySettings;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.data.mongodb.core.convert.DefaultMongoTypeMapper;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;

/**
 * All MongoDB wiring in one place: tracing, the document mapping, and transactions.
 * This class injects nothing itself (only its bean methods take parameters), so the MongoClient can still be built
 * from the customizers below without a circular dependency.
 */
@Configuration
public class MongoConfig {

    private static final Logger log = LoggerFactory.getLogger(MongoConfig.class);

    /** Stops Mongo documents from storing the _class type field. */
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
        log.info("mongo transactions enabled (client-default concerns, no commit time limit)");
        return new MongoTransactionManager(databaseFactory);
    }
}
