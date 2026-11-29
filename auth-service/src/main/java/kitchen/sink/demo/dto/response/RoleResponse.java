package kitchen.sink.demo.dto.response;

import java.util.List;

/** A role as shown to clients: its permission groups as shortcodes and its scope. */
public record RoleResponse( String name, List<String> permissionCodes, String scope) {}
