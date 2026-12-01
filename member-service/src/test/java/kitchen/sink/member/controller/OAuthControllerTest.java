package kitchen.sink.member.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.util.List;
import kitchen.sink.member.dto.response.TokenResponse;
import kitchen.sink.member.exception.OAuthClientException;
import kitchen.sink.member.service.OAuthClientService;
import kitchen.sink.member.service.OAuthClientService.Authorization;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class OAuthControllerTest {

    @Mock
    OAuthClientService oauth;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new OAuthController(oauth)).build();
    }

    private static List<String> cookies(MvcResult result) {
        return result.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
    }

    private static String cookie(MvcResult result, String name) {
        return cookies(result).stream().filter(c -> c.startsWith(name + "=")).findFirst().orElseThrow();
    }

    // ---- /oauth/login

    @Test
    void login_redirectsToTheHostedLoginPage_andKeepsVerifierAndStateInShortLivedCookies() throws Exception {
        when(oauth.start()).thenReturn(new Authorization("http://auth/login?request_id=r1", "r1", "ver", "st"));

        MvcResult result = mockMvc.perform(get("/oauth/login"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "http://auth/login?request_id=r1"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andReturn();

        assertThat(cookie(result, "oauth-verifier")).contains("oauth-verifier=ver", "Path=/oauth", "Max-Age=600",
                "HttpOnly", "SameSite=Lax");
        assertThat(cookie(result, "oauth-state")).contains("oauth-state=st", "Path=/oauth", "Max-Age=600",
                "HttpOnly", "SameSite=Lax");
    }

    @Test
    void login_whenTheFlowCannotStart_redirectsHomeWithTheReason_andClearsTheFlowCookies() throws Exception {
        when(oauth.start()).thenThrow(new OAuthClientException("unreachable", "down"));

        MvcResult result = mockMvc.perform(get("/oauth/login"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "/?error=unreachable"))
                .andReturn();

        assertThat(cookie(result, "oauth-verifier")).contains("Max-Age=0");
        assertThat(cookie(result, "oauth-state")).contains("Max-Age=0");
    }

    @Test
    void login_marksTheCookiesSecure_onlyOverHttps() throws Exception {
        when(oauth.start()).thenReturn(new Authorization("http://auth/login", "r1", "ver", "st"));

        MvcResult http = mockMvc.perform(get("/oauth/login")).andReturn();
        MvcResult https = mockMvc.perform(get("/oauth/login").secure(true)).andReturn();

        assertThat(cookie(http, "oauth-state")).doesNotContain("Secure");
        assertThat(cookie(https, "oauth-state")).contains("Secure");
    }

    // ---- /oauth/callback

    @Test
    void callback_swapsTheCodeForTokens_setsTheTokenCookies_andEndsTheFlow() throws Exception {
        when(oauth.exchange("code1", "ver")).thenReturn(new TokenResponse("access", "Bearer", 900, "refresh", "s1"));

        MvcResult result = mockMvc.perform(get("/oauth/callback").param("code", "code1").param("state", "st")
                        .cookie(new Cookie("oauth-verifier", "ver"), new Cookie("oauth-state", "st")))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "/home"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andReturn();

        assertThat(cookie(result, "access-token")).contains("access-token=access", "Path=/", "Max-Age=900",
                "HttpOnly", "SameSite=Lax");
        assertThat(cookie(result, "refresh-token")).contains("refresh-token=refresh", "Max-Age=604800", "HttpOnly");
        assertThat(cookie(result, "oauth-verifier")).contains("Max-Age=0");
        assertThat(cookie(result, "oauth-state")).contains("Max-Age=0");
    }

    @Test
    void callback_withoutARefreshToken_setsOnlyTheAccessCookie() throws Exception {
        when(oauth.exchange("code1", "ver")).thenReturn(new TokenResponse("access", "Bearer", 900, null, null));

        MvcResult result = mockMvc.perform(get("/oauth/callback").param("code", "code1").param("state", "st")
                        .cookie(new Cookie("oauth-verifier", "ver"), new Cookie("oauth-state", "st")))
                .andExpect(status().isFound()).andReturn();

        assertThat(cookies(result)).noneMatch(c -> c.startsWith("refresh-token="));
    }

    @Test
    void callback_whenTheLifetimeIsMissing_defaultsTheAccessCookieTo15Minutes() throws Exception {
        when(oauth.exchange("code1", "ver")).thenReturn(new TokenResponse("access", "Bearer", 0, null, null));

        MvcResult result = mockMvc.perform(get("/oauth/callback").param("code", "code1").param("state", "st")
                        .cookie(new Cookie("oauth-verifier", "ver"), new Cookie("oauth-state", "st")))
                .andReturn();

        assertThat(cookie(result, "access-token")).contains("Max-Age=900");
    }

    @Test
    void callback_refusesAStateThatDoesNotMatch_withoutCallingAuthService() throws Exception {
        MvcResult result = mockMvc.perform(get("/oauth/callback").param("code", "code1").param("state", "forged")
                        .cookie(new Cookie("oauth-verifier", "ver"), new Cookie("oauth-state", "st")))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "/?error=token_failed"))
                .andReturn();

        verifyNoInteractions(oauth);
        assertThat(cookies(result)).noneMatch(c -> c.startsWith("access-token="));
    }

    @Test
    void callback_refusesMissingCodeVerifierOrStateCookie() throws Exception {
        // no code
        mockMvc.perform(get("/oauth/callback").param("state", "st")
                        .cookie(new Cookie("oauth-verifier", "ver"), new Cookie("oauth-state", "st")))
                .andExpect(header().string("Location", "/?error=token_failed"));
        // no verifier cookie
        mockMvc.perform(get("/oauth/callback").param("code", "c").param("state", "st")
                        .cookie(new Cookie("oauth-state", "st")))
                .andExpect(header().string("Location", "/?error=token_failed"));
        // no state cookie
        mockMvc.perform(get("/oauth/callback").param("code", "c").param("state", "st")
                        .cookie(new Cookie("oauth-verifier", "ver")))
                .andExpect(header().string("Location", "/?error=token_failed"));
        // no state parameter
        mockMvc.perform(get("/oauth/callback").param("code", "c")
                        .cookie(new Cookie("oauth-verifier", "ver"), new Cookie("oauth-state", "st")))
                .andExpect(header().string("Location", "/?error=token_failed"));

        verify(oauth, never()).exchange(any(), any());
    }

    @Test
    void callback_whenTheExchangeFails_redirectsHomeWithItsReason_andSetsNoTokenCookies() throws Exception {
        when(oauth.exchange("code1", "ver")).thenThrow(new OAuthClientException("unreachable", "down"));

        MvcResult result = mockMvc.perform(get("/oauth/callback").param("code", "code1").param("state", "st")
                        .cookie(new Cookie("oauth-verifier", "ver"), new Cookie("oauth-state", "st")))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "/?error=unreachable"))
                .andReturn();

        assertThat(cookies(result)).noneMatch(c -> c.startsWith("access-token=") || c.startsWith("refresh-token="));
        assertThat(cookie(result, "oauth-verifier")).contains("Max-Age=0");
    }

    // ---- POST /oauth/logout

    @Test
    void logout_revokesTheSession_clearsBothTokenCookies_andRedirectsHome() throws Exception {
        MvcResult result = mockMvc.perform(post("/oauth/logout")
                        .cookie(new Cookie("access-token", "access"), new Cookie("refresh-token", "refresh")))
                .andExpect(status().isSeeOther())
                .andExpect(header().string("Location", "/"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andReturn();

        verify(oauth).logout("access");
        assertThat(cookie(result, "access-token")).contains("access-token=;", "Max-Age=0", "Path=/", "HttpOnly");
        assertThat(cookie(result, "refresh-token")).contains("refresh-token=;", "Max-Age=0", "Path=/", "HttpOnly");
    }

    @Test
    void logout_whenAuthServiceFails_returnsAnError_withoutRedirect_andKeepsCookies() throws Exception {
        doThrow(new OAuthClientException("logout_failed", "refused")).when(oauth).logout("access");

        MvcResult result = mockMvc.perform(post("/oauth/logout")
                        .cookie(new Cookie("access-token", "access"), new Cookie("refresh-token", "refresh")))
                .andExpect(status().isBadGateway())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(jsonPath("$.message").value("An error occurred while logging you out."))
                .andReturn();

        assertThat(result.getResponse().getHeaders("Set-Cookie")).isEmpty();
    }

    @Test
    void logout_isPostOnly() throws Exception {
        mockMvc.perform(get("/oauth/logout")).andExpect(status().isMethodNotAllowed());
        verifyNoInteractions(oauth);
    }

    @Test
    void logout_withoutTheAccessCookie_isABadRequest_andNothingIsRevoked() throws Exception {
        mockMvc.perform(post("/oauth/logout").cookie(new Cookie("refresh-token", "refresh")))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(oauth);
    }
}
