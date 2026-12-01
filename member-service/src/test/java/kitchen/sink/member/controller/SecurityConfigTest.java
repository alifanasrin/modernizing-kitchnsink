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
@ContextConfiguration(classes = {MemberController.class, HomeController.class,
        kitchen.sink.member.service.impl.HomePageServiceImpl.class, GlobalExceptionHandler.class, SecurityConfig.class,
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

    @Test
    void logout_requiresTheAccessTokenCookie_inTheSecurityLayer() throws Exception {
        mockMvc.perform(post("/oauth/logout")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/oauth/logout").cookie(new jakarta.servlet.http.Cookie("refresh-token", "r")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/oauth/logout").cookie(new jakarta.servlet.http.Cookie("access-token", " ")))
                .andExpect(status().isUnauthorized());
        // with the cookie it passes security (OAuthController is not part of this slice, so no handler: 404)
        mockMvc.perform(post("/oauth/logout").cookie(new jakarta.servlet.http.Cookie("access-token", "a")))
                .andExpect(status().isNotFound());
    }

    /** Temporary: replace with a service-client permission check (see the note on MemberController#createMember). */
    @Test
    void postMembers_isOpenUntilServiceAccountTokensExist_butReadsStayProtected() throws Exception {
        when(memberService.createMember(any()))
                .thenReturn(new MemberResponse("Ann", "Lee", "1234567890", "ann@example.com", "Ann Lee"));

        mockMvc.perform(post("/members").contentType("application/json")
                        .content("{\"email\":\"ann@example.com\",\"phoneNo\":\"1234567890\",\"firstName\":\"Ann\"}"))
                .andExpect(status().isCreated());
        mockMvc.perform(get("/members")).andExpect(status().isUnauthorized());
    }

    @Test
    @Tag("critical")
    void aTokenWithProfileViewAny_canListMembers() throws Exception {
        when(memberService.findByEmail(any()))
                .thenReturn(new MemberResponse("Ann", "Lee", "1234567890", "ann@example.com", "Ann Lee"));
        when(memberService.getMembers(any())).thenReturn(new PaginatedResponse<>(
                List.of(new MemberResponse("Ann", "Lee", "1234567890", "ann@example.com", "Ann Lee")), 10, 1, 1, 1));

        mockMvc.perform(get("/members").header("Authorization",
                        bearer(TestTokens.withAccess("ADMIN", "any", "profile:view"))))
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
        when(memberService.findByEmail(any()))
                .thenReturn(new MemberResponse("Ann", "Lee", "1234567890", "ann@example.com", "Ann Lee"));
        when(memberService.getMembers(any())).thenReturn(new PaginatedResponse<>(
                List.of(new MemberResponse("Ann", "Lee", "1234567890", "ann@example.com", "Ann Lee")), 10, 1, 1, 1));

        mockMvc.perform(get("/home").cookie(new jakarta.servlet.http.Cookie("access-token",
                        TestTokens.withAccess("ADMIN", "any", "profile:view"))))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(
                        org.hamcrest.Matchers.containsString("ann@example.com")));
        verify(memberService).getMembers(any());

        mockMvc.perform(get("/home").cookie(new jakarta.servlet.http.Cookie("access-token",
                        TestTokens.withAccess("USER", "self", "profile:view"))))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("<h2>Members</h2>"))));
        verify(memberService, org.mockito.Mockito.times(2)).findByEmail(any());
        verifyNoMoreInteractions(memberService);
    }
    @Test
    void register_redirectsStraightToAuthServiceWithoutAToken() throws Exception {
        mockMvc.perform(get("/register")).andExpect(status().isFound())
                .andExpect(header().string("Location", "http://localhost:8080/register"));
    }

    @Test
    @Tag("critical")
    void home_withAValidTokenCookie_isShown_butTheApisIgnoreCookies() throws Exception {
        when(memberService.findByEmail(any()))
                .thenReturn(new MemberResponse("Ann", "Lee", "1234567890", "ann@example.com", "Ann Lee"));
        jakarta.servlet.http.Cookie cookie = new jakarta.servlet.http.Cookie("access-token", TestTokens.valid());
        mockMvc.perform(get("/home").cookie(cookie)).andExpect(status().isOk());
        mockMvc.perform(get("/members/me").cookie(cookie)).andExpect(status().isUnauthorized());
    }

    @Test
    @Tag("critical")
    void listingMembers_isForbidden_withoutProfileViewAny() throws Exception {
        // valid token without RBAC claims; profile:view with scope self only; any scope without profile:view
        for (String token : List.of(TestTokens.valid(),
                TestTokens.withAccess("USER", "self", "profile:view"),
                TestTokens.withAccess("ADMIN", "any", "role:view", "profile:update"),
                TestTokens.withAccess("ADMIN", "root", "profile:view"))) {
            mockMvc.perform(get("/members").header("Authorization", bearer(token)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403));
        }
        verifyNoInteractions(memberService);
    }

    @Test
    @Tag("critical")
    void me_returnsTheMemberOfTheTokenSubject_forProfileViewSelfOrAny() throws Exception {
        when(memberService.findByEmail("ann@example.com"))
                .thenReturn(new MemberResponse("Ann", "Lee", "1234567890", "ann@example.com", "Ann Lee"));

        for (String scope : List.of("self", "any")) {
            mockMvc.perform(get("/members/me").header("Authorization",
                            bearer(TestTokens.withAccess("USER", scope, "profile:view"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value("ann@example.com"));
        }
    }

    @Test
    @Tag("critical")
    void me_isForbidden_withoutProfileView() throws Exception {
        for (String token : List.of(TestTokens.valid(),
                TestTokens.withAccess("USER", "self", "profile:update", "account:deactivate"))) {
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
