package kitchen.sink.member.config;

import kitchen.sink.member.security.RbacAuthoritiesConverter;
import kitchen.sink.member.security.RestAuthenticationHandlers;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Stateless bearer-JWT security: every endpoint needs a valid auth-service access token, except the health check and
 * {@code POST /members} (see the note on {@code MemberController#createMember}).
 */
@Configuration
public class SecurityConfig {

    /** Reads the authorities from the RBAC claims instead of the default {@code scope} handling. */
    private static JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new RbacAuthoritiesConverter());
        return converter;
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
                        // TODO: temporary, auth-service has no service-client token yet. Replace with a
                        // service-client permission check (see the future-scope note on MemberController#createMember).
                        .requestMatchers(HttpMethod.POST, "/members").permitAll()
                        // RBAC: listing members needs the pv (profile:view) group with scope any in the token
                        .requestMatchers(HttpMethod.GET, "/members").hasAuthority("profile:view:any")
                        // RBAC: the caller's own profile needs pr (profile:read) with scope self or any
                        .requestMatchers(HttpMethod.GET, "/members/me").hasAuthority("profile:read:self")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint(RestAuthenticationHandlers.entryPoint())
                        .accessDeniedHandler(RestAuthenticationHandlers.accessDeniedHandler()))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(RestAuthenticationHandlers.entryPoint())
                        .accessDeniedHandler(RestAuthenticationHandlers.accessDeniedHandler()));
        return http.build();
    }
}
