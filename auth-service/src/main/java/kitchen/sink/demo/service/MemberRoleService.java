package kitchen.sink.demo.service;

import kitchen.sink.demo.dto.response.MemberRolesResponse;

import java.util.List;

public interface MemberRoleService {

    /**
     * Attaches the member to the role (a role the member already has is left as it is). 400 {@code invalid role}
     * if the role does not exist, 404 if there is no such member.
     */
    MemberRolesResponse attach(String email, String roleName);

    /**
     * Replaces all the roles of the member with the roles of the list: roles outside the list are removed, the listed
     * ones are added (a role the member has already stays). Nothing is changed if any name is unknown: 400 with
     * {@code errors.invalidRoles} listing all of them. 404 if there is no such member. An empty or missing list
     * leaves the member with no role.
     */
    MemberRolesResponse assign(String email, List<String> roleNames);
}
