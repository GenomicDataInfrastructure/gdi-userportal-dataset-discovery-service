// SPDX-FileCopyrightText: 2026 PNED G.I.E.
//
// SPDX-License-Identifier: Apache-2.0

package io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.beacon.auth;

import org.jose4j.keys.resolvers.VerificationKeyResolver;

/**
 * Resolves the keys used to verify visas signed with the JWKS published at a {@code jku} URL.
 */
public interface JwksResolver {

    VerificationKeyResolver resolve(String jku);
}
