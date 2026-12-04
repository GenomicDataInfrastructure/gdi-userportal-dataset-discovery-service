// SPDX-FileCopyrightText: 2026 PNED G.I.E.
//
// SPDX-License-Identifier: Apache-2.0

package io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.beacon.auth;

import jakarta.enterprise.context.ApplicationScoped;
import org.jose4j.http.Get;
import org.jose4j.jwk.HttpsJwks;
import org.jose4j.keys.resolvers.HttpsJwksVerificationKeyResolver;
import org.jose4j.keys.resolvers.VerificationKeyResolver;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Fetches JWKS over HTTP. Keys are cached per {@code jku} by {@link HttpsJwks}, which refetches
 * them when the cache expires or a visa is signed with an unknown key id.
 */
@ApplicationScoped
public class RemoteJwksResolver implements JwksResolver {

    private static final int MAX_JKUS = 100;
    private static final int TIMEOUT_MILLIS = 10_000;

    private final Map<String, VerificationKeyResolver> resolvers = Collections.synchronizedMap(
            new LinkedHashMap<>(16, 0.75f, true) {

                @Override
                protected boolean removeEldestEntry(
                        Map.Entry<String, VerificationKeyResolver> eldest) {
                    return size() > MAX_JKUS;
                }
            });

    @Override
    public VerificationKeyResolver resolve(String jku) {
        return resolvers.computeIfAbsent(jku, RemoteJwksResolver::createResolver);
    }

    private static VerificationKeyResolver createResolver(String jku) {
        var get = new Get();
        get.setConnectTimeout(TIMEOUT_MILLIS);
        get.setReadTimeout(TIMEOUT_MILLIS);
        var jwks = new HttpsJwks(jku);
        jwks.setSimpleHttpGet(get);
        return new HttpsJwksVerificationKeyResolver(jwks);
    }
}
