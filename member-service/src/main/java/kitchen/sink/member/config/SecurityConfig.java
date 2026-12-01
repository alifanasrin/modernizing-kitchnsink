package kitchen.sink.member.config;

import kitchen.sink.member.security.RbacAuthoritiesConverter;
import kitchen.sink.member.security.RestAuthenticationHandlers;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.DelegatingAuthenticationEntryPoint;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * Stateless bearer-JWT security: every endpoint needs a valid auth-service access token, except the health check, the public
 * welcome page; {@code GET /home} needs the access-token cookie and otherwise redirects to the OAuth login; the and {@code POST /members} (see the note on {@code MemberController#createMember}).
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    /** Reads the authorities from the RBAC claims instead of the default {@code scope} handling. */
    private static JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new RbacAuthoritiesConverter());
        return converter;
    }

    private static final String HOME = "/home";
    private static final String HOME_PAGES = "/home/**";
    private static final String ACCESS_COOKIE = "access-token";

    /**
     * The bearer token comes from the {@code Authorization} header. Only the browser pages under {@code /home} may use
     * the {@code access-token} cookie set by the OAuth callback; a cookie is never accepted for the REST APIs.
     */
    private static BearerTokenResolver bearerTokenResolver() {
        DefaultBearerTokenResolver header = new DefaultBearerTokenResolver();
        RequestMatcher homePage = homePages();
        return request -> {
            String token = header.resolve(request);
            if (token != null || !homePage.matches(request) || request.getCookies() == null) {
                return token;
            }
            return java.util.Arrays.stream(request.getCookies()).filter(c -> ACCESS_COOKIE.equals(c.getName()))
                    .map(jakarta.servlet.http.Cookie::getValue).filter(v -> !v.isBlank()).findFirst().orElse(null);
        };
    }

    private static boolean hasAccessCookie(jakarta.servlet.http.HttpServletRequest request) {
        return request.getCookies() != null && java.util.Arrays.stream(request.getCookies())
                .anyMatch(c -> ACCESS_COOKIE.equals(c.getName()) && !c.getValue().isBlank());
    }

    private static RequestMatcher homePages() {
        PathPatternRequestMatcher.Builder paths = PathPatternRequestMatcher.withDefaults();
        return new org.springframework.security.web.util.matcher.OrRequestMatcher(paths.matcher(HOME),
                paths.matcher(HOME_PAGES));
    }

    /** A browser on {@code /home} without a valid token is sent to start the OAuth flow; the APIs answer 401 JSON. */
    private static AuthenticationEntryPoint entryPoint() {
        return DelegatingAuthenticationEntryPoint.builder()
                .addEntryPointFor((request, response, ex) -> response.sendRedirect("/oauth/login"), homePages())
                .defaultEntryPoint(RestAuthenticationHandlers.entryPoint())
                .build();
    }

    /** Defines the filter chain; only {@code /actuator/health} is public. */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // Bearer tokens are not sent by browsers automatically, so CSRF does not apply.
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        // public welcome page (static/index.html) and its css/image
                        .requestMatchers(HttpMethod.GET, "/", "/register", "/pages/**", "/oauth/login", "/oauth/callback").permitAll()
                        .requestMatchers(HttpMethod.POST, "/members").permitAll()
                        // logout works from the token cookies, not a bearer header: no access-token cookie, no entry (401)
                        .requestMatchers(HttpMethod.POST, "/oauth/logout")
                        .access((authentication, context) -> new AuthorizationDecision(hasAccessCookie(context.getRequest())))
                        // permission rules are @PreAuthorize annotations on the controller methods (method security)
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .bearerTokenResolver(bearerTokenResolver())
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint(entryPoint())
                        .accessDeniedHandler(RestAuthenticationHandlers.accessDeniedHandler()))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(entryPoint())
                        .accessDeniedHandler(RestAuthenticationHandlers.accessDeniedHandler()));
        return http.build();
    }
}
