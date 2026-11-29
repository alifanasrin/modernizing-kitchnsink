package kitchen.sink.demo.repository;

import kitchen.sink.demo.entity.Role;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface RoleRepository extends MongoRepository<Role, String>, RoleRepositoryCustom {

    List<Role> findByNameIn(Collection<String> names);

    boolean existsByName(String name);

    Optional<Role> findByName(String name);
}
