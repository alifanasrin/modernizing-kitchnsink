package kitchen.sink.demo.repository.impl;

import kitchen.sink.demo.entity.Permission;
import kitchen.sink.demo.repository.PermissionRepositoryCustom;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class PermissionRepositoryImpl implements PermissionRepositoryCustom {

    private final MongoTemplate mongo;

    public PermissionRepositoryImpl(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Override
    public List<String> findMissing(List<String> shortcodes) {
        Query query = Query.query(Criteria.where("shortcode").in(shortcodes));
        long matched = mongo.updateMulti(query, new Update().inc("version", 1), Permission.class).getMatchedCount();
        if (matched == shortcodes.size()) {
            return Collections.EMPTY_LIST;
        }
        Set<String> found = new HashSet<>(mongo.findDistinct(query, "shortcode", Permission.class, String.class));
        return shortcodes.stream().filter(code -> !found.contains(code)).toList();

    }
}
