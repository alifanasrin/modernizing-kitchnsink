package kitchen.sink.member.controller;

import kitchen.sink.member.TestTokens;
import kitchen.sink.member.config.JwtConfig;
import kitchen.sink.member.config.JwtProperties;
import kitchen.sink.member.config.SecurityConfig;
import kitchen.sink.member.dto.response.MemberResponse;
import kitchen.sink.member.dto.response.PaginatedResponse;
import kitchen.sink.member.exception.GlobalExceptionHandler;
import kitchen.sink.member.service.MemberService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static kitchen.sink.member.TestTokens.AUDIENCE;
import static kitchen.sink.member.TestTokens.ISSUER;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Runs the real filter chain and the real decoder: only auth-service tokens for this service get through. */
@WebMvcTest(MemberController.class)
@ContextConfiguration(classes = {MemberController.class, HomeController.class, GlobalExceptionHandler.class, SecurityConfig.class,
        JwtConfig.class})
@EnableConfigurationProperties({JwtProperties.class, kitchen.sink.member.config.OAuthClientProperties.class})
@TestPropertySource(locations = "classpath:jwt-test.properties",
        properties = "app.oauth.register-url=http://localhost:8080/register")
class SecurityConfigTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean MemberService memberService;

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    @Test
    @Tag("critical")
    void everyMemberEndpoint_requiresAToken() throws Exception {
        mockMvc.perform(get("/members"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists("WWW-Authenticate"))
                .andExpect(jsonPath("$.status").value(401));
        mockMvc.perform(get("/members/me")).andExpect(status().isUnauthorized());
        verifyNoInteractions(memberService);
    }

    /** Temporary: replace with a service-client permission check (see the note on MemberController#createMember). */
    @Test
    void postMembers_isOpenUntilServiceAccountTokensExist_butReadsStayProtected() throws Exception {
        when(memberService.createMember(any()))
                .thenReturn(new MemberResponse("Ann", "Lee", "1234567890", "ann@example.com"));

        mockMvc.perform(post("/members").contentType("application/json")
                        .content("{\"email\":\"ann@example.com\",\"phoneNo\":\"1234567890\",\"firstName\":\"Ann\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/members")).andExpect(status().isUnauthorized());
    }

    @Test
    @Tag("critical")
    void aTokenWithProfileViewAny_canListMembers() throws Exception {
        when(memberService.getMembers(any())).thenReturn(new PaginatedResponse<>(
                List.of(new MemberResponse("Ann", "Lee", "1234567890", "ann@example.com")), 10, 1, 1, 1));

        mockMvc.perform(get("/members").header("Authorization",
                        bearer(TestTokens.withAccess(List.of("ADMIN"), List.of("pv"), "any"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].email").value("ann@example.com"));
    }

    @Test
    @Tag("critical")
    void home_withoutAValidTokenCookie_startsTheOAuthFlow() throws Exception {
        mockMvc.perform(get("/home")).andExpect(status().isFound()).andExpect(header().string("Location", "/oauth/login"));
        mockMvc.perform(get("/home").cookie(new jakarta.servlet.http.Cookie("access-token", TestTokens.forged())))
                .andExpect(status().isFound()).andExpect(header().string("Location", "/oauth/login"));
    }

    @Test
    @Tag("critical")
    void home_showsTheMemberListOnlyWithProfileViewAny() throws Exception {
        when(memberService.getMembers(any())).thenReturn(new PaginatedResponse<>(
                List.of(new MemberResponse("Ann", "Lee", "1234567890", "ann@example.com")), 10, 1, 1, 1));

        mockMvc.perform(get("/home").cookie(new jakarta.servlet.http.Cookie("access-token",
                        TestTokens.withAccess(List.of("ADMIN"), List.of("pv"), "any"))))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(
                        org.hamcrest.Matchers.containsString("ann@example.com")));
        verify(memberService).getMembers(any());

        mockMvc.perform(get("/home").cookie(new jakarta.servlet.http.Cookie("access-token",
                        TestTokens.withAccess(List.of("USER"), List.of("pv"), "self"))))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("<h2>Members</h2>"))));
        verify(memberService, org.mockito.Mockito.times(2)).findByEmail(any());
        verifyNoMoreInteractions(memberService);
    }

    @Test
    void home_greetsTheMemberByName_andFallsBackWhenThereIsNoMemberRecord() throws Exception {
        String token = TestTokens.withAccess(List.of("USER"), List.of("pr"), "self");
        when(memberService.findByEmail(any())).thenReturn(new MemberResponse("Ann", "Lee", "1234567890", "ann@example.com"));
        org.assertj.core.api.Assertions.assertThat(page("/home", token)).contains("You are signed in as <span>Ann Lee</span>");

        when(memberService.findByEmail(any())).thenThrow(new kitchen.sink.member.exception.MemberNotFoundException("x"));
        org.assertj.core.api.Assertions.assertThat(page("/home", token)).contains("You are signed in</h1>")
                .doesNotContain("signed in as");
    }

    private String page(String path, String token) throws Exception {
        return mockMvc.perform(get(path).cookie(new jakarta.servlet.http.Cookie("access-token", token)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void register_redirectsStraightToAuthServiceWithoutAToken() throws Exception {
        mockMvc.perform(get("/register")).andExpect(status().isFound())
                .andExpect(header().string("Location", "http://localhost:8080/register"));
    }

    @Test
    @Tag("critical")
    void home_withAValidTokenCookie_isShown_butTheApisIgnoreCookies() throws Exception {
        jakarta.servlet.http.Cookie cookie = new jakarta.servlet.http.Cookie("access-token", TestTokens.valid());
        mockMvc.perform(get("/home").cookie(cookie)).andExpect(status().isOk());
        mockMvc.perform(get("/members/me").cookie(cookie)).andExpect(status().isUnauthorized());
    }

    @Test
    @Tag("critical")
    void listingMembers_isForbidden_withoutProfileViewAny() throws Exception {
        // valid token without RBAC claims; profile:view with scope self only; any scope without profile:view
        for (String token : List.of(TestTokens.valid(),
                TestTokens.withAccess(List.of("USER"), List.of("pv"), "self"),
                TestTokens.withAccess(List.of("ADMIN"), List.of("rv", "pu"), "any"),
                TestTokens.withAccess(List.of("ADMIN"), List.of("pv"), "root"))) {
            mockMvc.perform(get("/members").header("Authorization", bearer(token)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403));
        }
        verifyNoInteractions(memberService);
    }

    @Test
    @Tag("critical")
    void me_returnsTheMemberOfTheTokenSubject_forProfileReadSelfOrAny() throws Exception {
        when(memberService.findByEmail("ann@example.com"))
                .thenReturn(new MemberResponse("Ann", "Lee", "1234567890", "ann@example.com"));

        for (String scope : List.of("self", "any")) {
            mockMvc.perform(get("/members/me").header("Authorization",
                            bearer(TestTokens.withAccess(List.of("USER"), List.of("pr"), scope))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value("ann@example.com"));
        }
    }

    @Test
    @Tag("critical")
    void me_isForbidden_withoutProfileRead() throws Exception {
        for (String token : List.of(TestTokens.valid(),
                TestTokens.withAccess(List.of("USER"), List.of("pu", "ad"), "self"))) {
            mockMvc.perform(get("/members/me").header("Authorization", bearer(token)))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(memberService);
    }

    @Test
    @Tag("critical")
    void garbageToken_isRejected() throws Exception {
        mockMvc.perform(get("/members").header("Authorization", bearer("not.a.jwt")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Tag("critical")
    void tokenSignedByAnotherKey_isRejected() throws Exception {
        mockMvc.perform(get("/members").header("Authorization", bearer(TestTokens.forged())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Tag("critical")
    void expiredToken_isRejected() throws Exception {
        String expired = TestTokens.token(ISSUER, List.of(AUDIENCE),
                Instant.now().minus(Duration.ofHours(1)), Duration.ofMinutes(15));

        mockMvc.perform(get("/members").header("Authorization", bearer(expired)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Tag("critical")
    void tokenOfAnotherIssuer_isRejected() throws Exception {
        String token = TestTokens.token("http://evil.example", List.of(AUDIENCE), Instant.now(), Duration.ofMinutes(15));

        mockMvc.perform(get("/members").header("Authorization", bearer(token)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Tag("critical")
    void tokenWhoseAudienceDoesNotNameThisService_isRejected() throws Exception {
        String token = TestTokens.token(ISSUER, List.of("auth-service"), Instant.now(), Duration.ofMinutes(15));

        mockMvc.perform(get("/members").header("Authorization", bearer(token)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Tag("critical")
    void tokenWithoutAudience_isRejected() throws Exception {
        String token = TestTokens.token(ISSUER, null, Instant.now(), Duration.ofMinutes(15));

        mockMvc.perform(get("/members").header("Authorization", bearer(token)))
                .andExpect(status().isUnauthorized());
    }
}
