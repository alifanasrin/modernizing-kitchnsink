package kitchen.sink.demo.controller;

import jakarta.validation.constraints.Email;
import kitchen.sink.demo.dto.request.AssignRolesRequest;
import kitchen.sink.demo.dto.request.AttachRoleRequest;
import kitchen.sink.demo.dto.response.MemberRolesResponse;
import kitchen.sink.demo.service.MemberRoleService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Attaches members to roles. Needs the {@code role:update} permission group (rule in SecurityConfig). */
@RestController
@RequestMapping("/members/{email}/roles")
public class MemberRoleController {

    private final MemberRoleService memberRoleService;

    public MemberRoleController(MemberRoleService memberRoleService) {
        this.memberRoleService = memberRoleService;
    }

    @PostMapping
    MemberRolesResponse attach(@PathVariable @Email String email, @RequestBody AttachRoleRequest request) {
        return memberRoleService.attach(email, request.role());
    }

    /** Replaces all roles of the member with the list: {@code POST /members/{email}/roles/assign}. */
    @PostMapping("/assign")
    MemberRolesResponse assign(@PathVariable @Email String email, @RequestBody AssignRolesRequest request) {
        return memberRoleService.assign(email, request.roles());
    }

    //todo:: how to detach a user's role?
}
