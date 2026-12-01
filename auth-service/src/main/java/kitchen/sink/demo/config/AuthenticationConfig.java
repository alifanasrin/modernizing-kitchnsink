package kitchen.sink.demo.config;

import kitchen.sink.demo.security.PasswordAuthenticationProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

/** The password check: members from the {@link UserDetailsService}, compared with the {@link PasswordEncoder}. */
@Configuration
public class AuthenticationConfig {

    /**
     * Creates the manager used by login. {@code PasswordAuthenticationProvider} answers an unknown email with the same
     * bad-credentials error as a wrong password; it does not equalize the response time.
     */
    @Bean
    AuthenticationManager authenticationManager(UserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
        return new ProviderManager(new PasswordAuthenticationProvider(userDetailsService, passwordEncoder));
    }
}
