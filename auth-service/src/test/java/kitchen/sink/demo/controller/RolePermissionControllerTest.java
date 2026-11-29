package kitchen.sink.demo.controller;

import kitchen.sink.demo.dto.response.RoleRequestErrors;
import kitchen.sink.demo.dto.response.RoleResponse;
import kitchen.sink.demo.exception.GlobalExceptionHandler;
import kitchen.sink.demo.exception.InvalidRoleRequestException;
import kitchen.sink.demo.service.impl.RolePermissionService;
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

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RolePermissionController.class)
@AutoConfigureMockMvc(addFilters = false) // security rules are covered in SecurityConfigTest
@ContextConfiguration(classes = {RolePermissionController.class, GlobalExceptionHandler.class})
class RolePermissionControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean RolePermissionService service;

    @Test
    @Tag("critical")
    void replace_returns200WithTheRoleAndItsGroups() throws Exception {
        when(service.replace("EDITOR", List.of("pv", "pr")))
                .thenReturn(new RoleResponse("EDITOR", List.of("profile:read", "profile:view"), "self"));

        mockMvc.perform(put("/roles/EDITOR/permission-codes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permissionGroups\":[\"pv\",\"pr\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("EDITOR"))
                .andExpect(jsonPath("$.permissions[1]").value("profile:view"));
    }

    @Test
    @Tag("critical")
    void replace_returns400WithEachProblemInTheErrorsObject_whenTheServiceRefuses() throws Exception {
        when(service.replace("GHOST", List.of("zz"))).thenThrow(new InvalidRoleRequestException(
                new RoleRequestErrors().invalidRole("GHOST").invalidPermissionCodes(List.of("zz"))));

        mockMvc.perform(put("/roles/GHOST/permission-codes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permissionGroups\":[\"zz\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid role request"))
                .andExpect(jsonPath("$.errors.invalidRole").value("GHOST"))
                .andExpect(jsonPath("$.errors.invalidPermissionCodes[0]").value("zz"));
    }

    @Test
    void replace_returns400_whenTheBodyIsMissing() throws Exception {
        mockMvc.perform(put("/roles/EDITOR/permission-codes").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }
}
