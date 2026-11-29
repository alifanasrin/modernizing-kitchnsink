package kitchen.sink.demo.migration;

import io.mongock.api.annotations.ChangeUnit;
import io.mongock.api.annotations.Execution;
import io.mongock.api.annotations.RollbackExecution;
import kitchen.sink.demo.entity.Permission;
import kitchen.sink.demo.security.PermissionDefinition;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;

import java.time.Instant;

/** RBAC: the {@code permissions} collection with its unique indexes and the seeded permission groups. */
@ChangeUnit(id = "create-rbac", order = "017", author = "demo", transactional = false)
public class V017_CreateRbac {

    private static final String PERMISSIONS = "permissions";
    private static final String PERMISSION_NAME_INDEX = "uk_permissions_name";
    private static final String PERMISSION_SHORTCODE_INDEX = "uk_permissions_shortcode";

    @Execution
    public void execute(MongoTemplate mongoTemplate) {
        mongoTemplate.indexOps(PERMISSIONS).createIndex(
                new Index().on("name", Sort.Direction.ASC).unique().named(PERMISSION_NAME_INDEX));
        mongoTemplate.indexOps(PERMISSIONS).createIndex(
                new Index().on("shortcode", Sort.Direction.ASC).unique().named(PERMISSION_SHORTCODE_INDEX));

        Instant now = Instant.now();
        for (PermissionDefinition p : PermissionDefinition.values()) {
            mongoTemplate.insert(new Permission(null, p.permission(), p.shortcode(), p.description(), now, now), PERMISSIONS);
        }
    }

    @RollbackExecution
    public void rollback(MongoTemplate mongoTemplate) {
        mongoTemplate.dropCollection(PERMISSIONS);
    }
}
