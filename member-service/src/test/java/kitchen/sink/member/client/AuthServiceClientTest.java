package kitchen.sink.member.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import feign.FeignException;
import java.net.URI;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicReference;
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

/** Real Feign client against a tiny local HTTP server: checks the method, path and Authorization header sent. */
@SpringJUnitConfig
class AuthServiceClientTest {

    @Configuration
    @EnableAutoConfiguration
    @EnableFeignClients(clients = AuthServiceClient.class)
    static class Config {
    }

    static HttpServer server;
    static final AtomicReference<String> request = new AtomicReference<>();
    static final AtomicReference<String> body = new AtomicReference<>();
    static volatile int answer = 200;

    @BeforeAll
    static void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            request.set(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " "
                    + exchange.getRequestHeaders().getFirst("Authorization"));
            if (answer == 302) {
                exchange.getResponseHeaders().add("Location", "http://auth/login?request_id=r1");
            }
            body.set(new String(exchange.getRequestBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
            if (exchange.getRequestURI().getPath().equals("/oauth2/token")) {
                byte[] json = "{\"accessToken\":\"a1\",\"tokenType\":\"Bearer\",\"expiresIn\":900}"
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, json.length);
                exchange.getResponseBody().write(json);
            } else {
                exchange.sendResponseHeaders(answer, -1);
            }
            exchange.close();
        });
        server.start();
    }

    @AfterAll
    static void stop() {
        server.stop(0);
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("app.oauth.token-url", () -> "http://localhost:" + server.getAddress().getPort() + "/oauth2/token");
        registry.add("app.oauth.baseUrl", () -> "http://localhost:" + server.getAddress().getPort());
        registry.add("spring.cloud.openfeign.client.config.auth-service.follow-redirects", () -> "false");
    }

    @Autowired
    AuthServiceClient client;

    static URI url(String path) {
        return URI.create("http://localhost:" + server.getAddress().getPort() + path);
    }

    @Test
    void logout_postsToTheLogoutUrlWithTheBearerHeader() {
        answer = 204;
        client.logout(url("/auth/logout"), "Bearer abc");
        assertThat(request.get()).isEqualTo("POST /auth/logout Bearer abc");
    }

    @Test
    void logout_throwsFeignExceptionWithTheStatusOnA401() {
        answer = 401;
        assertThatThrownBy(() -> client.logout(url("/auth/logout"), "Bearer expired"))
                .isInstanceOfSatisfying(FeignException.class, e -> assertThat(e.status()).isEqualTo(401));
    }

    @Test
    void authorize_doesNotFollowTheRedirect_andExposesStatusAndLocation() {
        answer = 302;
        assertThatThrownBy(() -> client.authorize(url("/oauth2/authorize"), "code", "c1", "http://cb", "chal", "S256", "st"))
                .isInstanceOfSatisfying(FeignException.class, e -> {
                    assertThat(e.status()).isEqualTo(302);
                    assertThat(e.responseHeaders().get("Location")).containsExactly("http://auth/login?request_id=r1");
                });
        assertThat(request.get()).startsWith("GET /oauth2/authorize?response_type=code&client_id=c1");
    }

    @Test
    void token_postsTheBodyAsJson_andReadsTheTokens() {
        answer = 200;
        var tokens = client.token(url("/oauth2/token"),
                kitchen.sink.member.dto.request.TokenRequestDTO.authorizationCode("c1", "client-1", "ver"));
        assertThat(tokens.accessToken()).isEqualTo("a1");
        assertThat(request.get()).startsWith("POST /oauth2/token");
        assertThat(body.get()).contains("\"grantType\":\"authorization_code\"", "\"code\":\"c1\"",
                "\"clientId\":\"client-1\"", "\"codeVerifier\":\"ver\"");
    }
}
