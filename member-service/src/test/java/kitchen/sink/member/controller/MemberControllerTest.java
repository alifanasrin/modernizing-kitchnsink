package kitchen.sink.member.controller;

import kitchen.sink.member.dto.request.CreateMemberRequest;
import kitchen.sink.member.dto.request.MemberRequest;
import kitchen.sink.member.dto.response.MemberResponse;
import kitchen.sink.member.dto.response.PaginatedResponse;
import kitchen.sink.member.exception.MemberAlreadyExistsException;
import kitchen.sink.member.exception.GlobalExceptionHandler;
import kitchen.sink.member.exception.MemberNotFoundException;
import kitchen.sink.member.service.MemberService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import kitchen.sink.member.entity.Member;


import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MemberController.class)
@AutoConfigureMockMvc(addFilters = false) // security rules are covered in SecurityConfigTest
@ContextConfiguration(classes = {MemberController.class, GlobalExceptionHandler.class})
class MemberControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    MemberService memberService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    /** Filters are off in this test, so the caller the controller sees ({@code @AuthenticationPrincipal}) is set here. */
    private static void signedInAs(String email) {
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "RS256").subject(email).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @Test
    void shouldReturn200WithPagedMembers_whenParamsAreProvided() throws Exception {
        when(memberService.getMembers(new MemberRequest(2, 5))).thenReturn(
                new PaginatedResponse<>(
                        List.of(new MemberResponse("Ann", "Lee", "1234567890", "ann@example.com", "Ann Lee")), 5, 2, 11, 3));

        mockMvc.perform(get("/members").param("pageNo", "2").param("pageSize", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].firstName").value("Ann"))
                .andExpect(jsonPath("$.data[0].lastName").value("Lee"))
                .andExpect(jsonPath("$.data[0].phoneNo").value("1234567890"))
                .andExpect(jsonPath("$.data[0].email").value("ann@example.com"))
                .andExpect(jsonPath("$.pageNo").value(2))
                .andExpect(jsonPath("$.pageSize").value(5))
                .andExpect(jsonPath("$.lastPage").value(3))
                .andExpect(jsonPath("$.totalRecords").value(11))
                .andExpect(jsonPath("$.totalPages").value(3));
    }

    @Test
    void shouldDefaultToFirstPageOfTen_whenParamsAreMissing() throws Exception {
        when(memberService.getMembers(new MemberRequest(1, 10))).thenReturn(
                new PaginatedResponse<>(List.of(), 10, 1, 0, 0));

        mockMvc.perform(get("/members"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pageNo").value(1))
                .andExpect(jsonPath("$.pageSize").value(10));

        verify(memberService).getMembers(new MemberRequest(1, 10));
    }

    @ParameterizedTest(name = "pageNo={0}, pageSize={1}")
    @CsvSource({
            "0, 10",
            "-1, 10",
            "1, 0",
            "1, -5",
            "1, 51"
    })
    void shouldReturn400AndSkipService_whenPagingParamIsBelowOne(String pageNo, String pageSize) throws Exception {
        mockMvc.perform(get("/members").param("pageNo", pageNo).param("pageSize", pageSize))
                .andExpect(status().isBadRequest());

        verify(memberService, never()).getMembers(any());
    }

    @Test
    void shouldReturn400_whenPagingParamIsNotANumber() throws Exception {
        mockMvc.perform(get("/members").param("pageNo", "abc"))
                .andExpect(status().isBadRequest());

        verify(memberService, never()).getMembers(any());
    }

    @Test
    @Tag("critical")
    void me_returnsTheMemberWhoseEmailIsTheTokenSubject() throws Exception {
        when(memberService.findByEmail("ann@example.com"))
                .thenReturn(new MemberResponse("Ann", "Lee", "1234567890", "ann@example.com", "Ann Lee"));

        signedInAs("ann@example.com");

        mockMvc.perform(get("/members/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Ann"))
                .andExpect(jsonPath("$.lastName").value("Lee"))
                .andExpect(jsonPath("$.phoneNo").value("1234567890"))
                .andExpect(jsonPath("$.email").value("ann@example.com"));
    }

    @Test
    @Tag("critical")
    void me_returns404_whenTheTokenSubjectHasNoMember() throws Exception {
        when(memberService.findByEmail("test1@example.com"))
                .thenThrow(new MemberNotFoundException("Member not found"));

        signedInAs("test1@example.com");

        mockMvc.perform(get("/members/me"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Member not found"));
    }

    private static final String NEW_MEMBER =
            "{\"email\":\"Ann@Example.com\",\"phoneNo\":\"1234567890\",\"firstName\":\"Ann\",\"lastName\":\"Lee\"}";

    @Test
    @Tag("critical")
    void shouldReturn201AndPassRequestToService_whenRequestIsValid() throws Exception {
        CreateMemberRequest request = new CreateMemberRequest("Ann@Example.com", "1234567890", "Ann", "Lee");
        when(memberService.createMember(request))
                .thenReturn(new MemberResponse("Ann", "Lee", "1234567890", "ann@example.com", "Ann Lee"));

        mockMvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON).content(NEW_MEMBER))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("ann@example.com"))
                .andExpect(jsonPath("$.firstName").value("Ann"));

        verify(memberService).createMember(request);
    }

    @Test
    @Tag("critical")
    void shouldReturn409_whenMemberAlreadyExists() throws Exception {
        when(memberService.createMember(any(CreateMemberRequest.class)))
                .thenThrow(new MemberAlreadyExistsException("Member already exists"));

        mockMvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON).content(NEW_MEMBER))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void shouldReturn400AndSkipService_whenCreateRequestIsInvalid() throws Exception {
        mockMvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nope\",\"phoneNo\":\"12\",\"firstName\":\"\"}"))
                .andExpect(status().isBadRequest());

        verify(memberService, never()).createMember(any());
    }
}
