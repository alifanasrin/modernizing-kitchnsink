package kitchen.sink.demo.config;

import kitchen.sink.demo.security.RbacAuthoritiesConverter;
import kitchen.sink.demo.security.RestAuthenticationHandlers;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Stateless bearer-JWT security. The HTTP session is never used; the "session" concept is the Mongo
 * {@code session} document that anchors the refresh token. Only the endpoints listed below are public; everything
 * else (for example {@code POST /auth/logout}) needs a valid access token.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    /** The hosted pages, the authorize step and their static files. */
    private static final String[] PUBLIC_GET = {"/oauth2/authorize", "/login", "/register", "/pages/**"};

    /** Registration (no token needed), the login form and the token exchange. */
    private static final String[] PUBLIC_POST = {"/member/register", "/login", "/oauth2/token"};

    private static final String[] PUBLIC_ANY_METHOD = {
            "/actuator/health", "/actuator/health/**",
            "/openapi.yaml", "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**"};

    /**
     * The hosted pages load only their own scripts and styles and may not be framed. No form-action: the login
     * form's 302 goes to the client's redirect URI, which CSP would count as a form target.
     */
    private static final String CONTENT_SECURITY_POLICY =
            "default-src 'self'; script-src 'self'; style-src 'self'; frame-ancestors 'none'; base-uri 'none'";

    /** Reads the authorities from the RBAC claims instead of the default {@code scope} handling. */
    private static JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new RbacAuthoritiesConverter());
        return converter;
    }

    /**
     * Ignores the Authorization header on the public endpoints. Without this the bearer filter checks any token that
     * is sent, even on a public path, and answers 401 for an expired or malformed one: a front end that still holds an
     * old access token would be refused at /login, /member/register and /oauth2/* although they need no token.
     */
    private static BearerTokenResolver bearerTokenResolver() {
        PathPatternRequestMatcher.Builder paths = PathPatternRequestMatcher.withDefaults();
        List<RequestMatcher> publicEndpoints = new ArrayList<>();
        Arrays.stream(PUBLIC_GET).forEach(p -> publicEndpoints.add(paths.matcher(HttpMethod.GET, p)));
        Arrays.stream(PUBLIC_POST).forEach(p -> publicEndpoints.add(paths.matcher(HttpMethod.POST, p)));
        Arrays.stream(PUBLIC_ANY_METHOD).forEach(p -> publicEndpoints.add(paths.matcher(p)));
        RequestMatcher isPublic = new OrRequestMatcher(publicEndpoints);
        DefaultBearerTokenResolver defaults = new DefaultBearerTokenResolver();
        return request -> isPublic.matches(request) ? null : defaults.resolve(request);
    }

    /** Defines the stateless bearer-JWT rules and which endpoints are public. */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // Bearer tokens are not sent by browsers automatically, so CSRF does not apply.
                .csrf(AbstractHttpConfigurer::disable)
                .headers(h -> h.contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY)))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, PUBLIC_GET).permitAll()
                        .requestMatchers(HttpMethod.POST, PUBLIC_POST).permitAll()
                        .requestMatchers(PUBLIC_ANY_METHOD).permitAll()
                        // permission rules are @PreAuthorize annotations on the controller methods (method security)
                        .anyRequest().authenticated())
                // 401/403 are written as ErrorResponse JSON, both for bad tokens and for missing ones
                .oauth2ResourceServer(oauth -> oauth
                        .bearerTokenResolver(bearerTokenResolver())
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint(RestAuthenticationHandlers.entryPoint())
                        .accessDeniedHandler(RestAuthenticationHandlers.accessDeniedHandler()))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(RestAuthenticationHandlers.entryPoint()));
//                        .accessDeniedHandler(RestAuthenticationHandlers.accessDeniedHandler()));
        return http.build();
    }
}
