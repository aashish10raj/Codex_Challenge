package com.examplebank.bankguard.security;

import java.time.Instant;
import java.util.List;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import static org.assertj.core.api.Assertions.*;

class DemoIdentityTest {
    @Test
    void SEC_02_rejectsSignedTokensWithoutRequiredExpiryAndAudience() {
        byte[] key = new byte[32];
        new java.security.SecureRandom().nextBytes(key);
        var secret = new SecretKeySpec(key, "HmacSHA256");
        var identity = new DemoIdentity();
        var encoder = identity.encoder(secret);
        var decoder = identity.decoder(secret);
        var now = Instant.now();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        var claims = JwtClaimsSet.builder().issuer(DemoIdentity.ISSUER).subject("synthetic-analyst").issuedAt(now);
        for (var invalid : List.of(claims.build(),
                claims.expiresAt(now.plusSeconds(60)).audience(List.of("other-api")).build(),
                claims.audience(List.of(DemoIdentity.AUDIENCE)).expiresAt(now.plusSeconds(901)).build())) {
            String token = encoder.encode(JwtEncoderParameters.from(header, invalid)).getTokenValue();
            assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtValidationException.class);
        }
        var valid = claims.expiresAt(now.plusSeconds(60)).build();
        assertThat(decoder.decode(encoder.encode(JwtEncoderParameters.from(header, valid)).getTokenValue()).getSubject())
                .isEqualTo("synthetic-analyst");
    }
}
