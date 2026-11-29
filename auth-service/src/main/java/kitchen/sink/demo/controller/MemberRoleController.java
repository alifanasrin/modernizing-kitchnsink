package kitchen.sink.demo.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import kitchen.sink.demo.dto.request.AssignRolesRequest;
import kitchen.sink.demo.dto.response.MemberRolesResponse;
import kitchen.sink.demo.service.MemberRoleService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Assigns roles to members. Needs the {@code role:update} permission group (rule in SecurityConfig). */
@RestController
@RequestMapping("/members/{email}/roles")
public class MemberRoleController {

    private final MemberRoleService memberRoleService;

    public MemberRoleController(MemberRoleService memberRoleService) {
        this.memberRoleService = memberRoleService;
    }

    /** Replaces all roles of the member with the list: {@code POST /members/{email}/roles/assign}. */
    @PostMapping("/assign")
    ResponseEntity<MemberRolesResponse> assign(@PathVariable @Email String email, @Valid @RequestBody AssignRolesRequest request) {
        return  ResponseEntity.ok(memberRoleService.assign(email, request.roles().stream().distinct().toList()));
    }

    //todo:: how to detach a user's role?
}
