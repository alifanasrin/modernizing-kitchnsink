package kitchen.sink.demo.dto.request;

import jakarta.validation.constraints.NotBlank;

/** Body to attach a member to a role; the role is checked by the service, which answers "invalid role". */
public record AttachRoleRequest(@NotBlank(message = "role must be sent to assign to a user") String role) {}
