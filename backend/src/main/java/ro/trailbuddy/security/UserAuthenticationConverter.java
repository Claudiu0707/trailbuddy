package ro.trailbuddy.security;

import lombok.RequiredArgsConstructor;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;
import ro.trailbuddy.entity.User;
import ro.trailbuddy.repository.UserRepository;
import ro.trailbuddy.service.SanctionService;

import java.util.List;

@Component
@RequiredArgsConstructor
public class UserAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {
    private final UserRepository users;
    private final SanctionService sanctions;

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        User user = users.findById(Long.valueOf(jwt.getSubject()))
                .orElseThrow(() -> new InvalidBearerTokenException("Unknown user"));
        if (sanctions.isExpired(user)) {
            user = sanctions.recompute(user.getId());
        }
        return new UserAuthentication(
                new AuthUser(user.getId(), user.getUsername(), user.getRole(), user.getAccountStatus()), jwt);
    }

    public static class UserAuthentication extends AbstractAuthenticationToken {
        private final AuthUser principal;
        private final transient Jwt jwt;

        UserAuthentication(AuthUser principal, Jwt jwt) {
            super(List.of(new SimpleGrantedAuthority("ROLE_" + principal.role().name())));
            this.principal = principal;
            this.jwt = jwt;
            setAuthenticated(true);
        }

        @Override
        public AuthUser getPrincipal() {
            return principal;
        }

        @Override
        public Jwt getCredentials() {
            return jwt;
        }
    }
}
