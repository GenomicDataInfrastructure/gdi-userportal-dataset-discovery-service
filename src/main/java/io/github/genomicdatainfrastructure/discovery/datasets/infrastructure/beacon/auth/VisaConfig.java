// SPDX-FileCopyrightText: 2026 PNED G.I.E.
//
// SPDX-License-Identifier: Apache-2.0

package io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.beacon.auth;

import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

import java.util.Optional;
import java.util.Set;

@ConfigMapping(prefix = "ga4gh.visas")
public interface VisaConfig {

    /**
     * Issuers whose GA4GH Visas are accepted. When none are configured, every visa is rejected
     * and nobody can query Beacon.
     */
    Optional<Set<String>> trustedIssuers();

    /**
     * Accepts plain-HTTP localhost issuers and JWKS URLs. Only meant for tests.
     */
    @WithDefault("false")
    boolean allowLocalhostHttp();
}
