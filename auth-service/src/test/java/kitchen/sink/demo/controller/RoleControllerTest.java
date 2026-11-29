package kitchen.sink.demo.controller;

import kitchen.sink.demo.dto.request.RoleRequest;
import kitchen.sink.demo.dto.response.RoleRequestErrors;
import kitchen.sink.demo.dto.response.RoleResponse;
import kitchen.sink.demo.exception.ConflictException;
import kitchen.sink.demo.exception.GlobalExceptionHandler;
import kitchen.sink.demo.exception.InvalidRoleRequestException;
import kitchen.sink.demo.service.RoleService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RoleController.class)
@AutoConfigureMockMvc(addFilters = false) // security rules are covered in SecurityConfigTest
@ContextConfiguration(classes = {RoleController.class, GlobalExceptionHandler.class})
class RoleControllerTest {

    private static final String BODY = "{\"name\":\"Editor\",\"permissionCodes\":[\"pv\"],\"scope\":\"SELF\"}";

    @Autowired MockMvc mockMvc;
    @MockitoBean RoleService roleService;

    @Test
    @Tag("critical")
    void create_returns201WithTheRoleDto() throws Exception {
        when(roleService.create(new RoleRequest("Editor", List.of("pv"), kitchen.sink.demo.enumeration.Scope.SELF)))
                .thenReturn(new RoleResponse("Editor", List.of("profile:view"), "self"));

        mockMvc.perform(post("/roles").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Editor"))
                .andExpect(jsonPath("$.permissions[0]").value("profile:view"))
                .andExpect(jsonPath("$.scope").value("self"));
    }

    @Test
    @Tag("critical")
    void create_returns400WithEachProblemInTheErrorsObject_whenServiceRefuses() throws Exception {
        when(roleService.create(any())).thenThrow(new InvalidRoleRequestException(
                new RoleRequestErrors().invalidPermissionCodes(List.of("zz", "yy"))));

        mockMvc.perform(post("/roles").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid role request"))
                .andExpect(jsonPath("$.errors.invalidPermissionCodes[0]").value("zz"))
                .andExpect(jsonPath("$.errors.invalidPermissionCodes[1]").value("yy"))
                .andExpect(jsonPath("$.errors.invalidRole").doesNotExist());
    }

    @Test
    void create_returns409_whenTheNameIsTaken() throws Exception {
        when(roleService.create(any())).thenThrow(new ConflictException("Role already exists"));

        mockMvc.perform(post("/roles").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Role already exists"));
    }

    @Test
    void create_returns400_whenTheBodyIsMissing() throws Exception {
        mockMvc.perform(post("/roles").contentType(MediaType.APPLICATION_JSON)).andExpect(status().isBadRequest());

        verify(roleService, never()).create(any());
    }

    @Test
    @Tag("critical")
    void delete_returns204() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/roles/{name}", "Editor"))
                .andExpect(status().isNoContent());

        verify(roleService).delete("Editor");
    }

    @Test
    @Tag("critical")
    void delete_returns409_whenMembersAreAssigned() throws Exception {
        org.mockito.Mockito.doThrow(new ConflictException("Role is assigned to members")).when(roleService).delete("Editor");

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/roles/{name}", "Editor"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Role is assigned to members"));
    }

    @Test
    void delete_returns404_whenThereIsNoSuchRole() throws Exception {
        org.mockito.Mockito.doThrow(new kitchen.sink.demo.exception.NotFoundException("Role not found"))
                .when(roleService).delete("Ghost");

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/roles/{name}", "Ghost"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Role not found"));
    }
}
