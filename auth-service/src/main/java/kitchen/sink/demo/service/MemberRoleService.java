package kitchen.sink.demo.service;

import kitchen.sink.demo.dto.response.MemberRolesResponse;

import java.util.List;

public interface MemberRoleService {

    /**
     * Replaces all the roles of the member with the roles of the list: roles outside the list are removed, the listed
     * ones are added (a role the member has already stays). Nothing is changed if any name is unknown: 400 with
     * {@code errors.invalidRoles} listing all of them. 404 if there is no such member. The caller passes a non-null
     * list of unique names (the controller does); an empty list leaves the member with no role.
     */
    MemberRolesResponse assign(String email, List<String> roleNames);
}
