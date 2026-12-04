// SPDX-FileCopyrightText: 2026 PNED G.I.E.
//
// SPDX-License-Identifier: Apache-2.0

package io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.beacon.auth;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import lombok.RequiredArgsConstructor;
import lombok.extern.java.Log;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.logging.Level;

/**
 * Beacon individuals data requires an active {@code ResearcherStatus} visa asserted by a signing
 * official ({@code by: so}) and an active {@code AcceptedTermsAndPolicies} visa asserted by the
 * user ({@code by: self}). This is the same rule the user portal frontend applies.
 */
@Log
@ApplicationScoped
@RequiredArgsConstructor(onConstructor = @__(@Inject))
public class BeaconVisaAuthorization {

    static final String RESEARCHER_STATUS = "ResearcherStatus";
    static final String ACCEPTED_TERMS_AND_POLICIES = "AcceptedTermsAndPolicies";

    private final VerifiedVisaFetcher fetcher;

    /**
     * @throws WebApplicationException with status 502 when the visas cannot be retrieved
     */
    public boolean isAuthorized(String accessToken, String lsAaiAuthorization) {
        List<Visa> visas;
        try {
            visas = fetcher.fetch(sha256(accessToken), accessToken, lsAaiAuthorization);
        } catch (RuntimeException exception) {
            log.log(Level.WARNING, "Could not retrieve GA4GH visas", exception);
            throw new WebApplicationException("Could not retrieve GA4GH visas", exception,
                    Response.Status.BAD_GATEWAY);
        }
        return isSatisfiedBy(visas, Instant.now());
    }

    static boolean isSatisfiedBy(List<Visa> visas, Instant now) {
        return hasActiveVisa(visas, RESEARCHER_STATUS, "so", now)
                && hasActiveVisa(visas, ACCEPTED_TERMS_AND_POLICIES, "self", now);
    }

    private static boolean hasActiveVisa(List<Visa> visas, String type, String by, Instant now) {
        return visas.stream().anyMatch(visa -> type.equals(visa.type())
                && by.equals(visa.by())
                && visa.expiresAt() != null
                && visa.expiresAt() >= now.getEpochSecond());
    }

    private static String sha256(String value) {
        try {
            var digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
