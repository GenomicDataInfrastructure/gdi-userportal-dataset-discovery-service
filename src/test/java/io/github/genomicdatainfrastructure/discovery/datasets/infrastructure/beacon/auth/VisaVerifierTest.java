// SPDX-FileCopyrightText: 2026 PNED G.I.E.
//
// SPDX-License-Identifier: Apache-2.0

package io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.beacon.auth;

import org.jose4j.jwk.RsaJsonWebKey;
import org.jose4j.jwk.RsaJwkGenerator;
import org.jose4j.jws.AlgorithmIdentifiers;
import org.jose4j.jws.JsonWebSignature;
import org.jose4j.jwt.JwtClaims;
import org.jose4j.jwt.NumericDate;
import org.jose4j.keys.resolvers.JwksVerificationKeyResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VisaVerifierTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final String ISSUER = "https://visas.example.org/";
    private static final String JKU = "https://visas.example.org/jwks";

    private RsaJsonWebKey trustedKey;
    private VisaConfig config;
    private VisaVerifier underTest;

    @BeforeEach
    void setUp() throws Exception {
        trustedKey = RsaJwkGenerator.generateJwk(2048);
        trustedKey.setKeyId("trusted");
        config = mock(VisaConfig.class);
        when(config.trustedIssuers()).thenReturn(Optional.of(Set.of("https://visas.example.org")));
        JwksResolver resolver = jku -> new JwksVerificationKeyResolver(List.of(trustedKey));
        underTest = new VisaVerifier(config, resolver, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void keepsValidVisa() throws Exception {
        var visas = underTest.verify(List.of(visa(ISSUER, JKU, "so", future(), trustedKey)));

        assertThat(visas).containsExactly(new Visa(ISSUER, "ResearcherStatus", "so", future()));
    }

    @Test
    void dropsExpiredVisa() throws Exception {
        var expired = NOW.minusSeconds(1).getEpochSecond();

        assertThat(underTest.verify(List.of(visa(ISSUER, JKU, "so", expired, trustedKey))))
                .isEmpty();
    }

    @Test
    void dropsVisaExpiringNow() throws Exception {
        var visa = visa(ISSUER, JKU, "so", NOW.getEpochSecond(), trustedKey);

        assertThat(underTest.verify(List.of(visa))).isEmpty();
    }

    @Test
    void dropsVisaFromUntrustedIssuer() throws Exception {
        var visa = visa("https://evil.example.org", "https://evil.example.org/jwks", "so",
                future(), trustedKey);

        assertThat(underTest.verify(List.of(visa))).isEmpty();
    }

    @Test
    void dropsEveryVisaWhenNoIssuerIsTrusted() throws Exception {
        when(config.trustedIssuers()).thenReturn(Optional.empty());

        assertThat(underTest.verify(List.of(visa(ISSUER, JKU, "so", future(), trustedKey))))
                .isEmpty();
    }

    @Test
    void dropsVisaSignedWithUnknownKey() throws Exception {
        var otherKey = RsaJwkGenerator.generateJwk(2048);
        otherKey.setKeyId("trusted");

        assertThat(underTest.verify(List.of(visa(ISSUER, JKU, "so", future(), otherKey))))
                .isEmpty();
    }

    @Test
    void dropsVisaWhoseJkuIsNotOnTheIssuerOrigin() throws Exception {
        var visa = visa(ISSUER, "https://evil.example.org/jwks", "so", future(), trustedKey);

        assertThat(underTest.verify(List.of(visa))).isEmpty();
    }

    @Test
    void dropsVisaWithoutJku() throws Exception {
        assertThat(underTest.verify(List.of(visa(ISSUER, null, "so", future(), trustedKey))))
                .isEmpty();
    }

    @Test
    void dropsHttpIssuersUnlessLocalhostHttpIsAllowed() throws Exception {
        when(config.trustedIssuers()).thenReturn(Optional.of(Set.of("http://localhost:4000")));
        var visa = visa("http://localhost:4000", "http://localhost:4000/jwks", "so", future(),
                trustedKey);

        assertThat(underTest.verify(List.of(visa))).isEmpty();

        when(config.allowLocalhostHttp()).thenReturn(true);
        assertThat(underTest.verify(List.of(visa))).hasSize(1);
    }

    @Test
    void ignoresTokensThatAreNotVisas() {
        assertThat(underTest.verify(List.of("not-a-jwt", ""))).isEmpty();
    }

    @Test
    void verifiesAtMostOneHundredVisas() throws Exception {
        var visa = visa(ISSUER, JKU, "so", future(), trustedKey);

        assertThat(underTest.verify(Collections.nCopies(VisaVerifier.MAX_VISAS + 1, visa)))
                .hasSize(VisaVerifier.MAX_VISAS);
    }

    @Test
    void normalizesIssuers() {
        assertThat(underTest.normalizeIssuer(" https://Visas.Example.org:443/realms/gdi// "))
                .isEqualTo("https://visas.example.org/realms/gdi");
        assertThat(underTest.normalizeIssuer("https://visas.example.org/?q=1")).isNull();
        assertThat(underTest.normalizeIssuer("ftp://visas.example.org")).isNull();
        assertThat(underTest.normalizeIssuer("")).isNull();
    }

    private static long future() {
        return NOW.plusSeconds(3600).getEpochSecond();
    }

    private static String visa(String issuer, String jku, String by, long expiresAt,
            RsaJsonWebKey key) throws Exception {
        var claims = new JwtClaims();
        claims.setIssuer(issuer);
        claims.setSubject("researcher@example.org");
        claims.setExpirationTime(NumericDate.fromSeconds(expiresAt));
        claims.setClaim("ga4gh_visa_v1", Map.of(
                "type", "ResearcherStatus",
                "by", by,
                "value", "https://doi.org/10.1038/s41431-018-0219-y",
                "source", "https://example.org"));

        var jws = new JsonWebSignature();
        jws.setPayload(claims.toJson());
        jws.setKey(key.getPrivateKey());
        jws.setKeyIdHeaderValue(key.getKeyId());
        jws.setAlgorithmHeaderValue(AlgorithmIdentifiers.RSA_USING_SHA256);
        if (jku != null) {
            jws.setHeader("jku", jku);
        }
        return jws.getCompactSerialization();
    }
}
