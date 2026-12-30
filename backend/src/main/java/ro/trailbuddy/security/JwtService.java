package ro.trailbuddy.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import ro.trailbuddy.config.AppProperties;
import ro.trailbuddy.entity.RevokedToken;
import ro.trailbuddy.entity.User;
import ro.trailbuddy.repository.RevokedTokenRepository;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** Issues HS256 access tokens and rejects those revoked by logout. */
@Service
@Slf4j
public class JwtService {
    private static final String ISSUER = "trailbuddy";

    private final AppProperties properties;
    private final RevokedTokenRepository revokedTokens;
    private final Clock clock;
    private final JwtEncoder encoder;
    private final JwtDecoder decoder;

    public JwtService(AppProperties properties, RevokedTokenRepository revokedTokens, Clock clock) {
        this.properties = properties;
        this.revokedTokens = revokedTokens;
        this.clock = clock;
        SecretKey key = key(properties.jwt().secret());
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        NimbusJwtDecoder nimbus = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        nimbus.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(ISSUER),
                jwt -> jwt.getId() == null || revokedTokens.existsById(jwt.getId())
                        ? OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Token revoked", null))
                        : OAuth2TokenValidatorResult.success()));
        this.decoder = nimbus;
    }

    public record IssuedToken(String value, Instant expiresAt) {}

    public IssuedToken issue(User user) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(properties.jwt().ttl());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER).subject(user.getId().toString()).id(UUID.randomUUID().toString())
                .issuedAt(now).expiresAt(expiresAt).build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return new IssuedToken(encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue(), expiresAt);
    }

    public Jwt decode(String token) {
        return decoder.decode(token);
    }

    @Transactional
    public void revoke(Jwt jwt) {
        revokedTokens.save(new RevokedToken(jwt.getId(), jwt.getExpiresAt()));
    }

    private static SecretKey key(String secret) {
        byte[] bytes;
        if (StringUtils.hasText(secret)) {
            bytes = secret.getBytes(StandardCharsets.UTF_8);
            if (bytes.length < 32) {
                throw new IllegalStateException("JWT_SECRET must be at least 32 bytes");
            }
        } else {
            log.warn("JWT_SECRET is not set: using a random key, so sessions end when the server restarts");
            bytes = new byte[32];
            new SecureRandom().nextBytes(bytes);
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }
}
