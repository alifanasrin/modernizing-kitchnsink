package kitchen.sink.demo.controller;

import kitchen.sink.demo.dto.response.MemberRolesResponse;
import kitchen.sink.demo.dto.response.RoleRequestErrors;
import kitchen.sink.demo.exception.GlobalExceptionHandler;
import kitchen.sink.demo.exception.InvalidRoleRequestException;
import kitchen.sink.demo.exception.NotFoundException;
import kitchen.sink.demo.service.MemberRoleService;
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

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MemberRoleController.class)
@AutoConfigureMockMvc(addFilters = false) // security rules are covered in SecurityConfigTest
@ContextConfiguration(classes = {MemberRoleController.class, GlobalExceptionHandler.class})
class MemberRoleControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean MemberRoleService service;

    @Test
    @Tag("critical")
    void attach_returns200WithTheRoles() throws Exception {
        when(service.attach("ann@example.com", "EDITOR"))
                .thenReturn(new MemberRolesResponse("ann@example.com", List.of("USER", "EDITOR")));

        mockMvc.perform(post("/members/{email}/roles", "ann@example.com")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"EDITOR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ann@example.com"))
                .andExpect(jsonPath("$.roles[1]").value("EDITOR"));
    }

    @Test
    @Tag("critical")
    void attach_returns400InvalidRole_whenTheRoleDoesNotExist() throws Exception {
        when(service.attach("ann@example.com", "GHOST"))
                .thenThrow(new InvalidRoleRequestException(new RoleRequestErrors().invalidRole("GHOST")));

        mockMvc.perform(post("/members/{email}/roles", "ann@example.com")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"GHOST\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid role request"))
                .andExpect(jsonPath("$.errors.invalidRole").value("GHOST"));
    }

    @Test
    void attach_returns404_whenThereIsNoSuchMember() throws Exception {
        when(service.attach(any(), any())).thenThrow(new NotFoundException("Member not found"));

        mockMvc.perform(post("/members/{email}/roles", "nobody@example.com")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"EDITOR\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Member not found"));
    }

    @Test
    void attach_returns400_whenThePathIsNotAnEmailOrTheBodyIsMissing() throws Exception {
        mockMvc.perform(post("/members/{email}/roles", "not-an-email")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"EDITOR\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/members/{email}/roles", "ann@example.com").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());

        verify(service, never()).attach(any(), any());
    }

    @Test
    @Tag("critical")
    void assign_returns200WithAllTheRolesOfTheMember() throws Exception {
        when(service.assign("ann@example.com", List.of("EDITOR", "ADMIN")))
                .thenReturn(new MemberRolesResponse("ann@example.com", List.of("ADMIN", "EDITOR")));

        mockMvc.perform(post("/members/{email}/roles/assign", "ann@example.com")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"roles\":[\"EDITOR\",\"ADMIN\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ann@example.com"))
                .andExpect(jsonPath("$.roles[0]").value("ADMIN"))
                .andExpect(jsonPath("$.roles[1]").value("EDITOR"));
    }

    @Test
    @Tag("critical")
    void assign_returns400WithTheUnknownRolesInTheErrorsObject() throws Exception {
        when(service.assign("ann@example.com", List.of("GHOST", "NOPE")))
                .thenThrow(new InvalidRoleRequestException(new RoleRequestErrors().invalidRoles(List.of("GHOST", "NOPE"))));

        mockMvc.perform(post("/members/{email}/roles/assign", "ann@example.com")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"roles\":[\"GHOST\",\"NOPE\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid role request"))
                .andExpect(jsonPath("$.errors.invalidRoles[0]").value("GHOST"))
                .andExpect(jsonPath("$.errors.invalidRoles[1]").value("NOPE"))
                .andExpect(jsonPath("$.errors.invalidRole").doesNotExist());
    }

    @Test
    void assign_returns404_whenThereIsNoSuchMember() throws Exception {
        when(service.assign(any(), any())).thenThrow(new NotFoundException("Member not found"));

        mockMvc.perform(post("/members/{email}/roles/assign", "nobody@example.com")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"roles\":[\"EDITOR\"]}"))
                .andExpect(status().isNotFound());
    }
}
