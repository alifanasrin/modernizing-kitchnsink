package kitchen.sink.demo.repository;

import kitchen.sink.demo.entity.Permission;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface PermissionRepository extends MongoRepository<Permission, String>, PermissionRepositoryCustom {

    List<Permission> findByNameIn(Collection<String> names);

    List<Permission> findByShortcodeIn(Collection<String> shortcodes);
}
