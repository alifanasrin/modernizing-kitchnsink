package kitchen.sink.demo.service;

import kitchen.sink.demo.dto.response.RoleResponse;

import java.util.List;

public interface RolePermissionService {

    public RoleResponse replace(String roleName, List<String> permissionGroups) ;
}
