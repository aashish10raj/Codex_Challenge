package com.examplebank.bankguard.security;

import com.examplebank.bankguard.api.Contracts.*;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.*;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.security.authentication.*;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.password.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

@Configuration
public class DemoIdentity {
    static final String AUDIENCE = "bankguard-api";
    private static final Duration SESSION_TTL = Duration.ofMinutes(15);
    static final String ISSUER = "example-bank-bankguard";

    static String required(Environment env, String name) {
        String value = env.getRequiredProperty(name);
        if (value.isBlank()) throw new IllegalStateException("Missing demo configuration: " + name);
        return value;
    }

    @Bean
    AuthenticationManager humans(Environment env) {
        PasswordEncoder encoder = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
        UserDetails admin = user(env, encoder, "ADMIN");
        UserDetails analyst = user(env, encoder, "ANALYST");
        if (admin.getUsername().equalsIgnoreCase(analyst.getUsername()))
            throw new IllegalStateException("Demo accounts require distinct usernames");
        var provider = new DaoAuthenticationProvider(new InMemoryUserDetailsManager(admin, analyst));
        provider.setPasswordEncoder(encoder);
        return new ProviderManager(provider);
    }

    private UserDetails user(Environment env, PasswordEncoder encoder, String role) {
        return User.withUsername(required(env, "BANKGUARD_" + role + "_USERNAME"))
                .password(encoder.encode(required(env, "BANKGUARD_" + role + "_PASSWORD")))
                .roles(role).build();
    }

    @Bean
    SecretKey jwtKey(Environment env) {
        byte[] key = Base64.getDecoder().decode(required(env, "BANKGUARD_JWT_SECRET"));
        if (key.length < 32) throw new IllegalStateException("JWT key requires 32 random bytes or more");
        return new SecretKeySpec(key, "HmacSHA256");
    }

    @Bean
    JwtDecoder decoder(SecretKey key) {
        var decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(ISSUER), DemoIdentity::validateClaims));
        return decoder;
    }

    // SEC-02. Expiry, audience, subject and time bounds are required in addition to signature and issuer.
    private static org.springframework.security.oauth2.core.OAuth2TokenValidatorResult validateClaims(Jwt jwt) {
        Instant issued = jwt.getIssuedAt();
        Instant expiry = jwt.getExpiresAt();
        if (issued != null && expiry != null && expiry.isAfter(issued) && !expiry.isAfter(issued.plus(SESSION_TTL))
                && !issued.isAfter(Instant.now().plusSeconds(30)) && expiry.isAfter(Instant.now())
                && jwt.getSubject() != null && !jwt.getSubject().isBlank() && jwt.getAudience() != null
                && jwt.getAudience().contains(AUDIENCE))
            return org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.success();
        return org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.failure(
                new org.springframework.security.oauth2.core.OAuth2Error("invalid_token"));
    }

    @Bean
    JwtEncoder encoder(SecretKey key) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    public static Session login(Credentials credentials, AuthenticationManager manager, JwtEncoder encoder) {
        var auth = manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                credentials.username(), credentials.password()));
        String role = auth.getAuthorities().iterator().next().getAuthority().substring("ROLE_".length());
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer(ISSUER).subject(auth.getName())
                .audience(java.util.List.of(AUDIENCE)).issuedAt(now).expiresAt(now.plus(SESSION_TTL)).claim("role", role).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new Session(token, "Bearer", 900, role);
    }
}
