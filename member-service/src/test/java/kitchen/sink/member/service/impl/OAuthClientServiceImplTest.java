package kitchen.sink.member.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import kitchen.sink.member.client.AuthServiceClient;
import kitchen.sink.member.config.OAuthClientProperties;
import kitchen.sink.member.dto.response.TokenResponse;
import kitchen.sink.member.exception.OAuthClientException;
import kitchen.sink.member.service.OAuthClientService.Authorization;
import kitchen.sink.member.util.Pkce;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.web.util.UriComponentsBuilder;

/** The service runs through the real Feign client against a tiny local HTTP server, so the wire format is checked too. */
@SpringJUnitConfig
class OAuthClientServiceImplTest {

    @Configuration
    @EnableAutoConfiguration
    @EnableFeignClients(clients = AuthServiceClient.class)
    static class Config {
    }

    static HttpServer server;
    static volatile HttpHandler handler;
    static final AtomicReference<String> requestLine = new AtomicReference<>();
    static final AtomicReference<String> requestBody = new AtomicReference<>();
    static final AtomicReference<String> contentType = new AtomicReference<>();
    static final AtomicReference<String> authorization = new AtomicReference<>();

    @Autowired
    AuthServiceClient authServiceClient;

    @BeforeAll
    static void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            requestLine.set(exchange.getRequestMethod() + " " + exchange.getRequestURI());
            contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            handler.handle(exchange);
            exchange.close();
        });
        server.start();
    }

    @AfterAll
    static void stopServer() {
        server.stop(0);
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("app.oauth.token-url", () -> base() + "/oauth2/token");
        registry.add("app.oauth.baseUrl", () -> base());
        registry.add("spring.cloud.openfeign.client.config.auth-service.follow-redirects", () -> "false");
    }

    private static String base() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    private OAuthClientServiceImpl service() {
        return serviceFor(base());
    }

    private OAuthClientServiceImpl serviceFor(String base) {
        return new OAuthClientServiceImpl(new OAuthClientProperties("client-1", "http://localhost:8081/oauth/callback",
                base + "/oauth2/authorize", base + "/oauth2/token", base + "/register", base + "/auth/logout"),
                authServiceClient);
    }

    private static void on(HttpHandler answer) {
        handler = answer;
    }

    private static void redirect(HttpExchange exchange, int status, String location) throws IOException {
        if (location != null) {
            exchange.getResponseHeaders().add("Location", location);
        }
        exchange.sendResponseHeaders(status, -1);
    }

    private static void json(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    private static String closedPortBase() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return "http://localhost:" + socket.getLocalPort();
        }
    }

    // ---- start()

    @Test
    void start_callsAuthorizeWithPkceAndReadsTheRequestIdFromTheRedirect() throws Exception {
        on(ex -> redirect(ex, 302, "http://auth/login?request_id=req-1"));

        Authorization start = service().start();

        assertThat(start.loginPageUrl()).isEqualTo("http://auth/login?request_id=req-1");
        assertThat(start.requestId()).isEqualTo("req-1");
        assertThat(start.verifier()).hasSize(43);
        assertThat(start.state()).hasSize(43).isNotEqualTo(start.verifier());

        var query = UriComponentsBuilder.fromUriString(requestLine.get().split(" ")[1]).build().getQueryParams();
        assertThat(requestLine.get()).startsWith("GET /oauth2/authorize?");
        assertThat(query.getFirst("response_type")).isEqualTo("code");
        assertThat(query.getFirst("client_id")).isEqualTo("client-1");
        assertThat(java.net.URLDecoder.decode(query.getFirst("redirect_uri"), StandardCharsets.UTF_8))
                .isEqualTo("http://localhost:8081/oauth/callback");
        assertThat(query.getFirst("code_challenge_method")).isEqualTo("S256");
        assertThat(query.getFirst("code_challenge")).isEqualTo(Pkce.challengeFor(start.verifier()));
        assertThat(query.getFirst("state")).isEqualTo(start.state());
    }

    @Test
    void start_generatesAFreshVerifierAndStateEveryTime() {
        on(ex -> redirect(ex, 302, "http://auth/login?request_id=req-1"));

        Authorization first = service().start();
        Authorization second = service().start();

        assertThat(first.verifier()).isNotEqualTo(second.verifier());
        assertThat(first.state()).isNotEqualTo(second.state());
    }

    @Test
    void start_whenAuthorizeAnswers400_reportsAnUnregisteredClient() {
        on(ex -> ex.sendResponseHeaders(400, -1));

        assertThatThrownBy(() -> service().start()).isInstanceOfSatisfying(OAuthClientException.class,
                e -> assertThat(e.getReason()).isEqualTo("invalid_client"));
    }

    @Test
    void start_whenAuthorizeDoesNotRedirect_reportsAuthorizeFailed() {
        on(ex -> ex.sendResponseHeaders(200, -1));

        assertThatThrownBy(() -> service().start()).isInstanceOfSatisfying(OAuthClientException.class,
                e -> assertThat(e.getReason()).isEqualTo("authorize_failed"));
    }

    @Test
    void start_whenTheRedirectHasNoRequestId_reportsAuthorizeFailed() {
        on(ex -> redirect(ex, 302, "http://auth/login"));

        assertThatThrownBy(() -> service().start()).isInstanceOfSatisfying(OAuthClientException.class,
                e -> assertThat(e.getReason()).isEqualTo("authorize_failed"));
    }

    @Test
    void start_whenTheRedirectHasNoLocation_reportsAuthorizeFailed() {
        on(ex -> redirect(ex, 302, null));

        assertThatThrownBy(() -> service().start()).isInstanceOfSatisfying(OAuthClientException.class,
                e -> assertThat(e.getReason()).isEqualTo("authorize_failed"));
    }

    @Test
    void start_whenAuthServiceIsDown_reportsUnreachable() throws Exception {
        OAuthClientServiceImpl down = serviceFor(closedPortBase());

        assertThatThrownBy(down::start).isInstanceOfSatisfying(OAuthClientException.class,
                e -> assertThat(e.getReason()).isEqualTo("unreachable"));
    }

    // ---- exchange()

    @Test
    void exchange_postsTheCodeAndVerifierAsJson_andReturnsTheTokens() {
        on(ex -> json(ex, 200, """
                {"accessToken":"a1","tokenType":"Bearer","expiresIn":900,"refreshToken":"r1","sessionId":"s1"}"""));

        TokenResponse tokens = service().exchange("code-1", "ver-1");

        assertThat(tokens.accessToken()).isEqualTo("a1");
        assertThat(tokens.refreshToken()).isEqualTo("r1");
        assertThat(tokens.expiresIn()).isEqualTo(900);
        assertThat(requestLine.get()).isEqualTo("POST /oauth2/token");
        assertThat(contentType.get()).startsWith("application/json");
        assertThat(requestBody.get()).contains("\"grantType\":\"authorization_code\"", "\"code\":\"code-1\"",
                "\"clientId\":\"client-1\"", "\"codeVerifier\":\"ver-1\"");
    }

    @Test
    void exchange_whenAuthServiceRefusesTheCode_reportsTokenFailed() {
        on(ex -> json(ex, 400, "{\"message\":\"invalid_grant\"}"));

        assertThatThrownBy(() -> service().exchange("bad", "ver")).isInstanceOfSatisfying(OAuthClientException.class,
                e -> assertThat(e.getReason()).isEqualTo("token_failed"));
    }

    @Test
    void exchange_whenTheResponseHasNoAccessToken_reportsTokenFailed() {
        on(ex -> json(ex, 200, "{\"tokenType\":\"Bearer\",\"expiresIn\":900}"));

        assertThatThrownBy(() -> service().exchange("code", "ver")).isInstanceOfSatisfying(OAuthClientException.class,
                e -> assertThat(e.getReason()).isEqualTo("token_failed"));
    }

    @Test
    void exchange_whenAuthServiceIsDown_reportsUnreachable() throws Exception {
        OAuthClientServiceImpl down = serviceFor(closedPortBase());

        assertThatThrownBy(() -> down.exchange("code", "ver")).isInstanceOfSatisfying(OAuthClientException.class,
                e -> assertThat(e.getReason()).isEqualTo("unreachable"));
    }

    // ---- logout()

    @Test
    void logout_callsAuthServiceWithTheBearerToken() {
        on(ex -> ex.sendResponseHeaders(204, -1));

        service().logout("access-1");

        assertThat(requestLine.get()).isEqualTo("POST /auth/logout");
        assertThat(authorization.get()).isEqualTo("Bearer access-1");
    }

    @Test
    void logout_whenAuthServiceRefusesTheToken_throwsLogoutFailed() {
        on(ex -> ex.sendResponseHeaders(401, -1));

        assertThatThrownBy(() -> service().logout("expired")).isInstanceOfSatisfying(OAuthClientException.class,
                e -> assertThat(e.getReason()).isEqualTo("logout_failed"));
    }

    @Test
    void logout_whenAuthServiceIsUnreachable_throwsLogoutFailed() throws Exception {
        assertThatThrownBy(() -> serviceFor(closedPortBase()).logout("a")).isInstanceOfSatisfying(OAuthClientException.class,
                e -> assertThat(e.getReason()).isEqualTo("logout_failed"));
    }
}
