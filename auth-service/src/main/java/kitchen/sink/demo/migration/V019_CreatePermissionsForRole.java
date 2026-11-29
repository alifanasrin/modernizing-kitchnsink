package kitchen.sink.demo.migration;

import io.mongock.api.annotations.ChangeUnit;
import io.mongock.api.annotations.Execution;
import io.mongock.api.annotations.RollbackExecution;
import kitchen.sink.demo.entity.Permission;
import org.bson.Document;
import org.bson.types.ObjectId;
import kitchen.sink.demo.security.PermissionDefinition;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/**
 * Makes sure every permission group exists (name, shortcode and description come from {@link PermissionDefinition})
 * and adds all of them to the {@code permissionIds} of the role {@value #ROLE_ID}. Permissions that exist already (for
 * example from V017) are left as they are, so the migration is safe on a database that has them.
 */
@ChangeUnit(id = "create-permissions-for-role", order = "019", author = "demo", transactional = false)
public class V019_CreatePermissionsForRole {

    static final String ROLE_ID = "6b0acaa2a857ff83faf482d1";

    @Execution
    public void execute(MongoTemplate mongoTemplate) {
        Instant now = Instant.now();
        for (PermissionDefinition definition : PermissionDefinition.values()) {
            mongoTemplate.upsert(byName(definition),
                    new Update().setOnInsert("shortcode", definition.shortcode())
                            .setOnInsert("description", definition.description())
                            .setOnInsert("createdAt", now).setOnInsert("updatedAt", now),
                    Permission.class);
        }
        mongoTemplate.getCollection("role").updateOne(roleFilter(),
                new Document("$addToSet", new Document("permissionIds", new Document("$each", permissionIds(mongoTemplate))))
                        .append("$set", new Document("updatedAt", java.util.Date.from(now))));
    }

    /** Removes these permissions from the role; the permission documents stay (they may predate this migration). */
    @RollbackExecution
    public void rollback(MongoTemplate mongoTemplate) {
        mongoTemplate.getCollection("role").updateOne(roleFilter(),
                new Document("$pullAll", new Document("permissionIds", permissionIds(mongoTemplate))));
    }

    /** The permission ids as ObjectId: this migration predates roles holding shortcodes (see V021). */
    private static List<ObjectId> permissionIds(MongoTemplate mongoTemplate) {
        return permissions(mongoTemplate).stream().map(p -> new ObjectId(p.getId())).toList();
    }

    private static List<Permission> permissions(MongoTemplate mongoTemplate) {
        List<String> names = Arrays.stream(PermissionDefinition.values()).map(PermissionDefinition::permission).toList();
        return mongoTemplate.find(new Query(Criteria.where("name").in(names)), Permission.class);
    }

    private static Query byName(PermissionDefinition definition) {
        return new Query(Criteria.where("name").is(definition.permission()));
    }

    private static Document roleFilter() {
        return new Document("_id", new ObjectId(ROLE_ID));
    }
}
