package kitchen.sink.member.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import feign.FeignException;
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
    static volatile int answer = 200;

    @BeforeAll
    static void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/auth/logout", exchange -> {
            request.set(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " "
                    + exchange.getRequestHeaders().getFirst("Authorization"));
            exchange.sendResponseHeaders(answer, -1);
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
        registry.add("spring.cloud.compatibility-verifier.enabled", () -> "false");
        registry.add("app.oauth.logout-url", () -> "http://localhost:" + server.getAddress().getPort() + "/auth/logout");
    }

    @Autowired
    AuthServiceClient client;

    @Test
    void logout_postsToTheLogoutUrlWithTheBearerHeader() {
        answer = 204;
        client.logout("Bearer abc");
        assertThat(request.get()).isEqualTo("POST /auth/logout Bearer abc");
    }

    @Test
    void logout_throwsFeignExceptionWithTheStatusOnA401() {
        answer = 401;
        assertThatThrownBy(() -> client.logout("Bearer expired"))
                .isInstanceOfSatisfying(FeignException.class, e -> assertThat(e.status()).isEqualTo(401));
    }
}
