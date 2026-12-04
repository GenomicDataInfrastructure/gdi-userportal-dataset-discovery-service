// SPDX-FileCopyrightText: 2026 PNED G.I.E.
//
// SPDX-License-Identifier: Apache-2.0

package io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.beacon.auth;

import org.jose4j.jwk.RsaJwkGenerator;
import org.jose4j.jws.AlgorithmIdentifiers;
import org.jose4j.jws.JsonWebSignature;
import org.jose4j.jwt.JwtClaims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VerifiedVisaFetcherTest {

    private static final List<Visa> VERIFIED = List.of(new Visa("iss", "ResearcherStatus", "so",
            1L));

    private LsAaiUserInfoApi userInfoApi;
    private VisaVerifier verifier;
    private VerifiedVisaFetcher underTest;

    @BeforeEach
    void setUp() {
        userInfoApi = mock(LsAaiUserInfoApi.class);
        verifier = mock(VisaVerifier.class);
        when(verifier.verify(any())).thenReturn(VERIFIED);
        underTest = new VerifiedVisaFetcher(userInfoApi, verifier);
    }

    @Test
    void usesVisasFromAccessTokenClaim() throws Exception {
        var token = accessToken(List.of("visa-from-token"));

        assertThat(underTest.fetch("hash", token, "Bearer lsaai")).isEqualTo(VERIFIED);

        verify(verifier).verify(List.of("visa-from-token"));
        verify(userInfoApi, never()).retrieveUserInfo(any());
    }

    @Test
    void fallsBackToLsAaiPassport() throws Exception {
        when(userInfoApi.retrieveUserInfo("Bearer lsaai"))
                .thenReturn(new LsAaiUserInfoApi.UserInfo(List.of("visa-from-lsaai")));

        assertThat(underTest.fetch("hash", accessToken(null), "Bearer lsaai"))
                .isEqualTo(VERIFIED);

        verify(verifier).verify(List.of("visa-from-lsaai"));
    }

    @Test
    void treatsMissingPassportAsNoVisas() throws Exception {
        when(userInfoApi.retrieveUserInfo("Bearer lsaai"))
                .thenReturn(new LsAaiUserInfoApi.UserInfo(null));

        underTest.fetch("hash", accessToken(null), "Bearer lsaai");

        verify(verifier).verify(List.of());
    }

    private static String accessToken(List<String> visas) throws Exception {
        var claims = new JwtClaims();
        claims.setSubject("alice");
        if (visas != null) {
            claims.setStringListClaim("ga4gh_visas", visas);
        }
        var jws = new JsonWebSignature();
        jws.setPayload(claims.toJson());
        jws.setKey(RsaJwkGenerator.generateJwk(2048).getPrivateKey());
        jws.setAlgorithmHeaderValue(AlgorithmIdentifiers.RSA_USING_SHA256);
        return jws.getCompactSerialization();
    }
}
