package kitchen.sink.demo.security;

import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Checks an email and password: loads the user, compares the password with the stored hash. An unknown email and a
 * wrong password are the same {@link BadCredentialsException}. Unlike {@code DaoAuthenticationProvider} it does not
 * compare against a dummy hash for an unknown email, so an unknown email answers faster than a wrong password.
 */
public class PasswordAuthenticationProvider implements AuthenticationProvider {

    private static final String BAD_CREDENTIALS = "Bad credentials";

    private final UserDetailsService userDetailsService;
    private final PasswordEncoder passwordEncoder;

    public PasswordAuthenticationProvider(UserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
        this.userDetailsService = userDetailsService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        Object credentials = authentication.getCredentials();
        if (credentials == null) {
            throw new BadCredentialsException(BAD_CREDENTIALS);
        }
        UserDetails user;
        try {
            user = userDetailsService.loadUserByUsername(authentication.getName());
        } catch (UsernameNotFoundException e) {
            throw new BadCredentialsException(BAD_CREDENTIALS);
        }
        if (!passwordEncoder.matches(credentials.toString(), user.getPassword())) {
            throw new BadCredentialsException(BAD_CREDENTIALS);
        }
        return UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities());
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
