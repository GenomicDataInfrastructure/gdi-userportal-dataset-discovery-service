// SPDX-FileCopyrightText: 2026 PNED G.I.E.
//
// SPDX-License-Identifier: Apache-2.0

package io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.beacon.auth;

import io.quarkus.cache.CacheKey;
import io.quarkus.cache.CacheResult;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.rest.client.inject.RestClient;
import org.jose4j.jws.JsonWebSignature;
import org.jose4j.jwt.JwtClaims;
import org.jose4j.jwx.JsonWebStructure;

import java.util.List;
import java.util.Optional;

/**
 * Retrieves the user's GA4GH Visas and keeps the verified ones.
 * <p>
 * Visas come from the {@code ga4gh_visas} claim of the access token when present, otherwise from
 * the LS-AAI userinfo endpoint. Results are cached per access token (see the
 * {@value #CACHE_NAME} cache configuration).
 */
@ApplicationScoped
public class VerifiedVisaFetcher {

    static final String CACHE_NAME = "beacon-visas";

    private static final String VISAS_CLAIM = "ga4gh_visas";

    private final LsAaiUserInfoApi userInfoApi;
    private final VisaVerifier verifier;

    public VerifiedVisaFetcher(@RestClient LsAaiUserInfoApi userInfoApi, VisaVerifier verifier) {
        this.userInfoApi = userInfoApi;
        this.verifier = verifier;
    }

    /**
     * @param accessTokenHash    cache key, so that raw tokens are not kept in the cache
     * @param accessToken        the user's Keycloak access token
     * @param lsAaiAuthorization {@code Bearer} header with the user's LS-AAI access token
     */
    @CacheResult(cacheName = CACHE_NAME)
    public List<Visa> fetch(@CacheKey String accessTokenHash, String accessToken,
            String lsAaiAuthorization) {
        var visaJwts = visasFromAccessToken(accessToken)
                .orElseGet(() -> visasFromLsAai(lsAaiAuthorization));
        return verifier.verify(visaJwts);
    }

    private List<String> visasFromLsAai(String lsAaiAuthorization) {
        return Optional.ofNullable(userInfoApi.retrieveUserInfo(lsAaiAuthorization))
                .map(LsAaiUserInfoApi.UserInfo::passport)
                .orElseGet(List::of);
    }

    /**
     * The token has already been validated by Quarkus OIDC, so its payload is read as is.
     */
    private static Optional<List<String>> visasFromAccessToken(String accessToken) {
        try {
            if (JsonWebStructure.fromCompactSerialization(
                    accessToken) instanceof JsonWebSignature jws) {
                var claims = JwtClaims.parse(jws.getUnverifiedPayload());
                if (claims.hasClaim(VISAS_CLAIM)) {
                    return Optional.of(claims.getStringListClaimValue(VISAS_CLAIM));
                }
            }
        } catch (Exception exception) {
            // Not a readable JWT or the claim is not a list of strings: fall back to LS-AAI.
        }
        return Optional.empty();
    }
}
