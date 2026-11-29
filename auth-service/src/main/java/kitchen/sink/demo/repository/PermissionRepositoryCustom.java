package kitchen.sink.demo.repository;

import java.util.List;
import java.util.Set;

/** Operations on permissions that need MongoDB specifics. */
public interface PermissionRepositoryCustom {

    /**
     * Checks that every shortcode names an existing permission and writes those permission documents ({@code version}
     * is incremented) in one update. Inside a transaction the write conflicts with a concurrent change or delete of the
     * same permission, so a code cannot be removed between this check and the caller's own write.
     *
     * @return the codes that do not exist, in the order sent (empty when all exist)
     */
    List<String> findMissing(List<String> shortcodes);
}
