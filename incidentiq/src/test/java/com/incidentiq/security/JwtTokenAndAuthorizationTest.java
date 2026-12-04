package com.incidentiq.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.incidentiq.auth.infrastructure.token.NimbusJwtTokenProviderAdapter;
import com.incidentiq.security.authorization.JwtRoleConverter;
import com.incidentiq.security.config.JwtConfig;
import com.incidentiq.security.config.SecurityProperties;
import com.incidentiq.user.domain.model.Email;
import com.incidentiq.user.domain.model.Role;
import com.incidentiq.user.domain.model.User;
import com.incidentiq.user.domain.model.UserId;
import com.incidentiq.user.domain.model.UserStatus;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;

class JwtTokenAndAuthorizationTest {

    @Test
    void issuesAndValidatesRs256JwtAndConvertsRoles() {
        SecurityProperties properties = new SecurityProperties();
        properties.getJwt().setEphemeralTestKeys(true);

        JwtConfig jwtConfig = new JwtConfig();
        KeyPair keyPair = jwtConfig.jwtRsaKeyPair(properties);
        JwtEncoder encoder = jwtConfig.jwtEncoder(keyPair);
        JwtDecoder decoder = jwtConfig.jwtDecoder(keyPair, properties);

        Clock clock = Clock.systemUTC();
        NimbusJwtTokenProviderAdapter provider = new NimbusJwtTokenProviderAdapter(encoder, properties, clock);

        User admin = User.reconstitute(
                UserId.generate(), "Admin", "User", Email.of("admin@example.com"), "hash",
                UserStatus.ACTIVE, Set.of(Role.USER, Role.ADMIN), null, Instant.now(), Instant.now(), 0L
        );

        String token = provider.generateAccessToken(admin);
        Jwt decoded = decoder.decode(token);

        assertThat(decoded.getSubject()).isEqualTo(admin.getId().toString());
        assertThat(decoded.getClaimAsString("iss")).isEqualTo("incidentiq");
        assertThat(decoded.getAudience()).containsExactly("incidentiq-api");
        assertThat(decoded.getId()).isNotBlank();
        assertThat(new JwtRoleConverter().convert(decoded))
                .extracting("authority")
                .containsExactlyInAnyOrder("ROLE_USER", "ROLE_ADMIN");
    }

    @Test
    void rejectsTamperedExpiredWrongIssuerAndWrongAudienceTokens() throws Exception {
        SecurityProperties properties = new SecurityProperties();
        properties.getJwt().setEphemeralTestKeys(true);

        JwtConfig jwtConfig = new JwtConfig();
        KeyPair keyPair = jwtConfig.jwtRsaKeyPair(properties);
        JwtEncoder encoder = jwtConfig.jwtEncoder(keyPair);
        JwtDecoder decoder = jwtConfig.jwtDecoder(keyPair, properties);

        Instant now = Instant.now();
        String expired = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(),
                JwtClaimsSet.builder()
                        .issuer("incidentiq").subject("sub").audience(List.of("incidentiq-api"))
                        .issuedAt(now.minusSeconds(1800)).expiresAt(now.minusSeconds(60))
                        .build()
        )).getTokenValue();
        assertThatThrownBy(() -> decoder.decode(expired)).isInstanceOf(JwtException.class);

        String wrongIssuer = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(),
                JwtClaimsSet.builder()
                        .issuer("evil-issuer").subject("sub").audience(List.of("incidentiq-api"))
                        .issuedAt(now).expiresAt(now.plusSeconds(300))
                        .build()
        )).getTokenValue();
        assertThatThrownBy(() -> decoder.decode(wrongIssuer)).isInstanceOf(JwtException.class);

        String wrongAudience = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(),
                JwtClaimsSet.builder()
                        .issuer("incidentiq").subject("sub").audience(List.of("other-api"))
                        .issuedAt(now).expiresAt(now.plusSeconds(300))
                        .build()
        )).getTokenValue();
        assertThatThrownBy(() -> decoder.decode(wrongAudience)).isInstanceOf(JwtException.class);

        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        KeyPair otherKeyPair = kpg.generateKeyPair();
        JwtEncoder attackerEncoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(
                new RSAKey.Builder((RSAPublicKey) otherKeyPair.getPublic())
                        .privateKey((RSAPrivateKey) otherKeyPair.getPrivate()).build()
        )));
        String wrongSignature = attackerEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(),
                JwtClaimsSet.builder()
                        .issuer("incidentiq").subject("sub").audience(List.of("incidentiq-api"))
                        .issuedAt(now).expiresAt(now.plusSeconds(300))
                        .build()
        )).getTokenValue();
        assertThatThrownBy(() -> decoder.decode(wrongSignature)).isInstanceOf(JwtException.class);
    }

    @Test
    void failsFastWhenKeysAreMissingAndEphemeralKeysAreDisabled() {
        SecurityProperties properties = new SecurityProperties();
        properties.getJwt().setEphemeralTestKeys(false);

        JwtConfig jwtConfig = new JwtConfig();
        assertThatThrownBy(() -> jwtConfig.jwtRsaKeyPair(properties))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Missing JWT RSA key configuration");
    }
}
